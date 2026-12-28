#!/usr/bin/env python3
"""High-detail 512x512 3D Model & Texture Overhaul for ALL 6 Volcano Forge Entities:
  1. forge_upper         — Ash Forge Soldier (riveted iron, glowing coal grate, angled kettle visor, forge tongs + ember)
  2. forge_middle        — Molten Warhammer Heavy (bellows tank, twin exhausts, curved bull horns, beveled warhammer)
  3. forge_deep          — Deep Hellfire Juggernaut (ribbed white-hot core, twin blast chimneys, crowned helm, magma greatsword)
  4. forge_guardian_one  — Magma Beast (draconic basalt shell, 7 dorsal spikes, curved horns, fanged jaw, talon claws, clubbed tail)
  5. forge_guardian_two  — Ancient Blacksmith Spirit (cyan-gold furnace core, tattered cloak, 16-seg rune halo, celestial sledge)
  6. furnace_heart       — Heart of the Furnace [BOSS] (8-sided blast-furnace cage, dual 16-seg gyro rings, 4 legendary floating weapons)

Preserves exact bone names, feet ground Y=24.0, and +Y floating weapon orientation
so VolcanoClient animations, BestiaryFace, and VolcanoWeaponRenderer match 1:1.

Outputs:
  - src/main/resources/assets/solarion/models/entity/<id>.geo.json (512x512)
  - src/main/resources/assets/solarion/textures/entity/<id>.png (512x512)
  - src/main/resources/assets/solarion/textures/entity/<id>_glow.png (512x512)
  - build/volcano_forge_previews/volcano_mobs_overhaul_preview.png (+ artifact dir)
  - build/volcano_forge_previews/volcano_bosses_overhaul_preview.png (+ artifact dir)
"""
from __future__ import annotations

