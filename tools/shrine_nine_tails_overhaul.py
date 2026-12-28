#!/usr/bin/env python3
"""Colossal Mythic Overhaul of the Nine-Tailed Fox (九尾の狐 / shrine_nine_tails).
512x512 multi-material UV atlas, 95+ sculpted boxes:
- Sleek, noble, unmistakably fox-like arched quadruped body + lush layered mane ruff
- Long tapered fox muzzle, fierce golden-crimson slit eyes, forehead crest, tall ears
- Grand Shimenawa collar, golden Kagura bell, shide talismans, twin orbiting spirit orbs
- 9 MASSIVE sweeping 5-segment tails fanning into a towering divine halo!
- Side-by-side scale comparison panel against the overhauled Oni guardian!

Strictly leaves all other models, blocks, HUD, and items untouched.
"""
from __future__ import annotations

import json
import math
import random
from pathlib import Path
from typing import Any

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/solarion"
MOD_ENT = ASSETS / "models/entity"
TEX_ENT = ASSETS / "textures/entity"
PREV_BUILD = ROOT / "build/shrine_previews"
PREV_ART = Path(r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc\shrine_previews")

for d in (MOD_ENT, TEX_ENT, PREV_BUILD, PREV_ART):
    d.mkdir(parents=True, exist_ok=True)

ATLAS = 512


def clamp(v: float, lo: float = 0.0, hi: float = 255.0) -> int:
    return int(max(lo, min(hi, round(v))))


def lerp(a: tuple[int, int, int], b: tuple[int, int, int], t: float) -> tuple[int, int, int]:
    t = max(0.0, min(1.0, t))
    return (clamp(a[0] + (b[0] - a[0]) * t), clamp(a[1] + (b[1] - a[1]) * t), clamp(a[2] + (b[2] - a[2]) * t))


def rgba(c: tuple[int, int, int], a: int = 255) -> tuple[int, int, int, int]:
    return (clamp(c[0]), clamp(c[1]), clamp(c[2]), clamp(a))


def noise2d(x: float, y: float, seed: int = 0) -> float:
    return (
        math.sin(x * 0.77 + y * 0.41 + seed * 1.9) * 0.42
        + math.cos(x * 0.43 - y * 0.89 + seed * 2.1) * 0.34
        + math.sin((x + y) * 1.15 + seed * 0.7) * 0.24
    ) * 0.5 + 0.5


def load_font(sz: int) -> ImageFont.ImageFont:
    for fp in ("C:/Windows/Fonts/meiryo.ttc", "C:/Windows/Fonts/YuGothM.ttc", "C:/Windows/Fonts/arial.ttf"):
        if Path(fp).exists():
            try:
                return ImageFont.truetype(fp, sz)
            except OSError:
                pass
    return ImageFont.load_default()


PAL: dict[str, tuple[tuple[int, int, int], tuple[int, int, int], tuple[int, int, int], tuple[int, int, int]]] = {
    "fox_white":   ((168, 170, 186), (218, 220, 232), (244, 245, 252), (255, 255, 255)),
    "fox_silver":  ((120, 128, 152), (168, 176, 202), (214, 220, 238), (240, 244, 252)),
    "fox_vermil":  ((114, 16, 24),   (186, 28, 34),   (232, 58, 48),   (255, 134, 96)),
    "gold":        ((118, 78, 18),   (198, 146, 38),  (246, 204, 86),  (255, 244, 168)),
    "obsidian":    ((14, 12, 22),    (30, 26, 44),    (58, 52, 80),    (102, 92, 134)),
    "rope":        ((86, 66, 36),    (148, 120, 68),  (196, 168, 108), (228, 206, 156)),
    "paper":       ((152, 142, 126), (212, 202, 182), (242, 234, 220), (198, 34, 42)),
    "foxfire":     ((26, 114, 178),  (74, 202, 252),  (176, 246, 255), (248, 255, 255)),
    "ivory":       ((146, 138, 124), (208, 198, 182), (242, 236, 222), (255, 252, 244)),
}


class UVPacker:
    def __init__(self, w: int = ATLAS, h: int = ATLAS):
        self.w = w; self.h = h; self.x = 1; self.y = 1; self.row_h = 0

    def alloc(self, bw: int, bh: int) -> tuple[int, int]:
        if self.x + bw + 1 > self.w:
            self.x = 1; self.y += self.row_h + 1; self.row_h = 0
        if self.y + bh + 1 > self.h:
            raise RuntimeError(f"UV overflow {bw}x{bh} at ({self.x},{self.y})")
        u, v = self.x, self.y
        self.x += bw + 1; self.row_h = max(self.row_h, bh)
        return u, v


def paint_box(base: Image.Image, glow: Image.Image, u: int, v: int,
              sx: float, sy: float, sz: float, tone: str, seed: int, pat: str = "") -> None:
    dx, dy, dz = max(1, math.ceil(sx)), max(1, math.ceil(sy)), max(1, math.ceil(sz))
    c0, c1, c2, c3 = PAL[tone]
    bpx, gpx = base.load(), glow.load()
    faces = [
        (u + dz,          v,      dx, dz, "top"),
        (u + dz + dx,     v,      dx, dz, "bot"),
        (u,               v + dz, dz, dy, "right"),
        (u + dz,          v + dz, dx, dy, "front"),
        (u + dz + dx,     v + dz, dz, dy, "left"),
        (u + dz * 2 + dx, v + dz, dx, dy, "back"),
    ]
    for fx, fy, fw, fh, fname in faces:
        bias = {"top": 0.24, "front": 0.14, "left": 0.05, "right": -0.02, "back": -0.06, "bot": -0.22}[fname]
        for py in range(fh):
            for px in range(fw):
                tx, ty = fx + px, fy + py
                if not (0 <= tx < ATLAS and 0 <= ty < ATLAS):
                    continue
                n = noise2d(px + u * 0.11, py + v * 0.13, seed)
                t = max(0.0, min(1.0, 0.50 + bias + (n - 0.5) * 0.42))
                col = lerp(c0, c1, t * 2.0) if t < 0.5 else lerp(c1, c2, (t - 0.5) * 2.0)
                gcol = (0, 0, 0, 0)

                if pat == "fur":
                    if fname == "bot":
                        col = lerp(PAL["fox_silver"][0], PAL["fox_silver"][2], n)
                    elif (px + py) % 3 == 0:
                        col = lerp(col, PAL["fox_white"][3], 0.35)
                elif pat == "tail_mid":
                    frac = 1.0 - py / max(1, fh - 1)
                    if frac > 0.65:
                        col = lerp(PAL["fox_white"][2], PAL["fox_vermil"][2], (frac - 0.65) / 0.35)
                        gcol = rgba(PAL["fox_vermil"][2], 80)
                elif pat == "tail_plume":
                    frac = 1.0 - py / max(1, fh - 1)
                    if frac < 0.48:
                        col = lerp(PAL["fox_vermil"][1], PAL["fox_vermil"][3], frac / 0.48)
                        gcol = rgba(PAL["fox_vermil"][2], 145)
                    else:
                        col = lerp(PAL["foxfire"][1], PAL["foxfire"][3], (frac - 0.48) / 0.52)
                        gcol = rgba(col, 240)
                elif pat == "rope":
                    tw = (px + py) % 3
                    col = c0 if tw == 0 else (c2 if tw == 2 else c1)
                elif pat == "shide":
                    col = lerp(PAL["paper"][1], PAL["paper"][2], n)
                    if py in (1, 2) and fname in ("front", "back"):
                        col = PAL["fox_vermil"][1]
                        gcol = rgba(PAL["fox_vermil"][2], 85)
                elif pat == "fox_face" and fname == "front":
                    # Fierce slitted golden-crimson fox eyes + forehead shrine crest + cheek streaks
                    if py in (fh // 2 - 1, fh // 2) and px in (1, 2, 3, fw - 4, fw - 3, fw - 2):
                        if px in (2, fw - 3) and py == fh // 2:
                            col = (16, 4, 8)
                            gcol = (0, 0, 0, 0)
                        else:
                            col = (255, 224, 128) if py == fh // 2 - 1 else (238, 48, 62)
                            gcol = rgba(col, 248)
                    elif py in (1, 2) and abs(px - fw // 2) <= 1:
                        col = PAL["fox_vermil"][2]
                        gcol = rgba(PAL["fox_vermil"][2], 165)
                    elif py >= fh // 2 + 1 and (px == 0 or px == fw - 1):
                        col = PAL["fox_vermil"][1]
                        gcol = rgba(PAL["fox_vermil"][2], 95)
                elif tone == "foxfire":
                    col = lerp(c1, c3, 0.45 + 0.55 * n)
                    gcol = rgba(col, 240)
                elif tone == "gold" and n > 0.68:
                    col = c3
                    gcol = rgba(c3, 105)

                bpx[tx, ty] = rgba(col)
                if gcol[3] > 0:
                    gpx[tx, ty] = gcol


def build_nine_tails() -> tuple[dict[str, Any], Image.Image, Image.Image]:
    packer = UVPacker(ATLAS, ATLAS)
    base = Image.new("RGBA", (ATLAS, ATLAS), (0, 0, 0, 0))
    glow = Image.new("RGBA", (ATLAS, ATLAS), (0, 0, 0, 0))
    parts: list[dict[str, Any]] = []
    seed = 1

    def box(orig: list[float], sz: list[float], tone: str, rot: list[Any] | None = None, pat: str = "") -> dict[str, Any]:
        nonlocal seed
        dx, dy, dz = max(1, math.ceil(sz[0])), max(1, math.ceil(sz[1])), max(1, math.ceil(sz[2]))
        u, v = packer.alloc(2 * (dx + dz), dy + dz)
        paint_box(base, glow, u, v, sz[0], sz[1], sz[2], tone, seed, pat)
        seed += 1
        b: dict[str, Any] = {"origin": orig, "size": sz, "uv": [u, v]}
        if rot is not None:
            b["rotation"] = rot
        return b

    # 1) Colossal sleek arched quadruped fox torso
    parts.append({"name": "body", "parent": None, "pivot": [0, 5.5, 0], "boxes": [
        # Deep arched muscular chest
        box([-6.8, -6.2, -13.0], [13.6, 12.2, 13.5], "fox_white", pat="fur"),
        # Slender taut fox waist & powerful haunches
        box([-5.6, -4.6, 0.0], [11.2, 9.8, 12.5], "fox_white", pat="fur"),
        box([-6.2, -5.2, 5.5], [12.4, 10.2, 7.6], "fox_white", pat="fur"),
        # Lush multi-layered snow-white mane ruff around chest & shoulders
        box([-8.4, -7.8, -14.2], [16.8, 11.4, 6.2], "fox_silver", pat="fur"),
        box([-9.2, -5.8, -12.6], [18.4, 7.4, 5.4], "fox_white", pat="fur"),
        box([-5.4, 3.8, -13.8], [10.8, 4.4, 6.0], "fox_white", pat="fur"),  # chest bib plume
        # Noble arched neck connecting chest -> head
        box([-4.8, -9.8, -14.5], [9.6, 7.6, 7.8], "fox_white", rot=[[0, -6.0, -11.0], "x", 22], pat="fur"),
        # Crimson-and-gold shrine-flame dorsal & flank markings
        box([-3.2, -6.8, -9.5], [6.4, 1.4, 19.5], "fox_vermil"),
        box([-1.4, -7.3, -8.5], [2.8, 1.0, 17.0], "gold"),
        box([-6.4, -3.5, 7.0], [1.4, 5.8, 5.0], "fox_vermil"),
        box([5.0, -3.5, 7.0], [1.4, 5.8, 5.0], "fox_vermil"),
        # Grand braided Shimenawa Collar + Kagura shrine bell + crimson-stamped shide!
        box([-7.8, -6.6, -15.4], [15.6, 2.8, 3.0], "rope", pat="rope"),
        box([-2.2, 2.0, -16.2], [4.4, 4.2, 4.2], "gold"),
        box([-1.2, 3.2, -16.8], [2.4, 1.8, 1.2], "fox_vermil"),
        box([-7.2, -3.8, -15.6], [2.4, 6.8, 0.9], "paper", rot=[[-6.0, -3.8, -15.2], "z", 12], pat="shide"),
        box([4.8, -3.8, -15.6], [2.4, 6.8, 0.9], "paper", rot=[[6.0, -3.8, -15.2], "z", -12], pat="shide"),
        box([-4.6, -2.2, -15.8], [2.0, 5.2, 0.8], "paper", pat="shide"),
        box([2.6, -2.2, -15.8], [2.0, 5.2, 0.8], "paper", pat="shide"),
    ]})

    # 2) Regal Fox Head — pointed muzzle, slit eyes, tall crimson-gold tipped ears, spirit halo
    parts.append({"name": "head", "parent": "body", "pivot": [0, -8.8, -13.6], "boxes": [
        box([-5.0, -6.8, -9.2], [10.0, 8.2, 9.2], "fox_white", pat="fox_face"),
        # Sculpted tapered fox muzzle + nose + fangs
        box([-3.0, -3.2, -14.8], [6.0, 4.2, 6.2], "fox_white", pat="fur"),
        box([-1.9, -2.6, -18.2], [3.8, 2.8, 4.0], "fox_white"),
        box([-1.2, -2.6, -19.0], [2.4, 1.6, 1.4], "obsidian"),
        box([-2.2, -0.2, -14.2], [0.9, 1.4, 0.9], "ivory"),
        box([1.3, -0.2, -14.2], [0.9, 1.4, 0.9], "ivory"),
        # Lush flared fox cheek-fur ruffs
        box([-7.6, -3.4, -7.2], [3.0, 4.8, 5.6], "fox_silver", pat="fur"),
        box([4.6, -3.4, -7.2], [3.0, 4.8, 5.6], "fox_silver", pat="fur"),
        # Tall pointed multi-segment crimson & gold tipped fox ears
        box([-5.0, -14.5, -5.2], [3.2, 8.8, 3.2], "fox_white", rot=[[-3.4, -6.8, -3.6], "z", -16]),
        box([-5.8, -18.0, -5.0], [2.6, 4.6, 2.6], "fox_vermil", rot=[[-4.5, -14.0, -3.6], "z", -16]),
        box([-5.6, -14.2, -5.4], [3.4, 1.2, 3.4], "gold", rot=[[-3.4, -6.8, -3.6], "z", -16]),
        box([1.8, -14.5, -5.2], [3.2, 8.8, 3.2], "fox_white", rot=[[3.4, -6.8, -3.6], "z", 16]),
        box([3.2, -18.0, -5.0], [2.6, 4.6, 2.6], "fox_vermil", rot=[[4.5, -14.0, -3.6], "z", 16]),
        box([2.2, -14.2, -5.4], [3.4, 1.2, 3.4], "gold", rot=[[3.4, -6.8, -3.6], "z", 16]),
        # Floating divine foxfire jewel halo between ears
        box([-1.8, -14.8, -10.5], [3.6, 3.6, 3.6], "foxfire"),
        box([-2.4, -13.6, -9.5], [4.8, 1.2, 1.2], "gold"),
    ]})

    # 3) Floating Divine Spirit Orbs beside shoulders (orb_left / orb_right)
    parts.append({"name": "orb_left", "parent": "body", "pivot": [-12.5, -8.5, -4.0], "boxes": [
        box([-2.0, -2.0, -2.0], [4.0, 4.0, 4.0], "foxfire"),
        box([-2.6, -0.7, -2.6], [5.2, 1.4, 5.2], "gold"),
    ]})
    parts.append({"name": "orb_right", "parent": "body", "pivot": [12.5, -8.5, -4.0], "boxes": [
        box([-2.0, -2.0, -2.0], [4.0, 4.0, 4.0], "foxfire"),
        box([-2.6, -0.7, -2.6], [5.2, 1.4, 5.2], "gold"),
    ]})

    # 4) 4 Long Graceful Fox Legs (snow-white -> vermilion socks -> gold ankle rings -> obsidian claws)
    for lname, lx, lz in (
        ("front_left_leg", -4.8, -9.5),
        ("front_right_leg", 4.8, -9.5),
        ("back_left_leg", -4.5, 9.2),
        ("back_right_leg", 4.5, 9.2),
    ):
        parts.append({"name": lname, "parent": "body", "pivot": [lx, 4.2, lz], "boxes": [
            box([-2.0, -1.5, -2.2], [4.0, 8.2, 4.4], "fox_white", pat="fur"),
            box([-1.8, 6.2, -2.0], [3.6, 6.6, 4.0], "fox_vermil"),
            box([-2.1, 10.6, -2.3], [4.2, 1.2, 4.6], "gold"),
            box([-2.0, 12.6, -3.2], [4.0, 1.8, 5.2], "obsidian"),
        ]})

    # 5) COLOSSAL SWEEPING 9-TAIL HALO (5 sculpted segments per tail = 45 boxes!)
    for idx in range(9):
        dist = abs(idx - 4)
        base_y = -2.8 - (4 - dist) * 0.55
        sc = 1.18 - dist * 0.055  # outer tails sweep slightly lower/shorter to form a divine peacock crescent!
        parts.append({"name": f"tail_{idx}", "parent": "body", "pivot": [0, base_y, 11.2], "boxes": [
            # 1. Ivory tail root
            box([-2.0 * sc, -8.5 * sc, -1.0], [4.0 * sc, 9.0 * sc, 4.2 * sc], "fox_white",
                rot=[[0, 0, 0.8], "x", -40], pat="fur"),
            # 2. Lush lower silver-white swell
            box([-2.8 * sc, -15.5 * sc, 2.0], [5.6 * sc, 8.6 * sc, 5.4 * sc], "fox_silver",
                rot=[[0, -7.8 * sc, 2.8], "x", -24], pat="fur"),
            # 3. Massive billowing mid-plume
            box([-3.6 * sc, -22.5 * sc, 3.6], [7.2 * sc, 9.2 * sc, 6.4 * sc], "fox_white",
                rot=[[0, -14.8 * sc, 4.4], "x", -8], pat="tail_mid"),
            # 4. Blazing shrine-vermilion upper plume
            box([-3.1 * sc, -29.2 * sc, 4.0], [6.2 * sc, 8.2 * sc, 5.6 * sc], "fox_vermil",
                rot=[[0, -21.8 * sc, 4.8], "x", 8], pat="tail_plume"),
            # 5. Luminous cyan-white foxfire spirit tip!
            box([-2.2 * sc, -34.8 * sc, 3.2], [4.4 * sc, 6.8 * sc, 4.4 * sc], "foxfire",
                rot=[[0, -28.0 * sc, 4.0], "x", 22]),
        ]})

    geo = {"texture_size": [ATLAS, ATLAS], "parts": parts}
    (MOD_ENT / "shrine_nine_tails.geo.json").write_text(json.dumps(geo, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    base.save(TEX_ENT / "shrine_nine_tails.png")
    glow.save(TEX_ENT / "shrine_nine_tails_glow.png")
    return geo, base, glow


# ---------------------------------------------------------------------------
# 5-Angle Preview + Relative Scale Comparison Against Overhauled Oni!
# ---------------------------------------------------------------------------
def _rot(p: tuple[float, float, float], axis: str, deg: float) -> tuple[float, float, float]:
    rad = math.radians(deg)
    c, s = math.cos(rad), math.sin(rad)
    x, y, z = p
    if axis == "x":
        return (x, y * c - z * s, y * s + z * c)
    if axis == "y":
        return (x * c + z * s, y, -x * s + z * c)
    return (x * c - y * s, x * s + y * c, z)


def render_view(geo: dict[str, Any], bimg: Image.Image, gimg: Image.Image, size: tuple[int, int],
                yaw: float, pitch: float = 10.0, tint: tuple[float, float, float] = (1.0, 1.0, 1.0),
                bone_rots: dict[str, tuple[float, float, float]] | None = None,
                fixed_scale: float | None = None) -> Image.Image:
    W, H = size
    out = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    draw = ImageDraw.Draw(out)
    bone_rots = bone_rots or {}
    parts_map = {p["name"]: p for p in geo["parts"]}

    def chain(pname: str, pt: tuple[float, float, float]) -> tuple[float, float, float]:
        cur = parts_map.get(pname)
        x, y, z = pt
        while cur is not None:
            br = bone_rots.get(cur["name"])
            if br:
                rx, ry, rz = br
                if rx: x, y, z = _rot((x, y, z), "x", rx)
                if ry: x, y, z = _rot((x, y, z), "y", ry)
                if rz: x, y, z = _rot((x, y, z), "z", rz)
            pv = cur["pivot"]
            x += pv[0]; y += pv[1]; z += pv[2]
            parent = cur.get("parent")
            cur = parts_map.get(parent) if parent else None
        return (x, y, z)

    min_x = min_y = 1e9; max_x = max_y = -1e9
    raw = []
    iw, ih = bimg.size
    for part in geo["parts"]:
        pname = part["name"]
        for bx in part["boxes"]:
            ox, oy, oz = bx["origin"]; sx, sy, sz = bx["size"]; u, v = bx["uv"]
            dx, dy, dz = max(1, math.ceil(sx)), max(1, math.ceil(sy)), max(1, math.ceil(sz))
            rot = bx.get("rotation")
            cs = [
                (ox, oy, oz), (ox + sx, oy, oz), (ox + sx, oy + sy, oz), (ox, oy + sy, oz),
                (ox, oy, oz + sz), (ox + sx, oy, oz + sz), (ox + sx, oy + sy, oz + sz), (ox, oy + sy, oz + sz),
            ]
            wc = []
            for cx, cy, cz in cs:
                if rot:
                    rp, ax, deg = rot
                    dxr, dyr, dzr = _rot((cx - rp[0], cy - rp[1], cz - rp[2]), ax, deg)
                    cx, cy, cz = rp[0] + dxr, rp[1] + dyr, rp[2] + dzr
                wc.append(chain(pname, (cx, cy, cz)))
            for idxs, fu, fv, fw, fh, shade in (
                ((0, 1, 2, 3), u + dz,          v + dz, dx, dy, 1.00),
                ((5, 4, 7, 6), u + dz * 2 + dx, v + dz, dx, dy, 0.72),
                ((4, 0, 3, 7), u,               v + dz, dz, dy, 0.80),
                ((1, 5, 6, 2), u + dz + dx,     v + dz, dz, dy, 0.88),
                ((4, 5, 1, 0), u + dz,          v,      dx, dz, 1.10),
                ((3, 2, 6, 7), u + dz + dx,     v,      dx, dz, 0.60),
            ):
                pts3 = []
                for idx in idxs:
                    rx, ry, rz = _rot(wc[idx], "y", yaw)
                    rx, ry, rz = _rot((rx, ry, rz), "x", pitch)
                    pts3.append((rx, ry, rz))
                    min_x = min(min_x, rx); max_x = max(max_x, rx)
                    min_y = min(min_y, ry); max_y = max(max_y, ry)
                raw.append((sum(p[2] for p in pts3) / 4.0, pts3, (fu, fv, fw, fh), shade))

    span = max(18.0, max_x - min_x, max_y - min_y)
    scale = fixed_scale if fixed_scale is not None else (min(W, H) * 0.82 / span)
    cx0, cy0 = (min_x + max_x) / 2.0, (min_y + max_y) / 2.0
    raw.sort(key=lambda item: -item[0])

    for _, pts3, (fu, fv, fw, fh), shade in raw:
        p0, p1, p2, p3 = [(W / 2.0 + (p[0] - cx0) * scale, H / 2.0 + (p[1] - cy0) * scale) for p in pts3]
        draw.polygon([p0, p1, p2, p3], outline=rgba((14, 12, 22), 115))
        sx_step, sy_step = max(1, fw // 5), max(1, fh // 5)
        for ty in range(0, fh, sy_step):
            v0, v1 = ty / fh, min(1.0, (ty + sy_step) / fh)
            for tx in range(0, fw, sx_step):
                u0, u1 = tx / fw, min(1.0, (tx + sx_step) / fw)
                sx_px, sy_px = fu + tx, fv + ty
                if not (0 <= sx_px < iw and 0 <= sy_px < ih):
                    continue
                br, bg, bb, ba = bimg.getpixel((sx_px, sy_px))
                if ba < 20:
                    continue
                gr, gg, gb, ga = gimg.getpixel((sx_px, sy_px))
                if ga > 20:
                    col = (clamp(max(br * shade, gr) * tint[0]), clamp(max(bg * shade, gg) * tint[1]), clamp(max(bb * shade, gb) * tint[2]))
                else:
                    col = (clamp(br * shade * tint[0]), clamp(bg * shade * tint[1]), clamp(bb * shade * tint[2]))
                def bl(uu: float, vv: float) -> tuple[float, float]:
                    tx0 = p0[0] + (p1[0] - p0[0]) * uu; ty0 = p0[1] + (p1[1] - p0[1]) * uu
                    bx0 = p3[0] + (p2[0] - p3[0]) * uu; by0 = p3[1] + (p2[1] - p3[1]) * uu
                    return (tx0 + (bx0 - tx0) * vv, ty0 + (by0 - ty0) * vv)
                draw.polygon([bl(u0, v0), bl(u1, v0), bl(u1, v1), bl(u0, v1)], fill=rgba(col, 255))
    return out


def main() -> None:
    geo, bimg, gimg = build_nine_tails()
    bcount = sum(len(p["boxes"]) for p in geo["parts"])
    fox_rots = {f"tail_{i}": (-(18 - abs(i - 4) * 3.0), (i - 4) * 16.0, (i - 4) * 15.0) for i in range(9)}

    W, H = 1140, 680
    canvas = Image.new("RGBA", (W, H), (14, 14, 26, 255))
    d = ImageDraw.Draw(canvas)
    for y in range(H):
        d.line([0, y, W, y], fill=rgba(lerp((28, 14, 34), (10, 14, 26), y / H)))
    ft = load_font(25); fl = load_font(15); fs = load_font(13)
    d.text((26, 18), f"九尾の狐 (shrine_nine_tails) — 神格・巨大化刷新 [{bcount} boxes / scale 1.52]", fill=(252, 232, 186, 255), font=ft)
    d.line([26, 58, W - 26, 58], fill=(208, 54, 62, 220), width=2)

    views = [
        ("FRONT (正面)", 0, 10, (1.0, 1.0, 1.0), (24, 76), (350, 276)),
        ("3/4 VIEW (斜め)", -36, 14, (1.0, 1.0, 1.0), (394, 76), (350, 276)),
        ("SIDE (横)", 90, 8, (1.0, 1.0, 1.0), (764, 76), (350, 276)),
        ("BACK (背面・巨大9本尾)", 180, 12, (1.0, 1.0, 1.0), (24, 372), (350, 282)),
        ("SPECTRAL CLONE (分身)", -28, 12, (0.56, 0.92, 1.20), (394, 372), (350, 282)),
    ]
    for lbl, yaw, pitch, tint, (px, py), (cw, ch) in views:
        d.rounded_rectangle([px, py, px + cw, py + ch], radius=12, fill=(22, 22, 42, 195), outline=(112, 68, 90, 185))
        spr = render_view(geo, bimg, gimg, (cw - 16, ch - 38), yaw, pitch, tint=tint, bone_rots=fox_rots)
        canvas.alpha_composite(spr, (px + 8, py + 30))
        d.text((px + 14, py + 8), lbl, fill=(176, 232, 255, 255), font=fl)

    # Scale comparison card: Overhauled Oni (1.12) vs Nine-Tailed Fox (1.52) at SAME pixel scale!
    px, py, cw, ch = 764, 372, 350, 282
    d.rounded_rectangle([px, py, px + cw, py + ch], radius=12, fill=(22, 22, 42, 195), outline=(228, 178, 72, 200))
    d.text((px + 14, py + 8), "実寸比較 (鬼 1.12 vs 九尾 1.52)", fill=(255, 228, 148, 255), font=fl)
    oni_geo = json.loads((MOD_ENT / "shrine_oni.geo.json").read_text(encoding="utf-8"))
    oni_b = Image.open(TEX_ENT / "shrine_oni.png")
    oni_g = Image.open(TEX_ENT / "shrine_oni_glow.png")
    base_px = 2.05
    oni_spr = render_view(oni_geo, oni_b, oni_g, (130, 200), yaw=-20, pitch=8, fixed_scale=base_px * 1.12)
    fox_spr = render_view(geo, bimg, gimg, (220, 230), yaw=-26, pitch=10, bone_rots=fox_rots, fixed_scale=base_px * 1.52)
    canvas.alpha_composite(oni_spr, (px + 8, py + 62))
    canvas.alpha_composite(fox_spr, (px + 122, py + 36))
    d.text((px + 48, py + 258), "鬼", fill=(252, 188, 168, 255), font=fs)
    d.text((px + 206, py + 258), "九尾の狐 (BOSS)", fill=(176, 240, 255, 255), font=fs)

    canvas.save(PREV_BUILD / "shrine_nine_tails_preview.png")
    canvas.save(PREV_ART / "shrine_nine_tails_preview.png")
    print(f"Colossal Nine-Tailed Fox generated ({bcount} boxes).")


if __name__ == "__main__":
    main()