import json
import math
from pathlib import Path
from typing import Any, Callable

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/solarion"
M_ENT = ASSETS / "models/entity"
T_ENT = ASSETS / "textures/entity"
PREV_BUILD = ROOT / "build/volcano_forge_previews"
PREV_ART = Path(r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc\volcano_forge_previews")

for d in (M_ENT, T_ENT, PREV_BUILD, PREV_ART):
    d.mkdir(parents=True, exist_ok=True)

ATLAS_W = 512
ATLAS_H = 512

# ---- Rich Volcanic Multi-Material Palette ----
IRON_HI    = (142, 148, 162)
IRON       = (82, 86, 98)
IRON_SH    = (42, 44, 52)
IRON_RUST  = (106, 62, 46)
IRON_DK    = (28, 28, 34)

OBS_HI     = (74, 62, 92)
OBS        = (36, 30, 48)
OBS_DK     = (18, 15, 26)

BASALT_HI  = (98, 86, 84)
BASALT     = (56, 48, 48)
BASALT_DK  = (28, 24, 26)

BRASS_HI   = (244, 206, 112)
BRASS      = (196, 142, 52)
BRASS_SH   = (124, 82, 26)
BRASS_DK   = (68, 42, 14)

LEATHER_HI = (108, 66, 44)
LEATHER    = (64, 38, 26)
LEATHER_DK = (34, 20, 14)

CLOTH_HI   = (64, 66, 80)
CLOTH      = (34, 34, 44)
CLOTH_DK   = (18, 16, 24)

HORN_HI    = (228, 212, 186)
HORN_SH    = (118, 96, 78)

MAGMA_HOT  = (255, 244, 178)
MAGMA_MID  = (255, 138, 32)
MAGMA_RED  = (216, 48, 20)
MAGMA_DK   = (112, 18, 14)

SOUL_HI    = (214, 252, 255)
SOUL_MID   = (72, 224, 232)
SOUL_DK    = (24, 108, 134)


def clamp(v: float, lo: int = 0, hi: int = 255) -> int:
    return int(max(lo, min(hi, round(v))))


def lrgb(c1: tuple[int, int, int], c2: tuple[int, int, int], t: float) -> tuple[int, int, int]:
    t = max(0.0, min(1.0, t))
    return (
        clamp(c1[0] + (c2[0] - c1[0]) * t),
        clamp(c1[1] + (c2[1] - c1[1]) * t),
        clamp(c1[2] + (c2[2] - c1[2]) * t),
    )


def crack_val(x: float, y: float, seed: int = 0) -> float:
    a = math.sin(x * 0.62 + y * 0.41 + seed * 1.9)
    b = math.cos(x * 0.37 - y * 0.79 + seed * 3.1)
    c = math.sin((x - y) * 0.91 + seed * 0.7)
    return abs(a * 0.50 + b * 0.34 + c * 0.16)


def n2(x: float, y: float, seed: int = 0) -> float:
    return (math.sin(x * 0.83 + y * 0.47 + seed * 2.1) * 0.5
            + math.cos(y * 0.71 - x * 0.53 + seed * 1.3) * 0.5) * 0.5 + 0.5


class ShelfPacker:
    """Zero-overlap deterministic shelf UV packer with 2px gutter."""

    def __init__(self, w: int = ATLAS_W, h: int = ATLAS_H) -> None:
        self.w = w
        self.h = h
        self.x = 1
        self.y = 1
        self.sh = 0
        self.count = 0

    def alloc(self, sx: float, sy: float, sz: float) -> tuple[int, int, int, int, int]:
        iw = max(1, int(round(sx)))
        ih = max(1, int(round(sy)))
        id_ = max(1, int(round(sz)))
        rw = 2 * id_ + 2 * iw
        rh = id_ + ih
        pad = 2
        if self.x + rw + pad > self.w:
            self.x = 1
            self.y += self.sh + pad
            self.sh = 0
        assert self.y + rh + pad <= self.h, f"Atlas overflow: y={self.y} rh={rh} > {self.h}"
        u, v = self.x, self.y
        self.x += rw + pad
        self.sh = max(self.sh, rh)
        self.count += 1
        return u, v, iw, ih, id_


def paint_box(
    base: Image.Image, glow: Image.Image, u: int, v: int, iw: int, ih: int, id_: int,
    bfn: Callable[[int, int, int, int, str], tuple[int, int, int, int]],
    gfn: Callable[[int, int, int, int, str], tuple[int, int, int, int]] | None = None,
) -> None:
    regions = [
        (u + id_, v, iw, id_, "top"),
        (u + id_ + iw, v, iw, id_, "bot"),
        (u, v + id_, id_, ih, "right"),
        (u + id_, v + id_, iw, ih, "front"),
        (u + id_ + iw, v + id_, id_, ih, "left"),
        (u + 2 * id_ + iw, v + id_, iw, ih, "back"),
    ]
    bpx, gpx = base.load(), glow.load()
    for rx, ry, rw, rh, fn in regions:
        for yy in range(rh):
            for xx in range(rw):
                bpx[rx + xx, ry + yy] = bfn(xx, yy, rw, rh, fn)
                if gfn is not None:
                    gpx[rx + xx, ry + yy] = gfn(xx, yy, rw, rh, fn)


# ---- Procedural Surface Painters ----
def make_iron(rust: bool = False, rivets: bool = True, seed: int = 1):
    def bfn(x, y, rw, rh, fn):
        u, v = x / max(1, rw - 1), y / max(1, rh - 1)
        grain = n2(x * 1.6, y * 0.4, seed)
        c = lrgb(IRON_SH, IRON_HI, 0.25 + grain * 0.35 + (1.0 - v) * 0.20)
        if rust and n2(x * 0.7, y * 0.7, seed + 5) > 0.58:
            c = lrgb(c, IRON_RUST, 0.62)
        if x == 0 or y == 0:
            c = lrgb(c, IRON_HI, 0.35)
        elif x == rw - 1 or y == rh - 1:
            c = lrgb(c, IRON_DK, 0.55)
        if rivets and rw >= 5 and rh >= 5 and (x in (1, rw - 2)) and (y in (1, rh - 2)):
            c = BRASS_HI
        return c + (255,)
    return bfn, None


def make_brass(rivets: bool = False, seed: int = 3):
    def bfn(x, y, rw, rh, fn):
        v = y / max(1, rh - 1)
        u = x / max(1, rw - 1)
        c = lrgb(BRASS_HI, BRASS_SH, v * 0.68 + abs(u - 0.5) * 0.25)
        if x == rw - 1 or y == rh - 1:
            c = BRASS_DK
        elif rivets and rw >= 5 and rh >= 4 and x % 3 == 1 and (y == 1 or y == rh - 2):
            c = BRASS_HI
        return c + (255,)
    return bfn, None


def make_basalt_magma(obsidian: bool = False, seed: int = 7, glow_thresh: float = 0.085, bright_core: bool = False):
    hi, mid, dk = (OBS_HI, OBS, OBS_DK) if obsidian else (BASALT_HI, BASALT, BASALT_DK)

    def bfn(x, y, rw, rh, fn):
        t = n2(x * 0.9, y * 0.9, seed)
        c = lrgb(dk, hi, 0.18 + t * 0.52)
        if x == 0 or y == 0:
            c = lrgb(c, hi, 0.35)
        elif x == rw - 1 or y == rh - 1:
            c = dk
        cv = crack_val(x, y, seed + (3 if fn == "back" else 0))
        if cv < glow_thresh:
            k = 1.0 - cv / glow_thresh
            if bright_core and k > 0.62:
                return lrgb(MAGMA_MID, MAGMA_HOT, (k - 0.62) / 0.38) + (255,)
            if k > 0.45:
                return lrgb(MAGMA_RED, MAGMA_MID, (k - 0.45) / 0.55) + (255,)
            return lrgb(MAGMA_DK, MAGMA_RED, k / 0.45) + (255,)
        return c + (255,)

    def gfn(x, y, rw, rh, fn):
        cv = crack_val(x, y, seed + (3 if fn == "back" else 0))
        if cv < glow_thresh * 0.78:
            k = 1.0 - cv / (glow_thresh * 0.78)
            col = lrgb(MAGMA_RED, MAGMA_HOT if bright_core else MAGMA_MID, k)
            return col + (clamp(120 + 135 * k),)
        return (0, 0, 0, 0)

    return bfn, gfn


def make_magma_core(white_hot: bool = False, seed: int = 11):
    def bfn(x, y, rw, rh, fn):
        u, v = x / max(1, rw - 1), y / max(1, rh - 1)
        d = math.hypot((u - 0.5) * 1.8, (v - 0.5) * 1.8)
        n = n2(x * 1.1, y * 1.1, seed)
        t = max(0.0, min(1.0, 1.0 - d * 0.65 + (n - 0.5) * 0.32))
        if white_hot:
            return lrgb(MAGMA_MID, MAGMA_HOT, t ** 0.7) + (255,)
        return lrgb(MAGMA_RED, MAGMA_HOT, t ** 1.05) + (255,)

    def gfn(x, y, rw, rh, fn):
        u, v = x / max(1, rw - 1), y / max(1, rh - 1)
        d = math.hypot((u - 0.5) * 1.8, (v - 0.5) * 1.8)
        t = max(0.0, min(1.0, 1.0 - d * 0.6))
        col = lrgb(MAGMA_MID, MAGMA_HOT, t) if white_hot else lrgb(MAGMA_RED, MAGMA_HOT, t)
        return col + (clamp(170 + 85 * t),)

    return bfn, gfn


def make_grate(soul: bool = False, seed: int = 13):
    def bfn(x, y, rw, rh, fn):
        if fn in ("front", "back") and 1 <= x <= rw - 2 and 1 <= y <= rh - 2:
            if y % 2 == 1:
                return (SOUL_HI if soul else MAGMA_HOT) + (255,)
            return IRON_DK + (255,)
        return lrgb(IRON_SH, IRON_HI, 0.3 + n2(x, y, seed) * 0.3) + (255,)

    def gfn(x, y, rw, rh, fn):
        if fn in ("front", "back") and 1 <= x <= rw - 2 and 1 <= y <= rh - 2 and y % 2 == 1:
            return (SOUL_MID if soul else MAGMA_MID) + (235,)
        return (0, 0, 0, 0)

    return bfn, gfn


def make_leather(ember_hem: bool = True, seed: int = 17):
    def bfn(x, y, rw, rh, fn):
        t = n2(x * 1.2, y * 1.2, seed)
        c = lrgb(LEATHER_DK, LEATHER_HI, 0.25 + t * 0.55)
        if ember_hem and y == rh - 1 and rh >= 4:
            return lrgb(MAGMA_RED, MAGMA_MID, n2(x, y, seed + 9)) + (255,)
        if x in (0, rw - 1) and rw >= 4:
            c = LEATHER_DK
        return c + (255,)

    def gfn(x, y, rw, rh, fn):
        if ember_hem and y == rh - 1 and rh >= 4:
            return MAGMA_MID + (185,)
        return (0, 0, 0, 0)

    return bfn, gfn


def make_soul_cloth(seed: int = 19):
    def bfn(x, y, rw, rh, fn):
        pleat = 0.5 + 0.5 * math.sin(x * 1.35)
        v = y / max(1, rh - 1)
        c = lrgb(CLOTH_DK, CLOTH_HI, 0.22 + pleat * 0.45 - v * 0.14)
        cv = crack_val(x, y, seed)
        if cv < 0.065:
            return lrgb(SOUL_DK, SOUL_MID, 1.0 - cv / 0.065) + (255,)
        if y == rh - 1 and rh >= 4:
            return lrgb(SOUL_DK, SOUL_HI, pleat) + (255,)
        return c + (255,)

    def gfn(x, y, rw, rh, fn):
        cv = crack_val(x, y, seed)
        if cv < 0.055:
            return SOUL_MID + (clamp(110 + 130 * (1.0 - cv / 0.055)),)
        if y == rh - 1 and rh >= 4:
            return SOUL_MID + (175,)
        return (0, 0, 0, 0)

    return bfn, gfn


def make_soul_core(seed: int = 23):
    def bfn(x, y, rw, rh, fn):
        u, v = x / max(1, rw - 1), y / max(1, rh - 1)
        d = math.hypot((u - 0.5) * 1.9, (v - 0.5) * 1.9)
        return lrgb(SOUL_HI, SOUL_DK, min(1.0, d * 0.9)) + (255,)

    def gfn(x, y, rw, rh, fn):
        return SOUL_HI + (240,)

    return bfn, gfn


def make_horn():
    def bfn(x, y, rw, rh, fn):
        v = y / max(1, rh - 1)
        return lrgb(HORN_HI, HORN_SH, v * 0.85) + (255,)
    return bfn, None


def make_visor_glow(soul: bool = False):
    def bfn(x, y, rw, rh, fn):
        return (SOUL_HI if soul else MAGMA_HOT) + (255,)

    def gfn(x, y, rw, rh, fn):
        return (SOUL_MID if soul else MAGMA_HOT) + (255,)
    return bfn, gfn


class GeoBuilder:
    def __init__(self) -> None:
        self.packer = ShelfPacker(ATLAS_W, ATLAS_H)
        self.base = Image.new("RGBA", (ATLAS_W, ATLAS_H), (0, 0, 0, 0))
        self.glow = Image.new("RGBA", (ATLAS_W, ATLAS_H), (0, 0, 0, 0))
        self.parts: list[dict[str, Any]] = []
        self.pmap: dict[str, dict[str, Any]] = {}

    def part(self, name: str, pivot: list[float], parent: str | None = None,
             rotation: list[float] | None = None) -> None:
        p: dict[str, Any] = {"name": name, "pivot": [round(c, 3) for c in pivot], "boxes": []}
        if parent is not None:
            p["parent"] = parent
        if rotation is not None:
            p["rotation"] = [round(c, 3) for c in rotation]
        self.parts.append(p)
        self.pmap[name] = p

    def box(self, part_name: str, origin: list[float], size: list[float],
            painter: tuple, rot: list[float] | None = None,
            rot_pivot: list[float] | None = None, tag: str = "metal") -> None:
        bfn, gfn = painter
        u, v, iw, ih, id_ = self.packer.alloc(size[0], size[1], size[2])
        paint_box(self.base, self.glow, u, v, iw, ih, id_, bfn, gfn)
        bx: dict[str, Any] = {
            "origin": [round(c, 3) for c in origin],
            "size": [round(c, 3) for c in size],
            "uv": [u, v],
            "tag": tag,
        }
        if rot is not None:
            bx["rot"] = [round(c, 3) for c in rot]
            bx["rot_pivot"] = [round(c, 3) for c in (rot_pivot if rot_pivot is not None else [
                origin[0] + size[0] * 0.5, origin[1] + size[1] * 0.5, origin[2] + size[2] * 0.5
            ])]
        self.pmap[part_name]["boxes"].append(bx)

    def save(self, name: str, scale: float) -> "GeoBuilder":
        self.base.save(T_ENT / f"{name}.png")
        self.glow.save(T_ENT / f"{name}_glow.png")
        geo = {"texture_size": [ATLAS_W, ATLAS_H], "scale": scale, "parts": self.parts}
        (M_ENT / f"{name}.geo.json").write_text(json.dumps(geo, indent=2) + "\n", encoding="utf-8")
        tot = sum(len(p["boxes"]) for p in self.parts)
        print(f"  {name}: {len(self.parts)} bones, {tot} boxes, atlas max_y={self.packer.y + self.packer.sh}")
        return self


# ---------------------------------------------------------------------------
# 1. forge_upper — Ash Forge Soldier
# ---------------------------------------------------------------------------
def build_forge_upper() -> GeoBuilder:
    g = GeoBuilder()
    p_iron = make_iron(rust=True, rivets=True, seed=1)
    p_dark_iron = make_iron(rust=False, rivets=False, seed=2)
    p_brass = make_brass(rivets=True, seed=3)
    p_leather = make_leather(ember_hem=True, seed=4)
    p_grate = make_grate(soul=False, seed=5)
    p_magma = make_magma_core(white_hot=False, seed=6)
    p_basalt = make_basalt_magma(obsidian=False, seed=7)
    p_visor = make_visor_glow(soul=False)

    g.part("body", [0, 12.0, 0])
    g.part("head", [0, -12.0, 0], "body")
    g.part("right_arm", [-5.4, -10.2, 0], "body")
    g.part("left_arm", [5.4, -10.2, 0], "body")
    g.part("right_leg", [-2.2, 12.0, 0])
    g.part("left_leg", [2.2, 12.0, 0])

    # Riveted cuirass + glowing furnace chest grate + stitched leather forge apron
    g.box("body", [-4.2, -12.0, -2.4], [8.4, 12.0, 4.8], p_iron)
    g.box("body", [-4.6, -11.4, -2.75], [9.2, 6.2, 5.5], p_dark_iron)
    g.box("body", [-2.8, -10.2, -3.15], [5.6, 4.8, 0.85], p_grate, tag="glow")
    g.box("body", [-4.5, -2.2, -2.9], [9.0, 2.6, 5.8], p_brass)
    g.box("body", [-3.6, 0.2, -2.9], [7.2, 7.6, 0.9], p_leather, rot=[-6, 0, 0], rot_pivot=[0, 0.2, -2.5])
    g.box("body", [-3.4, 0.2, 2.0], [6.8, 6.8, 0.9], p_leather, rot=[6, 0, 0], rot_pivot=[0, 0.2, 2.4])
    # Slag brazier coal pack on back + angled chimney pipe
    g.box("body", [-3.2, -11.2, 2.3], [6.4, 7.6, 3.0], p_basalt)
    g.box("body", [-2.2, -10.0, 5.0], [4.4, 4.8, 0.8], p_magma, tag="glow")
    g.box("body", [1.0, -14.2, 2.8], [2.0, 4.2, 2.0], p_dark_iron, rot=[12, 0, 10], rot_pivot=[2.0, -10.5, 3.8])

    # Angled kettle-visor forge helm + glowing eye slit
    g.box("head", [-4.0, -8.0, -4.0], [8.0, 8.0, 8.0], p_iron)
    g.box("head", [-4.8, -8.6, -4.8], [9.6, 1.5, 9.6], p_dark_iron)
    g.box("head", [-3.6, -5.0, -4.35], [7.2, 1.6, 0.7], p_visor, tag="glow")
    g.box("head", [-4.2, -6.2, -4.45], [8.4, 1.3, 0.65], p_brass)
    g.box("head", [-1.0, -9.8, -3.5], [2.0, 1.8, 7.2], p_brass)
    g.box("head", [-4.6, -4.4, -2.0], [1.0, 4.0, 4.2], p_dark_iron, rot=[0, 0, 8])
    g.box("head", [3.6, -4.4, -2.0], [1.0, 4.0, 4.2], p_dark_iron, rot=[0, 0, -8])

    # Asymmetric armored arms + sculpted Forge Tongs gripping a white-hot ember!
    g.box("right_arm", [-3.6, -1.2, -1.9], [3.6, 11.8, 3.8], p_basalt)
    g.box("right_arm", [-4.8, -2.6, -2.6], [5.2, 4.2, 5.2], p_iron, rot=[0, 0, 12], rot_pivot=[-1.0, -1.2, 0])
    g.box("right_arm", [-3.8, 6.2, -2.1], [4.0, 4.4, 4.2], p_brass)
    # Forge tongs + glowing ember held forward (-Z)
    g.box("right_arm", [-2.6, 9.2, -13.5], [0.85, 0.9, 15.0], p_dark_iron, rot=[0, 5, 0], rot_pivot=[-2.0, 9.6, -1.0])
    g.box("right_arm", [-1.6, 9.2, -13.5], [0.85, 0.9, 15.0], p_dark_iron, rot=[0, -5, 0], rot_pivot=[-1.4, 9.6, -1.0])
    g.box("right_arm", [-2.8, 8.6, -15.6], [2.2, 2.2, 2.2], p_magma, rot=[25, 45, 0], tag="glow")

    g.box("left_arm", [0.0, -1.2, -1.9], [3.6, 11.8, 3.8], p_basalt)
    g.box("left_arm", [-0.3, -2.0, -2.2], [4.2, 3.4, 4.4], p_dark_iron)
    g.box("left_arm", [-0.2, 6.8, -2.2], [4.0, 4.0, 4.4], p_leather)

    # Greaved boots
    for pname in ("right_leg", "left_leg"):
        g.box(pname, [-1.95, 0.0, -1.95], [3.9, 12.0, 3.9], p_basalt)
        g.box(pname, [-2.2, 6.8, -2.35], [4.4, 5.2, 4.6], p_iron)
        g.box(pname, [-2.15, 10.6, -2.65], [4.3, 1.5, 4.8], p_dark_iron)

    return g.save("forge_upper", 1.02)


# ---------------------------------------------------------------------------
# 2. forge_middle — Molten Warhammer Heavy
# ---------------------------------------------------------------------------
def build_forge_middle() -> GeoBuilder:
    g = GeoBuilder()
    p_iron = make_iron(rust=False, rivets=True, seed=10)
    p_dark = make_iron(rust=True, rivets=False, seed=11)
    p_brass = make_brass(rivets=True, seed=12)
    p_basalt = make_basalt_magma(obsidian=False, seed=13, bright_core=True)
    p_obs = make_basalt_magma(obsidian=True, seed=14, bright_core=True)
    p_grate = make_grate(soul=False, seed=15)
    p_magma = make_magma_core(white_hot=False, seed=16)
    p_horn = make_horn()
    p_visor = make_visor_glow(soul=False)

    g.part("body", [0, 10.5, 0])
    g.part("head", [0, -13.0, -0.4], "body")
    g.part("right_arm", [-6.2, -11.0, 0], "body")
    g.part("left_arm", [6.2, -11.0, 0], "body")
    g.part("right_leg", [-2.9, 10.5, 0])
    g.part("left_leg", [2.9, 10.5, 0])

    # Broad riveted furnace cuirass + 3 brass grate bars + flared tassets
    g.box("body", [-5.6, -13.0, -3.2], [11.2, 13.0, 6.4], p_iron)
    g.box("body", [-3.6, -10.8, -3.8], [7.2, 6.8, 0.95], p_grate, tag="glow")
    for ry in (-9.6, -7.4, -5.2):
        g.box("body", [-4.0, ry, -4.15], [8.0, 0.9, 0.7], p_brass)
    g.box("body", [-6.2, -2.0, -3.6], [12.4, 3.0, 7.2], p_brass)
    g.box("body", [-6.2, 0.8, -3.5], [5.0, 4.8, 7.0], p_iron, rot=[0, 0, 8], rot_pivot=[-4.0, 0.8, 0])
    g.box("body", [1.2, 0.8, -3.5], [5.0, 4.8, 7.0], p_iron, rot=[0, 0, -8], rot_pivot=[4.0, 0.8, 0])
    # Dual pressurized boiler tanks + tilted twin brass exhaust pipes
    g.box("body", [-4.6, -12.0, 3.0], [4.0, 9.6, 3.8], p_dark)
    g.box("body", [0.6, -12.0, 3.0], [4.0, 9.6, 3.8], p_dark)
    g.box("body", [-3.8, -10.4, 6.5], [2.4, 5.2, 0.8], p_magma, tag="glow")
    g.box("body", [1.4, -10.4, 6.5], [2.4, 5.2, 0.8], p_magma, tag="glow")
    g.box("body", [-3.8, -16.8, 3.8], [2.4, 5.6, 2.4], p_brass, rot=[-10, 0, -10], rot_pivot=[-2.6, -12.0, 5.0])
    g.box("body", [1.4, -16.8, 3.8], [2.4, 5.6, 2.4], p_brass, rot=[-10, 0, 10], rot_pivot=[2.6, -12.0, 5.0])

    # Curved bull-horned heavy visor helm
    g.box("head", [-4.3, -8.4, -4.3], [8.6, 8.4, 8.6], p_iron)
    g.box("head", [-3.6, -5.0, -4.65], [7.2, 1.8, 0.8], p_visor, tag="glow")
    g.box("head", [-4.6, -6.2, -4.8], [9.2, 1.3, 0.8], p_brass)
    g.box("head", [-1.1, -10.4, -3.8], [2.2, 2.2, 8.0], p_brass)
    # Multi-segment curved bull horns
    for s in (-1, 1):
        hx = s * 5.2
        g.box("head", [hx - 1.1, -8.6, -1.3], [2.2, 3.2, 2.2], p_horn, rot=[0, 0, s * 28], rot_pivot=[hx, -6.4, -0.2])
        g.box("head", [hx + s * 1.1 - 0.8, -11.4, -1.6], [1.6, 3.6, 1.6], p_horn, rot=[-14, 0, s * -16], rot_pivot=[hx + s * 1.1, -8.2, -0.8])

    # Right arm w/ vented magma pauldron & multi-piece beveled Forge Warhammer
    g.box("right_arm", [-4.5, -1.6, -2.4], [4.5, 13.0, 4.8], p_basalt)
    g.box("right_arm", [-6.2, -3.4, -3.4], [6.8, 5.0, 6.8], p_iron, rot=[0, 0, 14], rot_pivot=[-1.0, -1.4, 0])
    g.box("right_arm", [-5.4, -5.4, -2.2], [3.0, 2.4, 4.4], p_magma, tag="glow")
    g.box("right_arm", [-4.9, 6.6, -2.8], [5.2, 5.2, 5.6], p_brass)
    # Warhammer shaft + chamfered obsidian-brass head + glowing molten faces
    g.box("right_arm", [-3.1, 9.5, -22.0], [1.8, 1.8, 27.5], p_dark)
    g.box("right_arm", [-3.5, 9.1, -18.5], [2.6, 2.6, 2.0], p_brass)
    g.box("right_arm", [-5.9, 6.4, -25.2], [7.4, 8.0, 6.0], p_obs)
    g.box("right_arm", [-6.4, 7.2, -24.0], [8.4, 6.4, 3.6], p_magma, tag="glow")
    g.box("right_arm", [-6.2, 6.0, -25.8], [8.0, 1.3, 7.2], p_brass)
    g.box("right_arm", [-6.2, 13.6, -25.8], [8.0, 1.3, 7.2], p_brass)

    # Left arm w/ heavy knuckle shield-gauntlet
    g.box("left_arm", [0.0, -1.6, -2.4], [4.5, 13.0, 4.8], p_basalt)
    g.box("left_arm", [-0.6, -3.4, -3.4], [6.8, 5.0, 6.8], p_iron, rot=[0, 0, -14], rot_pivot=[1.0, -1.4, 0])
    g.box("left_arm", [2.4, -5.4, -2.2], [3.0, 2.4, 4.4], p_magma, tag="glow")
    g.box("left_arm", [-0.4, 6.2, -3.0], [5.6, 5.8, 6.0], p_iron)
    g.box("left_arm", [4.8, 7.4, -2.4], [1.2, 3.8, 4.8], p_brass)

    # Heavy plated greaves
    for pname in ("right_leg", "left_leg"):
        g.box(pname, [-2.45, 0.0, -2.45], [4.9, 13.5, 4.9], p_basalt)
        g.box(pname, [-2.8, 6.0, -2.9], [5.6, 7.5, 5.8], p_iron)
        g.box(pname, [-2.7, 11.4, -3.4], [5.4, 2.1, 6.2], p_brass)

    return g.save("forge_middle", 1.15)


# ---------------------------------------------------------------------------
# 3. forge_deep — Deep Hellfire Juggernaut Knight
# ---------------------------------------------------------------------------
def build_forge_deep() -> GeoBuilder:
    g = GeoBuilder()
    p_obs = make_basalt_magma(obsidian=True, seed=21, glow_thresh=0.095, bright_core=True)
    p_iron = make_iron(rust=False, rivets=True, seed=22)
    p_brass = make_brass(rivets=True, seed=23)
    p_core = make_magma_core(white_hot=True, seed=24)
    p_magma = make_magma_core(white_hot=False, seed=25)
    p_grate = make_grate(soul=False, seed=26)

    g.part("body", [0, 9.0, 0])
    g.part("head", [0, -15.0, 0], "body")
    g.part("right_arm", [-7.8, -12.5, 0], "body")
    g.part("left_arm", [7.8, -12.5, 0], "body")
    g.part("right_leg", [-3.6, 9.0, 0])
    g.part("left_leg", [3.6, 9.0, 0])

    # Colossal obsidian cuirass + white-hot ribbed furnace core + flared tassets
    g.box("body", [-7.2, -15.0, -4.0], [14.4, 15.0, 8.0], p_obs)
    g.box("body", [-4.4, -12.8, -4.7], [8.8, 8.6, 1.1], p_core, tag="glow")
    for ry in (-11.6, -9.0, -6.4):
        g.box("body", [-5.4, ry, -5.2], [10.8, 1.15, 0.95], p_brass)
    g.box("body", [-7.8, -1.6, -4.4], [15.6, 3.2, 8.8], p_brass)
    g.box("body", [-7.6, 1.4, -4.2], [6.0, 6.2, 8.4], p_obs, rot=[0, 0, 10], rot_pivot=[-4.6, 1.4, 0])
    g.box("body", [1.6, 1.4, -4.2], [6.0, 6.2, 8.4], p_obs, rot=[0, 0, -10], rot_pivot=[4.6, 1.4, 0])
    # Twin angled blast-chimneys on back w/ brass collars & white-hot tops
    for s in (-1, 1):
        cx = s * 4.4
        g.box("body", [cx - 1.8, -22.2, 3.6], [3.6, 15.2, 3.6], p_iron, rot=[-10, 0, s * 10], rot_pivot=[cx, -10.0, 5.2])
        g.box("body", [cx - 2.3, -23.8, 3.1], [4.6, 2.2, 4.6], p_brass, rot=[-10, 0, s * 10], rot_pivot=[cx, -10.0, 5.2])
        g.box("body", [cx - 1.6, -24.4, 3.8], [3.2, 1.4, 3.2], p_core, rot=[-10, 0, s * 10], rot_pivot=[cx, -10.0, 5.2], tag="glow")
    g.box("body", [-2.4, -13.0, 4.0], [4.8, 11.0, 2.4], p_obs)

    # Crowned volcanic great-helm w/ angled cheekplates & jagged spikes
    g.box("head", [-4.8, -9.6, -4.8], [9.6, 9.6, 9.6], p_obs)
    g.box("head", [-3.8, -5.8, -5.25], [7.6, 2.2, 0.9], p_core, tag="glow")
    g.box("head", [-5.4, -10.8, -5.4], [10.8, 1.8, 10.8], p_brass)
    g.box("head", [-5.4, -5.2, -5.1], [2.0, 5.0, 1.4], p_iron, rot=[0, -18, 0])
    g.box("head", [3.4, -5.2, -5.1], [2.0, 5.0, 1.4], p_iron, rot=[0, 18, 0])
    for cx, cz, ch in ((-4.2, -4.2, 4.6), (0.0, -4.6, 6.2), (4.2, -4.2, 4.6), (-4.2, 3.8, 3.8), (4.2, 3.8, 3.8)):
        g.box("head", [cx - 0.95, -10.8 - ch, cz - 0.95], [1.9, ch, 1.9], p_magma if cx == 0 else p_brass,
              tag="glow" if cx == 0 else "metal")

    # Right arm w/ tiered winged pauldron & colossal serrated Obsidian-Magma Greatsword
    g.box("right_arm", [-5.6, -2.0, -3.0], [5.6, 15.0, 6.0], p_obs)
    g.box("right_arm", [-8.0, -4.4, -4.4], [8.8, 5.8, 8.8], p_obs, rot=[0, 0, 14], rot_pivot=[-1.0, -2.0, 0])
    g.box("right_arm", [-7.2, -6.4, -3.2], [6.0, 2.4, 6.4], p_brass, rot=[0, 0, 14], rot_pivot=[-1.0, -2.0, 0])
    g.box("right_arm", [-9.4, -9.8, -1.6], [2.2, 5.6, 3.2], p_core, rot=[0, 0, -28], rot_pivot=[-7.5, -4.6, 0], tag="glow")
    # Greatsword held vertically (narrow in X, tall in Y) extending forward (-Z) and tilted slightly upward
    gpiv = [-3.2, 12.5, -1.0]
    grot = [-14, 0, 0]
    g.box("right_arm", [-4.3, 11.4, -5.4], [2.2, 2.2, 11.6], p_brass, rot=grot, rot_pivot=gpiv)
    g.box("right_arm", [-4.7, 6.4, -8.2], [3.0, 12.2, 3.0], p_brass, rot=grot, rot_pivot=gpiv)
    g.box("right_arm", [-4.9, 10.8, -9.7], [3.4, 3.4, 3.4], p_core, rot=[31, 0, 0], rot_pivot=gpiv, tag="glow")
    g.box("right_arm", [-4.2, 9.8, -34.8], [2.0, 5.4, 27.0], p_obs, rot=grot, rot_pivot=gpiv)
    g.box("right_arm", [-4.45, 11.6, -36.5], [2.5, 1.8, 28.6], p_core, rot=grot, rot_pivot=gpiv, tag="glow")
    g.box("right_arm", [-4.1, 10.7, -42.5], [1.8, 3.6, 8.2], p_magma, rot=grot, rot_pivot=gpiv, tag="glow")

    # Left arm w/ heavy forge buckler shield
    g.box("left_arm", [0.0, -2.0, -3.0], [5.6, 15.0, 6.0], p_obs)
    g.box("left_arm", [-0.8, -4.4, -4.4], [8.8, 5.8, 8.8], p_obs, rot=[0, 0, -14], rot_pivot=[1.0, -2.0, 0])
    g.box("left_arm", [1.2, -6.4, -3.2], [6.0, 2.4, 6.4], p_brass, rot=[0, 0, -14], rot_pivot=[1.0, -2.0, 0])
    g.box("left_arm", [7.2, -9.8, -1.6], [2.2, 5.6, 3.2], p_core, rot=[0, 0, 28], rot_pivot=[7.5, -4.6, 0], tag="glow")
    g.box("left_arm", [4.8, 4.0, -5.0], [2.4, 10.8, 10.0], p_grate, tag="glow")
    g.box("left_arm", [4.4, 3.4, -5.6], [3.0, 1.5, 11.2], p_brass)
    g.box("left_arm", [4.4, 13.8, -5.6], [3.0, 1.5, 11.2], p_brass)

    # Towering spiked greaves
    for pname in ("right_leg", "left_leg"):
        g.box(pname, [-3.05, 0.0, -3.05], [6.1, 15.0, 6.1], p_obs)
        g.box(pname, [-3.55, 8.2, -3.65], [7.1, 6.8, 7.3], p_brass)
        g.box(pname, [-3.4, 13.0, -4.2], [6.8, 2.2, 8.0], p_iron)

    return g.save("forge_deep", 1.28)


# ---------------------------------------------------------------------------
# 4. forge_guardian_one — Magma Beast (溶岩獣)
# ---------------------------------------------------------------------------
def build_guardian_one() -> GeoBuilder:
    g = GeoBuilder()
    p_basalt = make_basalt_magma(obsidian=False, seed=31, glow_thresh=0.10, bright_core=True)
    p_obs = make_basalt_magma(obsidian=True, seed=32, glow_thresh=0.09, bright_core=True)
    p_magma = make_magma_core(white_hot=True, seed=33)
    p_grate = make_grate(soul=False, seed=34)
    p_horn = make_horn()
    p_eye = make_visor_glow(soul=False)

    g.part("body", [0, 11.5, 0])
    g.part("neck", [0, -2.5, -9.5], "body")
    g.part("head", [0, -1.8, -5.0], "neck")
    g.part("jaw", [0, 2.4, -0.5], "head")
    g.part("front_right_leg", [-7.0, 12.0, -6.5])
    g.part("front_left_leg", [7.0, 12.0, -6.5])
    g.part("back_right_leg", [-6.2, 12.5, 7.2])
    g.part("back_left_leg", [6.2, 12.5, 7.2])
    g.part("tail_base", [0, -1.0, 10.5], "body")
    g.part("tail_mid", [0, 0.0, 6.5], "tail_base")
    g.part("tail_tip", [0, 0.0, 6.0], "tail_mid")

    # Massive arched armored volcanic carapace + magma vents + 7 graduated swept dorsal spikes
    g.box("body", [-7.4, -6.4, -10.2], [14.8, 10.8, 11.4], p_basalt)
    g.box("body", [-5.8, -5.0, 0.5], [11.6, 8.8, 10.6], p_basalt)
    g.box("body", [-5.0, -7.2, -9.4], [10.0, 1.8, 10.2], p_magma, tag="glow")
    g.box("body", [-9.0, -5.4, -9.4], [2.2, 6.8, 8.4], p_grate, tag="glow")
    g.box("body", [6.8, -5.4, -9.4], [2.2, 6.8, 8.4], p_grate, tag="glow")
    for idx, (zp, sh, sw) in enumerate([(-9.0, 4.6, 2.4), (-6.0, 6.6, 2.8), (-2.8, 7.8, 3.0),
                                        (0.6, 6.4, 2.8), (3.8, 5.2, 2.4), (6.6, 4.2, 2.0), (9.0, 3.4, 1.8)]):
        g.box("body", [-sw * 0.5, -6.6 - sh, zp], [sw, sh + 1.4, 2.4], p_obs if idx % 2 else p_magma,
              rot=[-18, 0, 0], rot_pivot=[0, -6.2, zp + 1.2], tag="glow" if idx % 2 == 0 else "metal")

    # Muscular neck + glowing throat seam
    g.box("neck", [-4.8, -4.4, -5.8], [9.6, 7.8, 6.8], p_basalt)
    g.box("neck", [-2.2, -5.9, -4.2], [4.4, 2.2, 4.6], p_magma, tag="glow")

    # Horned draconic-hound skull + brows + nostrils + multi-segment curved obsidian horns
    g.box("head", [-5.2, -5.0, -8.0], [10.4, 6.8, 8.4], p_obs)
    g.box("head", [-4.0, -3.4, -12.8], [8.0, 4.6, 5.6], p_basalt)
    g.box("head", [-4.4, -4.2, -8.6], [2.6, 1.3, 1.4], p_eye, rot=[0, 0, 12], tag="glow")
    g.box("head", [1.8, -4.2, -8.6], [2.6, 1.3, 1.4], p_eye, rot=[0, 0, -12], tag="glow")
    g.box("head", [-3.0, -2.6, -13.2], [1.4, 1.2, 0.8], p_magma, tag="glow")
    g.box("head", [1.6, -2.6, -13.2], [1.4, 1.2, 0.8], p_magma, tag="glow")
    for s in (-1, 1):
        hx = s * 5.2
        g.box("head", [hx - 1.2, -8.0, -2.8], [2.4, 4.2, 4.6], p_horn, rot=[24, s * -10, s * 14], rot_pivot=[hx, -4.4, -1.5])
        g.box("head", [hx + s * 0.6 - 0.9, -10.8, 0.6], [1.8, 3.0, 4.8], p_obs, rot=[38, s * -16, s * 18], rot_pivot=[hx + s * 0.6, -8.0, 1.6])

    # Hinged lower jaw w/ white-hot furnace throat & 6 sharp fangs
    g.box("jaw", [-3.8, -0.4, -11.6], [7.6, 3.0, 11.6], p_basalt)
    g.box("jaw", [-3.0, -1.1, -10.6], [6.0, 1.1, 8.8], p_magma, tag="glow")
    for tx in (-3.2, -1.8, -0.4, 0.9, 2.2, 3.0):
        fh = 2.0 if abs(tx) > 2.5 else 1.4
        g.box("jaw", [tx - 0.45, -0.5 - fh, -10.8], [0.9, fh, 0.9], p_horn)

    # 4 armored legs w/ elbow plates & 3 curved talons each
    for pname, lw, lh in [
        ("front_right_leg", 4.8, 12.0), ("front_left_leg", 4.8, 12.0),
        ("back_right_leg", 4.4, 11.5), ("back_left_leg", 4.4, 11.5),
    ]:
        g.box(pname, [-lw / 2, -1.0, -lw / 2], [lw, lh - 1.4, lw], p_basalt)
        g.box(pname, [-lw / 2 - 0.4, lh - 4.4, -lw / 2 - 0.5], [lw + 0.8, 4.4, lw + 0.8], p_obs)
        g.box(pname, [-lw / 2 - 0.5, 2.0, -lw / 2 - 0.6], [lw + 1.0, 2.2, 1.6], p_magma, tag="glow")
        for cx in (-lw * 0.36, 0.0, lw * 0.36):
            g.box(pname, [cx - 0.5, lh - 2.0, -lw / 2 - 2.4], [1.0, 2.0, 2.4], p_horn, rot=[14, 0, 0])

    # 3-segment spiked tail ending in jagged magma club!
    g.box("tail_base", [-3.2, -2.8, 0.0], [6.4, 5.2, 7.0], p_basalt)
    g.box("tail_base", [-1.1, -5.2, 1.8], [2.2, 2.8, 3.2], p_magma, rot=[-18, 0, 0], tag="glow")
    g.box("tail_mid", [-2.4, -2.2, 0.0], [4.8, 4.2, 6.6], p_obs)
    g.box("tail_mid", [-0.9, -4.4, 1.8], [1.8, 2.4, 2.8], p_magma, rot=[-18, 0, 0], tag="glow")
    g.box("tail_tip", [-2.0, -1.8, 0.0], [4.0, 3.6, 6.0], p_magma, tag="glow")
    g.box("tail_tip", [-3.4, -1.2, 2.8], [6.8, 2.4, 3.6], p_obs, rot=[0, 45, 0], rot_pivot=[0, 0, 4.6])
    g.box("tail_tip", [-1.4, -3.2, 3.2], [2.8, 6.4, 2.8], p_obs)

    return g.save("forge_guardian_one", 1.38)


# ---------------------------------------------------------------------------
# 5. forge_guardian_two — Ancient Blacksmith Spirit (古代の鍛冶師の霊)
# ---------------------------------------------------------------------------
def build_guardian_two() -> GeoBuilder:
    g = GeoBuilder()
    p_cloth = make_soul_cloth(seed=41)
    p_iron = make_iron(rust=False, rivets=True, seed=42)
    p_obs = make_basalt_magma(obsidian=True, seed=43, glow_thresh=0.05)
    p_brass = make_brass(rivets=True, seed=44)
    p_soul = make_soul_core(seed=45)
    p_grate = make_grate(soul=True, seed=46)
    p_eye = make_visor_glow(soul=True)

    g.part("body", [0, 8.0, 0])
    g.part("head", [0, -14.5, 0], "body")
    g.part("mantle_front", [0, 0.0, -3.4], "body")
    g.part("mantle_back", [0, 0.0, 3.4], "body")
    g.part("mantle_left", [5.2, 0.0, 0], "body")
    g.part("mantle_right", [-5.2, 0.0, 0], "body")
    g.part("right_arm", [-7.0, -12.0, 0], "body")
    g.part("left_arm", [7.0, -12.0, 0], "body")

    # Soot-dark forge apron & exposed cyan-gold spirit furnace chest
    g.box("body", [-5.8, -14.5, -3.6], [11.6, 14.5, 7.2], p_cloth)
    g.box("body", [-3.8, -12.2, -4.2], [7.6, 7.8, 1.0], p_grate, tag="glow")
    g.box("body", [-4.6, -13.0, -4.6], [9.2, 1.3, 0.9], p_brass)
    g.box("body", [-4.6, -5.4, -4.6], [9.2, 1.3, 0.9], p_brass)
    g.box("body", [-6.6, -1.6, -4.1], [13.2, 3.0, 8.2], p_brass)

    # Tattered floating soul-hemmed cloak panels
    g.box("mantle_front", [-4.8, 0.0, -0.6], [9.6, 11.8, 1.2], p_cloth)
    g.box("mantle_front", [-3.0, 11.2, -0.5], [6.0, 4.8, 1.0], p_cloth)
    g.box("mantle_back", [-6.4, 0.0, -0.6], [12.8, 14.6, 1.4], p_cloth)
    g.box("mantle_left", [-0.6, 0.0, -3.6], [1.4, 12.8, 7.2], p_cloth)
    g.box("mantle_right", [-0.8, 0.0, -3.6], [1.4, 12.8, 7.2], p_cloth)

    # Hooded horned iron-smith mask with blazing cyan eyes
    g.box("head", [-4.6, -9.0, -4.6], [9.2, 9.0, 9.2], p_cloth)
    g.box("head", [-3.9, -8.0, -5.05], [7.8, 7.8, 1.3], p_iron)
    g.box("head", [-2.7, -5.2, -5.35], [2.1, 1.5, 0.6], p_eye, tag="glow")
    g.box("head", [0.6, -5.2, -5.35], [2.1, 1.5, 0.6], p_eye, tag="glow")
    for s in (-1, 1):
        hx = s * 5.2
        g.box("head", [hx - 1.2, -13.2, -1.2], [2.4, 5.8, 2.4], p_brass, rot=[0, 0, s * 20], rot_pivot=[hx, -8.4, 0])
        g.box("head", [hx + s * 1.4 - 0.8, -16.4, -0.9], [1.6, 3.8, 1.6], p_soul, rot=[0, 0, s * -10], rot_pivot=[hx + s * 1.4, -12.8, -0.1], tag="glow")

    # Right arm w/ colossal rune-etched Celestial Iron Sledgehammer
    g.box("right_arm", [-4.6, -1.6, -2.5], [4.6, 13.4, 5.0], p_cloth)
    g.box("right_arm", [-6.6, -4.0, -3.8], [7.0, 5.4, 7.6], p_iron, rot=[0, 0, 14], rot_pivot=[-1.0, -1.8, 0])
    g.box("right_arm", [-3.3, 10.2, -24.5], [1.9, 1.9, 31.0], p_iron)
    g.box("right_arm", [-6.8, 6.0, -28.5], [9.0, 9.6, 7.2], p_obs)
    g.box("right_arm", [-7.3, 7.0, -27.0], [10.0, 7.6, 4.4], p_soul, tag="glow")
    g.box("right_arm", [-7.2, 5.6, -29.0], [9.8, 1.5, 8.2], p_brass)
    g.box("right_arm", [-7.2, 15.2, -29.0], [9.8, 1.5, 8.2], p_brass)

    # Left arm w/ anvil-horn pauldron & ringed floating soul-forge orb
    g.box("left_arm", [0.0, -1.6, -2.5], [4.6, 13.4, 5.0], p_cloth)
    g.box("left_arm", [-0.6, -4.4, -4.5], [8.8, 5.8, 9.0], p_iron, rot=[0, 0, -14], rot_pivot=[1.0, -1.8, 0])
    g.box("left_arm", [1.4, -6.2, -3.1], [6.2, 2.0, 6.2], p_brass)
    g.box("left_arm", [1.2, 11.2, -4.4], [3.6, 3.6, 3.6], p_soul, rot=[25, 45, 0], tag="glow")
    g.box("left_arm", [0.2, 12.6, -5.4], [5.6, 0.8, 5.6], p_brass, rot=[20, 0, 15])

    # Grand 16-segment open octagonal Soul-Rune Forge Halo behind head
    g.part("halo", [0, -20.5, 5.8], "body")
    r_h = 12.4
    for i in range(16):
        a = i * math.tau / 16.0
        mx, my = math.cos(a) * r_h, math.sin(a) * r_h
        slen = 2.0 * r_h * math.sin(math.pi / 16.0) + 0.55
        g.box("halo", [mx - slen * 0.5, my - 0.85, -0.65], [slen, 1.7, 1.3],
              p_brass if i % 2 == 0 else p_soul,
              rot=[0, 0, math.degrees(a) + 90.0], rot_pivot=[mx, my, 0.0],
              tag="glow" if i % 2 else "halo")
    for i in range(4):
        a = i * math.tau / 4.0
        mx, my = math.cos(a) * (r_h + 2.2), math.sin(a) * (r_h + 2.2)
        g.box("halo", [mx - 1.2, my - 2.6, -0.9], [2.4, 5.2, 1.8], p_soul,
              rot=[0, 0, math.degrees(a) - 90.0], rot_pivot=[mx, my, 0.0], tag="glow")
    g.box("halo", [-11.8, -0.7, -0.45], [23.6, 1.4, 0.9], p_iron)
    g.box("halo", (-0.7, -11.8, -0.45), [1.4, 23.6, 0.9], p_iron)

    return g.save("forge_guardian_two", 1.38)


# ---------------------------------------------------------------------------
# 6. furnace_heart — GRAND BOSS (Cathedral Furnace + 4 Legendary Floating Weapons!)
#    weapon_1/2/3/4 built pointing along +Y for 1:1 VolcanoWeaponRenderer parity!
# ---------------------------------------------------------------------------
def build_furnace_heart() -> GeoBuilder:
    g = GeoBuilder()
    p_obs = make_basalt_magma(obsidian=True, seed=51, glow_thresh=0.09, bright_core=True)
    p_iron = make_iron(rust=False, rivets=True, seed=52)
    p_brass = make_brass(rivets=True, seed=53)
    p_core = make_magma_core(white_hot=True, seed=54)
    p_magma = make_magma_core(white_hot=False, seed=55)
    p_grate = make_grate(soul=False, seed=56)

    g.part("crucible", [0, 6.0, 0])
    g.part("core", [0, 0.0, 0], "crucible")
    g.part("ring_outer", [0, 0.0, 0], "crucible")
    g.part("ring_inner", [0, 0.0, 0], "crucible")
    g.part("weapon_1", [-19.5, -2.0, -10.5], "crucible")
    g.part("weapon_2", [19.5, -2.0, -10.5], "crucible")
    g.part("weapon_3", [-17.5, 6.0, 11.5], "crucible")
    g.part("weapon_4", [17.5, 6.0, 11.5], "crucible")

    # 8-sided obsidian-iron-brass cathedral blast furnace cage
    for sx in (-8.8, 6.2):
        for sz in (-8.8, 6.2):
            g.box("crucible", [sx, -11.4, sz], [2.6, 22.8, 2.6], p_iron)
            g.box("crucible", [sx - 0.3, -12.6, sz - 0.3], [3.2, 2.2, 3.2], p_brass)
    for ang_deg in (45.0, 135.0, 225.0, 315.0):
        a = math.radians(ang_deg)
        mx, mz = math.cos(a) * 10.6, math.sin(a) * 10.6
        g.box("crucible", [mx - 1.2, -9.0, mz - 1.2], [2.4, 18.0, 2.4], p_obs,
              rot=[0, -ang_deg, 0], rot_pivot=[mx, 0, mz])
    g.box("crucible", [-10.4, -12.4, -10.4], [20.8, 3.2, 20.8], p_obs)
    g.box("crucible", [-11.2, -13.4, -11.2], [22.4, 1.5, 22.4], p_brass)
    g.box("crucible", [-9.4, 9.0, -9.4], [18.8, 3.4, 18.8], p_obs)
    g.box("crucible", [-10.2, 11.2, -10.2], [20.4, 1.4, 20.4], p_brass)
    g.box("crucible", [-6.0, 12.6, -6.0], [12.0, 4.4, 12.0], p_iron)
    g.box("crucible", [-3.0, 16.8, -3.0], [6.0, 4.4, 6.0], p_magma, tag="glow")
    # Upper chimney crown + 4 angled exhaust spires
    g.box("crucible", [-6.4, -18.2, -6.4], [12.8, 5.8, 12.8], p_grate, tag="glow")
    for sx in (-1, 1):
        for sz in (-1, 1):
            px, pz = sx * 6.4, sz * 6.4
            g.box("crucible", [px - 1.3, -24.8, pz - 1.3], [2.6, 13.0, 2.6], p_brass,
                  rot=[sz * -8, 0, sx * 8], rot_pivot=[px, -13.0, pz])
            g.box("crucible", [px - 1.65, -26.2, pz - 1.65], [3.3, 2.2, 3.3], p_core,
                  rot=[sz * -8, 0, sx * 8], rot_pivot=[px, -13.0, pz], tag="glow")

    # Multi-faceted crossed incandescent heart core
    g.box("core", [-5.4, -5.4, -5.4], [10.8, 10.8, 10.8], p_core, tag="glow")
    g.box("core", [-4.6, -4.6, -4.6], [9.2, 9.2, 9.2], p_magma, rot=[35.0, 45.0, 0.0], tag="glow")
    g.box("core", [-3.2, -3.2, -3.2], [6.4, 6.4, 6.4], p_core, rot=[0, 45, 45], tag="glow")

    # Two 16-segment counter-rotating gyroscopic forge rings w/ brass teeth & glowing nodes
    for rname, rad, thick, depth, count in [
        ("ring_outer", 16.2, 2.0, 2.2, 16),
        ("ring_inner", 12.6, 1.6, 1.8, 12),
    ]:
        for i in range(count):
            a = i * math.tau / count
            mx, mz = math.cos(a) * rad, math.sin(a) * rad
            slen = 2.0 * rad * math.sin(math.pi / count) + 0.65
            g.box(rname, [mx - slen * 0.5, -thick * 0.5, mz - depth * 0.5], [slen, thick, depth],
                  p_brass if i % 2 == 0 else p_obs,
                  rot=[0, -math.degrees(a) + 90.0, 0], rot_pivot=[mx, 0, mz])
            if i % 4 == 0:
                g.box(rname, [mx - 1.4, -1.6, mz - 1.4], [2.8, 3.2, 2.8], p_core, tag="glow")

    # 4 LEGENDARY SCULPTED FLOATING WEAPONS (all pointing +Y matching VolcanoWeaponRenderer!)
    # weapon_1 & weapon_2: Winged-Crossguard Tapered Molten Greatswords
    for wn in ("weapon_1", "weapon_2"):
        g.box(wn, [-1.2, -13.6, -1.2], [2.4, 2.0, 2.4], p_core, rot=[0, 45, 0], tag="glow")  # pommel gem
        g.box(wn, [-0.85, -11.6, -0.85], [1.7, 6.6, 1.7], p_brass)  # grip
        g.box(wn, [-4.2, -5.2, -1.3], [8.4, 2.0, 2.6], p_brass)  # crossguard
        g.box(wn, [-6.4, -4.4, -1.0], [3.0, 1.6, 2.0], p_brass, rot=[0, 0, -28], rot_pivot=[-4.0, -4.2, 0])
        g.box(wn, [3.4, -4.4, -1.0], [3.0, 1.6, 2.0], p_brass, rot=[0, 0, 28], rot_pivot=[4.0, -4.2, 0])
        g.box(wn, [-1.4, -5.8, -1.55], [2.8, 3.2, 3.1], p_core, rot=[0, 0, 45], tag="glow")
        g.box(wn, [-2.2, -3.4, -0.85], [4.4, 12.2, 1.7], p_obs)
        g.box(wn, [-1.7, 8.6, -0.75], [3.4, 5.4, 1.5], p_obs)
        g.box(wn, [-0.75, -3.0, -1.1], [1.5, 18.6, 2.2], p_core, tag="glow")
        g.box(wn, [-0.95, 13.8, -0.6], [1.9, 3.6, 1.2], p_core, tag="glow")

    # weapon_3: Chamfered Obsidian-Brass Anvil Warhammer
    g.box("weapon_3", [-1.3, -12.6, -1.3], [2.6, 2.2, 2.6], p_brass)
    g.box("weapon_3", [-0.95, -10.4, -0.95], [1.9, 18.2, 1.9], p_iron)
    g.box("weapon_3", [-1.35, 3.2, -1.35], [2.7, 2.0, 2.7], p_brass)
    g.box("weapon_3", [-4.8, 7.2, -3.3], [9.6, 6.8, 6.6], p_obs)
    g.box("weapon_3", [-5.4, 8.2, -2.1], [10.8, 4.8, 4.2], p_magma, tag="glow")
    g.box("weapon_3", [-5.2, 6.6, -3.7], [10.4, 1.4, 7.4], p_brass)
    g.box("weapon_3", [-5.2, 13.2, -3.7], [10.4, 1.4, 7.4], p_brass)
    g.box("weapon_3", [-2.2, 14.2, -1.8], [4.4, 1.6, 3.6], p_core, tag="glow")

    # weapon_4: Double-Barbed White-Hot Molten Halberd-Spear
    g.box("weapon_4", [-1.1, -15.6, -1.1], [2.2, 2.0, 2.2], p_brass)
    g.box("weapon_4", [-0.72, -13.8, -0.72], [1.44, 23.0, 1.44], p_iron)
    g.box("weapon_4", [-2.2, 8.2, -1.4], [4.4, 5.2, 2.8], p_brass)
    g.box("weapon_4", [-4.8, 9.6, -0.8], [3.2, 5.2, 1.6], p_magma, rot=[0, 0, -24], rot_pivot=[-2.0, 11.0, 0], tag="glow")
    g.box("weapon_4", [1.6, 9.6, -0.8], [3.2, 5.2, 1.6], p_magma, rot=[0, 0, 24], rot_pivot=[2.0, 11.0, 0], tag="glow")
    g.box("weapon_4", [-1.45, 13.0, -0.95], [2.9, 6.4, 1.9], p_obs)
    g.box("weapon_4", [-0.85, 14.2, -1.1], [1.7, 9.2, 2.2], p_core, tag="glow")

    return g.save("furnace_heart", 1.72)


# ---------------------------------------------------------------------------
# Faithful Hierarchical Preview Renderer (exact MC PartPose Z -> Y -> X!)
# ---------------------------------------------------------------------------
def rot_euler_zyx(p: tuple[float, float, float], rot_deg: list[float]) -> tuple[float, float, float]:
    rx, ry, rz = (math.radians(a) for a in rot_deg)
    x, y, z = p
    if rx != 0.0:
        c, s = math.cos(rx), math.sin(rx)
        y, z = y * c - z * s, y * s + z * c
    if ry != 0.0:
        c, s = math.cos(ry), math.sin(ry)
        x, z = x * c + z * s, -x * s + z * c
    if rz != 0.0:
        c, s = math.cos(rz), math.sin(rz)
        x, y = x * c - y * s, x * s + y * c
    return (x, y, z)


def apply_chain(p: tuple[float, float, float], bname: str, pmap: dict[str, dict[str, Any]]) -> tuple[float, float, float]:
    cur = bname
    while cur is not None:
        b = pmap[cur]
        if "rotation" in b:
            p = rot_euler_zyx(p, b["rotation"])
        px, py, pz = b["pivot"]
        p = (p[0] + px, p[1] + py, p[2] + pz)
        cur = b.get("parent")
    return p


def sample_col(base: Image.Image, glow: Image.Image, uv: list[int], sx: float, sy: float, sz: float, fname: str):
    u, v = uv[0], uv[1]
    iw, ih, id_ = max(1, int(round(sx))), max(1, int(round(sy))), max(1, int(round(sz)))
    rx, ry, rw, rh = {
        "top": (u + id_, v, iw, id_), "bot": (u + id_ + iw, v, iw, id_),
        "right": (u, v + id_, id_, ih), "front": (u + id_, v + id_, iw, ih),
        "left": (u + id_ + iw, v + id_, id_, ih), "back": (u + 2 * id_ + iw, v + id_, iw, ih),
    }[fname]
    bpx, gpx = base.load(), glow.load()
    rs = gs = bs = gr = gg = gb = ga = n = 0
    for yy in range(ry, ry + rh, max(1, rh // 4)):
        for xx in range(rx, rx + rw, max(1, rw // 4)):
            c = bpx[xx, yy]; g = gpx[xx, yy]
            rs += c[0]; gs += c[1]; bs += c[2]
            gr += g[0] * g[3]; gg += g[1] * g[3]; gb += g[2] * g[3]; ga += g[3]
            n += 1
    if n == 0:
        return (120, 120, 120), False
    col = (rs // n, gs // n, bs // n)
    if ga > 40 * n:
        return lrgb(col, (gr // max(1, ga), gg // max(1, ga), gb // max(1, ga)), min(0.85, ga / (255.0 * n))), True
    return col, False


def render_model(
    gb: GeoBuilder, size: tuple[int, int], yaw: float, pitch: float = 5.0,
    scale_px: float = 4.0, target: tuple[float, float, float] = (0.0, 2.0, 0.0),
    only_part: str | None = None, bg: tuple[int, int, int] = (20, 16, 20),
) -> Image.Image:
    w, h = size
    im = Image.new("RGBA", (w, h), bg + (255,))
    d = ImageDraw.Draw(im)
    quads = []
    for part in gb.parts:
        bname = part["name"]
        if only_part is not None and bname != only_part:
            continue
        for bx in part["boxes"]:
            ox, oy, oz = bx["origin"]
            sx, sy, sz = bx["size"]
            vs = {
                "000": (ox, oy, oz), "100": (ox + sx, oy, oz), "110": (ox + sx, oy + sy, oz), "010": (ox, oy + sy, oz),
                "001": (ox, oy, oz + sz), "101": (ox + sx, oy, oz + sz), "111": (ox + sx, oy + sy, oz + sz), "011": (ox, oy + sy, oz + sz),
            }
            if "rot" in bx:
                rp = bx["rot_pivot"]
                for k, pt in vs.items():
                    rel = (pt[0] - rp[0], pt[1] - rp[1], pt[2] - rp[2])
                    rr = rot_euler_zyx(rel, bx["rot"])
                    vs[k] = (rr[0] + rp[0], rr[1] + rp[1], rr[2] + rp[2])
            for k, pt in vs.items():
                wp = pt if only_part is not None else apply_chain(pt, bname, gb.pmap)
                rel = (wp[0] - target[0], wp[1] - target[1], wp[2] - target[2])
                vs[k] = rot_euler_zyx(rel, [pitch, yaw, 0.0])

            for fname, ks in [
                ("front", ("000", "100", "110", "010")), ("back", ("101", "001", "011", "111")),
                ("right", ("001", "000", "010", "011")), ("left", ("100", "101", "111", "110")),
                ("top", ("001", "101", "100", "000")), ("bot", ("010", "110", "111", "011")),
            ]:
                ps = [vs[k] for k in ks]
                e1 = (ps[1][0] - ps[0][0], ps[1][1] - ps[0][1], ps[1][2] - ps[0][2])
                e2 = (ps[3][0] - ps[0][0], ps[3][1] - ps[0][1], ps[3][2] - ps[0][2])
                nx = e1[1] * e2[2] - e1[2] * e2[1]
                ny = e1[2] * e2[0] - e1[0] * e2[2]
                nz = e1[0] * e2[1] - e1[1] * e2[0]
                nl = math.sqrt(nx * nx + ny * ny + nz * nz) or 1.0
                ld = max(0.0, (nx * (-0.3) + ny * (-0.5) + nz * (-0.75)) / nl)
                col, is_gl = sample_col(gb.base, gb.glow, bx["uv"], sx, sy, sz, fname)
                sh = (0.98 + 0.08 * ld) if (is_gl or bx.get("tag") == "glow") else (0.68 + 0.42 * ld)
                fc = (clamp(col[0] * sh), clamp(col[1] * sh), clamp(col[2] * sh), 255)
                edge = (255, 224, 146, 255) if (is_gl or bx.get("tag") == "glow") else (
                    clamp(fc[0] * 0.58), clamp(fc[1] * 0.58), clamp(fc[2] * 0.58), 255)
                z_avg = sum(p[2] for p in ps) * 0.25
                proj = [(w * 0.5 + p[0] * scale_px / (1.0 + p[2] * 0.004),
                         h * 0.5 + p[1] * scale_px / (1.0 + p[2] * 0.004)) for p in ps]
                quads.append((z_avg, proj, fc, edge))

    quads.sort(key=lambda q: -q[0])
    for _, proj, fc, edge in quads:
        d.polygon(proj, fill=fc, outline=edge)
    return im


def load_font(sz: int) -> ImageFont.ImageFont:
    for fp in ("C:/Windows/Fonts/meiryo.ttc", "C:/Windows/Fonts/YuGothM.ttc", "C:/Windows/Fonts/arial.ttf"):
        if Path(fp).exists():
            try:
                return ImageFont.truetype(fp, sz)
            except OSError:
                pass
    return ImageFont.load_default()


def make_sheet(filename: str, title: str, rows: list[tuple[str, GeoBuilder, float, tuple[float, float, float]]],
               extra_weapons: GeoBuilder | None = None) -> None:
    W = 1480
    H = 980 if extra_weapons is None else 1180
    canvas = Image.new("RGBA", (W, H), (16, 12, 16, 255))
    d = ImageDraw.Draw(canvas)
    ft, fm, fs = load_font(22), load_font(14), load_font(12)
    d.rectangle([0, 0, W, 56], fill=(32, 20, 22, 255))
    d.line([(0, 56), (W, 56)], fill=BRASS_HI + (255,), width=2)
    d.text((20, 14), title, fill=MAGMA_HOT + (255,), font=ft)

    y = 70
    for label, gb, sc, tgt in rows:
        d.rounded_rectangle([20, y, W - 20, y + 286], radius=8, fill=(24, 18, 22, 255), outline=BRASS + (220,), width=2)
        d.text((34, y + 8), label, fill=BRASS_HI + (255,), font=fm)
        x = 34
        for vlbl, yaw, pitch, vw in [("正面 FRONT", 0.0, 5.0, 340), ("側面 SIDE", 90.0, 5.0, 340),
                                     ("斜め 3/4", 32.0, 10.0, 360), ("背面 BACK", 180.0, 5.0, 340)]:
            im = render_model(gb, (vw, 240), yaw, pitch, sc, tgt)
            canvas.paste(im, (x, y + 34))
            d.rectangle([x, y + 34, x + vw - 1, y + 273], outline=(78, 52, 42, 255))
            d.text((x + 8, y + 40), vlbl, fill=MAGMA_HOT + (255,), font=fs)
            x += vw + 12
        y += 300

    if extra_weapons is not None:
        d.rounded_rectangle([20, y, W - 20, H - 16], radius=8, fill=(24, 18, 22, 255), outline=MAGMA_MID + (220,), width=2)
        d.text((34, y + 8), "炉の心臓 — 実体分離する浮遊4武具 拡大プレビュー（VolcanoWeaponRenderer 1:1 形状）", fill=MAGMA_HOT + (255,), font=fm)
        wx = 40
        for wname, wlbl, wsc, wtgt in [
            ("weapon_1", "weapon_1：双溶大剣（左）", 3.3, (0, 2.5, 0)),
            ("weapon_2", "weapon_2：双溶大剣（右）", 3.3, (0, 2.5, 0)),
            ("weapon_3", "weapon_3：黒曜大槌メテオ", 3.4, (0, 2.0, 0)),
            ("weapon_4", "weapon_4：白熱溶槍ハルバード", 3.0, (0, 4.5, 0)),
        ]:
            wim = render_model(extra_weapons, (336, 152), 24.0, 8.0, wsc, wtgt, only_part=wname, bg=(20, 14, 18))
            canvas.paste(wim, (wx, y + 34))
            d.rectangle([wx, y + 34, wx + 335, y + 185], outline=BRASS + (255,))
            d.text((wx + 8, y + 164), wlbl, fill=BRASS_HI + (255,), font=fs)
            wx += 352

    for out_d in (PREV_BUILD, PREV_ART):
        canvas.save(out_d / filename)
    print(f"Saved {filename}")


def main() -> None:
    print("Building 6 overhauled Volcano Forge 512x512 models...")
    m_up = build_forge_upper()
    m_mid = build_forge_middle()
    m_deep = build_forge_deep()
    g_one = build_guardian_one()
    g_two = build_guardian_two()
    heart = build_furnace_heart()

    make_sheet(
        "volcano_mobs_overhaul_preview.png",
        "火山の鍛冶場 — 通常敵3層 3Dモデル大幅改修（512×512 アトラス・多層造形・固有武器）",
        [
            ("上層：灰燼の鍛冶兵 (forge_upper) — 火格子胸甲・革エプロン・火鋏＋灼熱火塊", m_up, 5.2, (0.0, 6.0, -2.0)),
            ("中層：溶鉄の鍛冶重兵 (forge_middle) — 双ボイラー煙突・湾曲牛角・面取り鍛冶大槌", m_mid, 4.4, (0.0, 4.0, -4.0)),
            ("深層：深層業火の巨兵 (forge_deep) — 白熱炉心胸・双煙突・冠大兜・鋸歯溶岩大剣", m_deep, 3.6, (0.0, 2.0, -8.0)),
        ],
    )
    make_sheet(
        "volcano_bosses_overhaul_preview.png",
        "火山の鍛冶場 — 守護者2体 & 大ボス「炉の心臓」3Dモデル大幅改修（512×512・浮遊4武具）",
        [
            ("第一守護者：溶岩獣 (forge_guardian_one) — 7枚背棘・湾曲角・牙付き開閉顎・3本鉤爪・棘棍棒尾", g_one, 4.0, (0.0, 8.0, 0.0)),
            ("第二守護者：古代の鍛冶師の霊 (forge_guardian_two) — 魂火炉心・16分割刻印光輪・蒼白霊槌・浮遊宝珠", g_two, 3.5, (0.0, 0.0, -4.0)),
            ("大ボス：炉の心臓 (furnace_heart) — 八角形溶鉱炉・2重ジャイロ輪・伝説浮遊4武具", heart, 2.9, (0.0, 2.0, 0.0)),
        ],
        extra_weapons=heart,
    )


if __name__ == "__main__":
    main()
