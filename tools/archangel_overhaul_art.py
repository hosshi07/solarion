#!/usr/bin/env python3
"""High-detail Archangel Boss (大天使 / solarion:archangel) 3D model overhaul generator.

Fixes every visual issue reported by the user:
  1. Authentic sculpted angelic feathered wings (anatomical arched wing-arm, carpal crest,
     golden alula filigree, layered covert plumes, and curved tapered primary/secondary
     flight feathers with painted rachis quills & herringbone barb shading — NO rigid planks).
     Upper pair sweeps high & wide OUTSIDE the halo so head & halo stay unobstructed.
  2. Unmistakably clear articulated arms & porcelain hands (deep celestial-cobalt silk
     undersleeves contrasting ivory vambraces, gilded cuffs, sculpted palm + thumb + fingers).
     Right hand wields the Radiant Law Greatsword cleanly outward-downward (clear of face/halo).
     Left hand is raised gracefully open-palm cradling a glowing floating Law Orb.
  3. Radiant, unmistakable dual halos:
     - halo_vertical: 16-segment open golden sun-wheel behind head (rotates around Z so it
       never turns edge-on through the head!) with concentric filigree ring, spokes & 12 rays.
     - halo_crown: slender floating golden crown ring hovering above the imperial diadem.
  4. High-detail 512x512 multi-material atlas with deterministic shelf UV packer (zero overlap)
     and faithful multi-angle + 3 close-up zoom preview image.

Outputs:
  - src/main/resources/assets/solarion/models/entity/archangel.geo.json
  - src/main/resources/assets/solarion/textures/entity/archangel.png
  - src/main/resources/assets/solarion/textures/entity/archangel_glow.png
  - build/law_temple_previews/archangel_overhaul_preview.png
  - artifact law_temple_previews/archangel_overhaul_preview.png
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
PREV_BUILD = ROOT / "build/law_temple_previews"
PREV_ART = Path(r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc\law_temple_previews")

for d in (M_ENT, T_ENT, PREV_BUILD, PREV_ART):
    d.mkdir(parents=True, exist_ok=True)

ATLAS_W = 512
ATLAS_H = 512

# ---- Rich Multi-Material Celestial Palette ----
IVORY_HI   = (255, 254, 250)
IVORY      = (244, 242, 238)
IVORY_SH   = (212, 214, 224)
SILVER_DK  = (146, 156, 182)

COBALT_HI  = (68, 126, 236)
COBALT     = (28, 62, 162)
COBALT_DK  = (14, 28, 84)

GOLD_BRIGHT = (255, 242, 162)
GOLD_HI    = (248, 206, 86)
GOLD       = (224, 166, 44)
GOLD_SH    = (168, 112, 26)
BRONZE_DK  = (108, 68, 18)

SKIN_HI    = (254, 236, 226)
SKIN       = (246, 218, 204)
SKIN_SH    = (218, 180, 164)
SKIN_BLUSH = (242, 178, 176)

HAIR_HI    = (255, 246, 212)
HAIR       = (242, 218, 152)
HAIR_SH    = (194, 162, 98)
HAIR_DK    = (146, 116, 66)

FEATHER_HI = (255, 255, 254)
FEATHER    = (244, 246, 252)
FEATHER_SH = (212, 220, 236)
FEATHER_DK = (164, 176, 204)
QUILL      = (226, 222, 210)

AZURE_GLOW = (186, 234, 255)
RADIANT    = (255, 248, 196)
RADIANT_WH = (255, 254, 240)
SWORD_CORE = (242, 250, 255)
SWORD_EDGE = (146, 214, 255)


def clamp(v: float, lo: int = 0, hi: int = 255) -> int:
    return int(max(lo, min(hi, round(v))))


def lrgb(c1: tuple[int, int, int], c2: tuple[int, int, int], t: float) -> tuple[int, int, int]:
    t = max(0.0, min(1.0, t))
    return (
        clamp(c1[0] + (c2[0] - c1[0]) * t),
        clamp(c1[1] + (c2[1] - c1[1]) * t),
        clamp(c1[2] + (c2[2] - c1[2]) * t),
    )


class ShelfPacker:
    """Deterministic zero-overlap UV shelf packer for 512x512 Minecraft entity atlases."""

    def __init__(self, width: int, height: int) -> None:
        self.w = width
        self.h = height
        self.x = 1
        self.y = 1
        self.shelf_h = 0
        self.used: list[tuple[int, int, int, int]] = []

    def alloc(self, sx: float, sy: float, sz: float) -> tuple[int, int, int, int, int]:
        # Match Minecraft integer box UV footprint cleanly
        iw = max(1, int(round(sx)))
        ih = max(1, int(round(sy)))
        id_ = max(1, int(round(sz)))
        rw = 2 * id_ + 2 * iw
        rh = id_ + ih
        pad = 2
        if self.x + rw + pad > self.w:
            self.x = 1
            self.y += self.shelf_h + pad
            self.shelf_h = 0
        assert self.y + rh + pad <= self.h, f"Atlas overflow at y={self.y} + {rh} > {self.h}"
        u, v = self.x, self.y
        self.x += rw + pad
        self.shelf_h = max(self.shelf_h, rh)
        self.used.append((u, v, rw, rh))
        return u, v, iw, ih, id_


def paint_box(
    base: Image.Image,
    glow: Image.Image,
    u: int,
    v: int,
    iw: int,
    ih: int,
    id_: int,
    base_fn: Callable[[int, int, int, int, str], tuple[int, int, int, int]],
    glow_fn: Callable[[int, int, int, int, str], tuple[int, int, int, int]] | None = None,
) -> None:
    regions = [
        (u + id_, v, iw, id_, "top"),
        (u + id_ + iw, v, iw, id_, "bot"),
        (u, v + id_, id_, ih, "right"),
        (u + id_, v + id_, iw, ih, "front"),
        (u + id_ + iw, v + id_, id_, ih, "left"),
        (u + 2 * id_ + iw, v + id_, iw, ih, "back"),
    ]
    bpx = base.load()
    gpx = glow.load()
    for rx, ry, rw, rh, fname in regions:
        for yy in range(rh):
            for xx in range(rw):
                bpx[rx + xx, ry + yy] = base_fn(xx, yy, rw, rh, fname)
                if glow_fn is not None:
                    gpx[rx + xx, ry + yy] = glow_fn(xx, yy, rw, rh, fname)


# ---- High-Detail Surface Painters ----
def p_ivory_armor(x, y, rw, rh, fn):
    u = x / max(1, rw - 1)
    v = y / max(1, rh - 1)
    edge = min(x, y, rw - 1 - x, rh - 1 - y)
    # Keep gold trim strictly on large armor panels so small plates stay luminous alabaster-white!
    if edge == 0 and min(rw, rh) >= 5 and fn in ("front", "back"):
        return lrgb(GOLD_SH, GOLD_HI, 0.55 if (x == 0 or y == 0) else 0.15) + (255,)
    grad = 0.22 * u + 0.52 * v
    c = lrgb(IVORY_HI, IVORY_SH, grad * 0.65)
    if fn == "front" and abs(u - 0.5) < 0.12 and rw >= 7 and 0.14 < v < 0.86:
        c = lrgb(GOLD_HI, GOLD, v * 0.45)
    return c + (255,)


def p_ivory_chest_glow(x, y, rw, rh, fn):
    if fn == "front" and rw >= 5 and rh >= 5:
        u = x / max(1, rw - 1)
        v = y / max(1, rh - 1)
        d = abs(u - 0.5) * 2.1 + abs(v - 0.42) * 1.6
        if d < 0.48:
            return RADIANT + (clamp((1.0 - d / 0.48) * 245),)
    return (0, 0, 0, 0)


def p_cobalt_silk(x, y, rw, rh, fn):
    u = x / max(1, rw - 1)
    v = y / max(1, rh - 1)
    pleat = 0.5 + 0.5 * math.sin(x * 1.35 + (0.6 if fn == "back" else 0.0))
    c = lrgb(COBALT_DK, COBALT_HI, 0.25 + pleat * 0.45 - v * 0.15)
    if y == rh - 1:
        return BRONZE_DK + (255,)
    if y == rh - 2 and rh >= 4:
        return GOLD_HI + (255,)
    if y == 0 and rh >= 5:
        return GOLD + (255,)
    if fn == "front" and abs(u - 0.5) < 0.10 and rw >= 5:
        return lrgb(GOLD_BRIGHT, GOLD, v * 0.4) + (255,)
    return c + (255,)


def p_gold(x, y, rw, rh, fn):
    u = x / max(1, rw - 1)
    v = y / max(1, rh - 1)
    edge = min(x, y, rw - 1 - x, rh - 1 - y)
    if edge == 0 and min(rw, rh) >= 3:
        return lrgb(BRONZE_DK, GOLD_SH, 0.45 if (x == 0 or y == 0) else 0.0) + (255,)
    t = 0.45 * u + 0.55 * v
    return lrgb(GOLD_BRIGHT, GOLD_SH, t * 0.78) + (255,)


def p_halo_gold(x, y, rw, rh, fn):
    u = x / max(1, rw - 1)
    v = y / max(1, rh - 1)
    d = abs(v - 0.5) * 2.0
    if d > 0.78 and min(rw, rh) >= 2:
        return BRONZE_DK + (255,)
    return lrgb(RADIANT_WH, GOLD, d * 0.72 + abs(u - 0.5) * 0.18) + (255,)


def p_halo_glow(x, y, rw, rh, fn):
    v = y / max(1, rh - 1)
    core = max(0.0, 1.0 - abs(v - 0.5) * 1.4)
    return lrgb(GOLD_HI, RADIANT, core) + (clamp(195 + 60 * core),)


def p_hand_skin(x, y, rw, rh, fn):
    u = x / max(1, rw - 1)
    v = y / max(1, rh - 1)
    c = lrgb(SKIN_HI, SKIN_SH, v * 0.48 + abs(u - 0.5) * 0.25)
    # Crisp knuckle / finger separation lines
    if fn in ("front", "back") and rw >= 3 and (x == rw - 1 or y == 0):
        c = lrgb(c, SKIN_SH, 0.45)
    return c + (255,)


def p_head_face(x, y, rw, rh, fn):
    if fn == "front" and rw == 8 and rh == 8:
        # Serene angelic Archangel visage with layered golden bangs, crisp brows & radiant eyes
        if y == 0 or (y == 1 and x in (0, 1, 2, 5, 6, 7)):
            return lrgb(HAIR_HI, HAIR_SH, (x in (0, 7)) * 0.55 + y * 0.12) + (255,)
        if y == 2 and x in (0, 7):
            return HAIR + (255,)
        if y == 2 and x in (1, 2, 5, 6):
            return lrgb(BRONZE_DK, GOLD_SH, 0.35) + (255,)  # serene arched brows
        if y == 3 and x in (1, 6):
            return BRONZE_DK + (255,)  # upper lashes
        if y == 3 and x in (2, 5):
            return RADIANT_WH + (255,)
        if y == 4 and x in (1, 6):
            return IVORY_HI + (255,)  # sclera
        if y == 4 and x in (2, 5):
            return GOLD_BRIGHT + (255,)  # glowing golden iris
        if y == 5 and x in (1, 6):
            return SKIN_BLUSH + (255,)  # soft cheek warmth
        if y == 6 and x in (3, 4):
            return lrgb(SKIN, (218, 152, 146), 0.55) + (255,)  # composed delicate lips
        edge = x in (0, 7)
        return (SKIN_SH if edge else lrgb(SKIN_HI, SKIN, y / 7.0 * 0.5)) + (255,)
    if fn == "top":
        return lrgb(HAIR_HI, HAIR, ((x + y) % 3) * 0.18 + abs(x - rw * 0.5) / max(1, rw) * 0.45) + (255,)
    strand = 0.5 + 0.5 * math.sin(x * 1.4)
    return lrgb(HAIR_HI, HAIR_DK, y / max(1, rh - 1) * 0.55 + (1.0 - strand) * 0.25) + (255,)


def p_head_glow(x, y, rw, rh, fn):
    if fn == "front" and rw == 8 and rh == 8 and y in (3, 4) and x in (2, 5):
        return (RADIANT_WH if y == 3 else GOLD_BRIGHT) + (255,)
    return (0, 0, 0, 0)


def p_hair(x, y, rw, rh, fn):
    v = y / max(1, rh - 1)
    strand = 0.5 + 0.5 * math.sin(x * 1.65)
    c = lrgb(HAIR_HI, HAIR_DK, v * 0.62 + (1.0 - strand) * 0.24)
    if y == rh - 1:
        c = lrgb(c, IVORY_HI, 0.25)
    return c + (255,)


def make_feather_painter(is_primary: bool, side: int):
    """Authentic flight-feather painter: central quill shaft (rachis), soft herringbone
    barb shading, warm pearlescent inner edge, dove-silver underside, delicate gold tip glint.
    """
    def base_fn(x, y, rw, rh, fn):
        u = x / max(1, rw - 1)
        v = y / max(1, rh - 1)
        tip_t = u if side > 0 else (1.0 - u)
        # Central quill running cleanly along length
        quill_dist = abs(v - 0.36)
        if quill_dist < 0.12 and fn in ("front", "back"):
            return lrgb(QUILL, IVORY_HI, tip_t * 0.45) + (255,)
        # Diagonal herringbone feather barbs angling away from quill
        barb_phase = math.sin((tip_t * rw - abs(v - 0.36) * rh * 1.35) * 1.45) * 0.5 + 0.5
        if fn in ("bot", "right", "left"):
            c = lrgb(FEATHER, FEATHER_DK, 0.35 + tip_t * 0.45)
        else:
            c = lrgb(FEATHER_HI, FEATHER_SH, tip_t * 0.48 + (1.0 - barb_phase) * 0.24)
            # Soft feather edge darkening so layered plumes read sharply apart!
            if v > 0.82 or v < 0.10:
                c = lrgb(c, FEATHER_DK, 0.38 if is_primary else 0.26)
            # Delicate celestial gold shimmer strictly on very outer tips
            if is_primary and tip_t > 0.78:
                c = lrgb(c, GOLD_HI, (tip_t - 0.78) / 0.22 * 0.52)
            elif not is_primary and tip_t < 0.22:
                c = lrgb(c, GOLD, (0.22 - tip_t) / 0.22 * 0.25)
        return c + (255,)

    def glow_fn(x, y, rw, rh, fn):
        if not is_primary:
            return (0, 0, 0, 0)
        u = x / max(1, rw - 1)
        tip_t = u if side > 0 else (1.0 - u)
        # Restrained shimmer ONLY on extreme feather tips so wings never blow out!
        if tip_t > 0.82:
            a = clamp((tip_t - 0.82) / 0.18 * 105)
            return RADIANT + (a,)
        return (0, 0, 0, 0)

    return base_fn, glow_fn


def p_sword_blade(x, y, rw, rh, fn):
    u = x / max(1, rw - 1)
    v = y / max(1, rh - 1)
    edge = abs(u - 0.5) * 2.0
    c = lrgb(SWORD_CORE, SWORD_EDGE, edge * 0.85)
    if edge < 0.22:
        c = lrgb(c, GOLD_BRIGHT, 0.45 * (1.0 - v * 0.5))
    elif edge > 0.85:
        c = lrgb(AZURE_GLOW, (255, 255, 255), 0.5)
    return c + (255,)


def p_sword_glow(x, y, rw, rh, fn):
    u = x / max(1, rw - 1)
    edge = abs(u - 0.5) * 2.0
    if edge < 0.30:
        return RADIANT_WH + (245,)
    return AZURE_GLOW + (185,)


def p_tablet(x, y, rw, rh, fn):
    edge = min(x, y, rw - 1 - x, rh - 1 - y)
    if edge == 0:
        return GOLD_HI + (255,)
    c = lrgb(IVORY_HI, IVORY_SH, (x + y) / max(1, rw + rh - 2) * 0.55)
    if fn in ("front", "back") and 1 <= x <= rw - 2 and y in (2, 4, 6, 8):
        return (COBALT_HI if y == 2 else GOLD_BRIGHT) + (255,)
    return c + (255,)


def p_tablet_glow(x, y, rw, rh, fn):
    if fn in ("front", "back") and 1 <= x <= rw - 2 and y in (2, 4, 6, 8):
        return (AZURE_GLOW if y == 2 else GOLD_HI) + (225,)
    return (0, 0, 0, 0)


def p_orb(x, y, rw, rh, fn):
    u = x / max(1, rw - 1)
    v = y / max(1, rh - 1)
    d = math.hypot((u - 0.5) * 2.0, (v - 0.5) * 2.0)
    return lrgb(RADIANT_WH, GOLD_HI, min(1.0, d * 0.85)) + (255,)


def p_orb_glow(x, y, rw, rh, fn):
    return RADIANT + (250,)


class ModelBuilder:
    def __init__(self) -> None:
        self.packer = ShelfPacker(ATLAS_W, ATLAS_H)
        self.base = Image.new("RGBA", (ATLAS_W, ATLAS_H), (0, 0, 0, 0))
        self.glow = Image.new("RGBA", (ATLAS_W, ATLAS_H), (0, 0, 0, 0))
        self.parts: list[dict[str, Any]] = []
        self.part_map: dict[str, dict[str, Any]] = {}

    def part(
        self,
        name: str,
        parent: str | None,
        pivot: list[float],
        rotation: list[float] | None = None,
    ) -> dict[str, Any]:
        p: dict[str, Any] = {"name": name, "parent": parent, "pivot": [round(v, 3) for v in pivot], "boxes": []}
        if rotation is not None:
            p["rotation"] = [round(v, 3) for v in rotation]
        self.parts.append(p)
        self.part_map[name] = p
        return p

    def box(
        self,
        part_name: str,
        origin: list[float],
        size: list[float],
        base_fn,
        glow_fn=None,
        rot: list[float] | None = None,
        rot_pivot: list[float] | None = None,
        tag: str = "armor",
    ) -> None:
        u, v, iw, ih, id_ = self.packer.alloc(size[0], size[1], size[2])
        paint_box(self.base, self.glow, u, v, iw, ih, id_, base_fn, glow_fn)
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
        self.part_map[part_name]["boxes"].append(bx)


def add_sculpted_wing(
    mb: ModelBuilder,
    part_name: str,
    side: int,
    arch_scale: float,
    num_primaries: int,
    num_secondaries: int,
    arch_lift: float,
    sweep_back: float,
    fan_spread: float,
    primary_len: float,
    is_lower: bool = False,
) -> None:
    """Sculpts an anatomically arched angelic wing with shoulder mount, humeral arm,
    carpal wrist crest, golden alula clasp, covert plumes & curved cascading flight feathers!
    Local origin (0,0,0) of each wing bone sits right at the shoulder-blade hinge.
    """
    s = float(side)
    f_prim_b, f_prim_g = make_feather_painter(True, side)
    f_sec_b, f_sec_g = make_feather_painter(False, side)

    def place_seg(x0, y0, z0, length, thick, depth, z_deg, y_deg, bfn, gfn, tag="wing"):
        ox = x0 if side > 0 else (x0 - length)
        mb.box(part_name, [ox, y0 - thick * 0.5, z0 - depth * 0.5], [length, thick, depth],
               bfn, gfn, rot=[0.0, y_deg, z_deg], rot_pivot=[x0, y0, z0], tag=tag)

    # 1) Gilded ivory shoulder hinge clasp
    hx = 0.0 if side > 0 else -2.8
    mb.box(part_name, [hx, -1.6, -1.1], [2.8, 3.2, 2.2], p_gold, p_halo_glow, tag="gold")

    # 2) Anatomical arched leading wing-arm (humeral -> carpal wrist -> outer pinion)
    # Rising sharply UP and OUT to create the unmistakable soaring angelic wing curve!
    p1x, p1y, p1z = s * 1.4, -0.6, 0.2
    ang1 = s * (-arch_lift)  # negative Z-rot lifts +X side UPWARD (Y-down!)
    len1 = 7.4 * arch_scale
    rad1 = math.radians(ang1)
    p2x = p1x + s * len1 * math.cos(rad1)
    p2y = p1y + s * len1 * math.sin(rad1)
    p2z = p1z + sweep_back * 0.45
    place_seg(p1x, p1y, p1z, len1, 2.5 * arch_scale, 1.8, ang1, s * -10.0, p_ivory_armor, None, "wing_arm")
    # Golden filigree ridge along top leading edge of humerus
    place_seg(p1x, p1y - 1.15 * arch_scale, p1z - 0.1, len1 * 0.94, 0.95, 1.1, ang1, s * -10.0, p_gold, p_halo_glow, "gold")

    # Carpal wrist joint & sculpted alula crest
    wx = p2x - 1.3 if side > 0 else p2x - 1.3
    mb.box(part_name, [wx, p2y - 1.5, p2z - 1.0], [2.6, 3.0, 2.0], p_gold, p_halo_glow, tag="gold")
    # Outer pinion arm curving gracefully downward-outward from the high wrist peak!
    ang2 = s * (16.0 - arch_lift * 0.15)
    len2 = 7.8 * arch_scale
    place_seg(p2x, p2y, p2z, len2, 2.0 * arch_scale, 1.45, ang2, s * -14.0, p_ivory_armor, None, "wing_arm")
    place_seg(p2x, p2y - 0.9 * arch_scale, p2z - 0.1, len2 * 0.92, 0.85, 0.95, ang2, s * -14.0, p_gold, None, "gold")

    # 3) Inner overlapping covert plumes (soft dense layered feathers beneath wing-arm)
    for i in range(5):
        t = i / 4.0
        bx = p1x + (p2x - p1x) * (0.12 + 0.86 * t)
        by = p1y + (p2y - p1y) * (0.12 + 0.86 * t) + 1.1
        bz = p1z + (p2z - p1z) * t + 0.35 + (i % 2) * 0.25
        flen = (5.2 + 2.8 * t) * arch_scale
        fdeg = s * (38.0 + t * 20.0 if not is_lower else 58.0 + t * 14.0)
        place_seg(bx, by, bz, flen, 2.2 * arch_scale, 0.85, fdeg, s * (-6.0 - t * 6.0), f_sec_b, f_sec_g, "wing")

    # 4) Long cascading Primary flight feathers (sweeping wide & curving downward like a seraph!)
    rad2 = math.radians(ang2)
    for i in range(num_primaries):
        t = i / max(1, num_primaries - 1)
        # Anchor along outer pinion arm from wrist peak out to tip
        bx = p2x + s * (len2 * (0.06 + 0.90 * t)) * math.cos(rad2)
        by = p2y + s * (len2 * (0.06 + 0.90 * t)) * math.sin(rad2) + 0.55
        bz = p2z + 0.25 + (i % 2) * 0.28 + t * 0.55
        # Curved arch length: longest near the upper-mid pinion, tapering dramatically outward into a soaring tip!
        arch_curve = math.sin(math.pi * (0.14 + 0.72 * (1.0 - t * 0.45)))
        flen = primary_len * (0.58 + 0.48 * arch_curve) * (1.0 - 0.10 * t)
        # Angle fans smoothly from soaring upward-outward sweeping cleanly into an iconic angelic wing!
        if is_lower:
            fdeg = s * (36.0 + t * 32.0)
        else:
            fdeg = s * (-22.0 + t * fan_spread)
        fth = (2.25 - t * 0.50) * arch_scale
        place_seg(bx, by, bz, flen, max(1.25, fth), 0.78, fdeg, s * (-10.0 - t * 7.0), f_prim_b, f_prim_g, "wing")

    # 5) Secondary trailing inner flight feathers filling the graceful concave arc below the arch
    for i in range(num_secondaries):
        t = i / max(1, num_secondaries - 1)
        bx = p1x + (p2x - p1x) * (0.18 + 0.78 * t)
        by = p1y + (p2y - p1y) * (0.18 + 0.78 * t) + 1.85
        bz = p1z + (p2z - p1z) * t + 0.65 + (i % 2) * 0.22
        flen = (6.8 + 4.8 * t) * arch_scale * (0.85 if is_lower else 1.0)
        fdeg = s * (64.0 - t * 24.0 if not is_lower else 76.0 - t * 18.0)
        place_seg(bx, by, bz, flen, 2.05 * arch_scale, 0.75, fdeg, s * (-4.0 - t * 6.0), f_sec_b, f_sec_g, "wing")


def build_archangel() -> ModelBuilder:
    mb = ModelBuilder()

    # Hierarchical root (y=10.2 so feet hover ~2px above Minecraft ground y=24)
    mb.part("rig", None, [0.0, 10.2, 0.0])
    mb.part("torso", "rig", [0.0, 0.0, 0.0])

    # ===== TORSO: Sculpted ivory breastplate, cobalt royal vestments, gilded waist =====
    mb.box("torso", [-4.6, -12.6, -2.6], [9.2, 9.2, 5.2], p_ivory_armor, p_ivory_chest_glow, tag="armor")
    mb.box("torso", [-5.1, -12.2, -3.0], [10.2, 5.6, 6.0], p_ivory_armor, p_ivory_chest_glow, tag="armor")
    # High gilded collar framing the neck cleanly
    mb.box("torso", [-3.8, -13.8, -2.7], [7.6, 1.8, 5.4], p_gold, None, tag="gold")
    mb.box("torso", [-1.9, -13.2, -2.9], [3.8, 2.2, 1.2], p_ivory_armor, p_ivory_chest_glow, tag="gold")
    # Layered gilded waist cuirass & flared hip tassets
    mb.box("torso", [-4.9, -4.0, -2.9], [9.8, 3.0, 5.8], p_gold, None, tag="gold")
    mb.box("torso", [-5.8, -1.6, -3.2], [11.6, 2.4, 6.4], p_ivory_armor, None, tag="armor")
    # Rich deep-cobalt royal stole & split robes flowing downward
    mb.box("torso", [-2.2, -11.4, -3.35], [4.4, 10.8, 0.85], p_cobalt_silk, None, tag="robe")
    mb.box("torso", [-2.3, -1.0, -3.45], [4.6, 12.2, 0.9], p_cobalt_silk, None, tag="robe")
    mb.box("torso", [-5.3, -0.6, -2.2], [3.4, 11.4, 4.6], p_cobalt_silk, None,
           rot=[0.0, 0.0, 6.0], rot_pivot=[-3.6, -0.6, 0.0], tag="robe")
    mb.box("torso", [1.9, -0.6, -2.2], [3.4, 11.4, 4.6], p_cobalt_silk, None,
           rot=[0.0, 0.0, -6.0], rot_pivot=[3.6, -0.6, 0.0], tag="robe")
    mb.box("torso", [-5.0, -0.4, 1.8], [10.0, 12.6, 1.8], p_cobalt_silk, None,
           rot=[7.0, 0.0, 0.0], rot_pivot=[0.0, -0.4, 2.4], tag="robe")
    # Sculpted gilded backplate harness where the 6 wing roots lock cleanly
    mb.box("torso", [-4.2, -12.0, 2.1], [8.4, 9.8, 1.8], p_ivory_armor, None, tag="armor")
    mb.box("torso", [-2.2, -11.2, 2.6], [4.4, 7.6, 1.6], p_gold, p_halo_glow, tag="gold")

    # ===== HEAD, HAIR & IMPERIAL DIADEM =====
    mb.part("head", "torso", [0.0, -13.2, 0.0])
    mb.box("head", [-4.0, -8.0, -4.0], [8.0, 8.0, 8.0], p_head_face, p_head_glow, tag="head")
    # Soft side framing golden locks
    mb.box("head", [-4.45, -7.2, -3.6], [1.1, 8.8, 2.4], p_hair, None,
           rot=[0.0, 0.0, 4.0], rot_pivot=[-4.0, -7.0, -2.5], tag="hair")
    mb.box("head", [3.35, -7.2, -3.6], [1.1, 8.8, 2.4], p_hair, None,
           rot=[0.0, 0.0, -4.0], rot_pivot=[4.0, -7.0, -2.5], tag="hair")
    # Flowing multi-tier golden back hair bone
    mb.part("hair_back", "head", [0.0, -6.2, 3.6])
    mb.box("hair_back", [-4.3, -1.0, -0.9], [8.6, 10.6, 2.1], p_hair, None,
           rot=[8.0, 0.0, 0.0], rot_pivot=[0.0, -1.0, 0.0], tag="hair")
    mb.box("hair_back", [-3.6, 8.4, 0.4], [7.2, 6.2, 1.6], p_hair, None,
           rot=[11.0, 0.0, 0.0], rot_pivot=[0.0, 8.4, 1.0], tag="hair")

    # Imperial gilded diadem / crown
    mb.part("crown", "head", [0.0, -8.0, 0.0])
    mb.box("crown", [-4.5, -1.0, -4.5], [9.0, 1.9, 9.0], p_gold, p_halo_glow, tag="gold")
    mb.box("crown", [-1.2, -4.4, -4.65], [2.4, 4.2, 1.1], p_gold, p_halo_glow, tag="gold")
    mb.box("crown", [-3.6, -2.9, -4.5], [1.4, 2.6, 1.0], p_gold, p_halo_glow,
           rot=[0.0, 0.0, -16.0], rot_pivot=[-2.9, -0.4, -4.0], tag="gold")
    mb.box("crown", [2.2, -2.9, -4.5], [1.4, 2.6, 1.0], p_gold, p_halo_glow,
           rot=[0.0, 0.0, 16.0], rot_pivot=[2.9, -0.4, -4.0], tag="gold")
    mb.box("crown", [-0.9, -3.2, -4.95], [1.8, 1.8, 0.8], p_orb, p_orb_glow,
           rot=[0.0, 0.0, 45.0], rot_pivot=[0.0, -2.3, -4.55], tag="glow")

    # ===== DUAL RADIANT HALOS (unobstructed from front, side, 3/4, back!) =====
    # 1) Vertical 16-segment Cathedral Sun-Wheel behind head (rotates around Z so it stays flat & bright!)
    mb.part("halo_vertical", "torso", [0.0, -18.2, 3.6])
    r_outer = 10.6
    for i in range(16):
        a = (i / 16.0) * math.tau
        seg_len = 2.0 * r_outer * math.sin(math.pi / 16.0) + 0.55
        mx = math.cos(a) * r_outer
        my = math.sin(a) * r_outer
        mb.box("halo_vertical", [mx - seg_len * 0.5, my - 0.72, -0.58], [seg_len, 1.44, 1.16],
               p_halo_gold, p_halo_glow, rot=[0.0, 0.0, math.degrees(a) + 90.0],
               rot_pivot=[mx, my, 0.0], tag="halo")
    # Inner filigree ring (r = 6.9)
    r_inner = 6.9
    for i in range(8):
        a = (i / 8.0) * math.tau + math.pi / 8.0
        seg_len = 2.0 * r_inner * math.sin(math.pi / 8.0) + 0.45
        mx = math.cos(a) * r_inner
        my = math.sin(a) * r_inner
        mb.box("halo_vertical", [mx - seg_len * 0.5, my - 0.48, 0.25], [seg_len, 0.96, 0.85],
               p_halo_gold, p_halo_glow, rot=[0.0, 0.0, math.degrees(a) + 90.0],
               rot_pivot=[mx, my, 0.65], tag="halo")
    # 12 alternating long/short tapered radiant sun rays + 4 cardinal inner spokes
    for i in range(12):
        a = math.radians(i * 30.0)
        is_long = (i % 2 == 0)
        rlen = 4.6 if is_long else 2.8
        dist = r_outer + rlen * 0.5 - 0.15
        mx = math.cos(a) * dist
        my = math.sin(a) * dist
        mb.box("halo_vertical", [mx - (0.72 if is_long else 0.54), my - rlen * 0.5, -0.45],
               [1.44 if is_long else 1.08, rlen, 0.90],
               p_halo_gold, p_halo_glow, rot=[0.0, 0.0, math.degrees(a) - 90.0],
               rot_pivot=[mx, my, 0.0], tag="halo")
    for i in range(4):
        a = math.radians(i * 90.0 + 45.0)
        mx = math.cos(a) * 8.75
        my = math.sin(a) * 8.75
        mb.box("halo_vertical", [mx - 0.42, my - 1.9, 0.2], [0.84, 3.8, 0.72],
               p_halo_gold, p_halo_glow, rot=[0.0, 0.0, math.degrees(a) - 90.0],
               rot_pivot=[mx, my, 0.55], tag="halo")

    # 2) Slender horizontal floating crown halo above the diadem (unmistakable in side & 3/4 views!)
    mb.part("halo_crown", "torso", [0.0, -24.8, -0.4], rotation=[8.0, 0.0, 0.0])
    r_crown = 5.4
    for i in range(12):
        a = (i / 12.0) * math.tau
        seg_len = 2.0 * r_crown * math.sin(math.pi / 12.0) + 0.35
        mx = math.cos(a) * r_crown
        mz = math.sin(a) * r_crown
        mb.box("halo_crown", [mx - seg_len * 0.5, -0.45, mz - 0.45], [seg_len, 0.90, 0.90],
               p_halo_gold, p_halo_glow, rot=[0.0, -math.degrees(a) + 90.0, 0.0],
               rot_pivot=[mx, 0.0, mz], tag="halo")

    # ===== RIGHT ARM (-X): Clear silhouette + Sculpted Hand + Outward Radiant Greatsword =====
    mb.part("right_arm", "torso", [-6.6, -11.4, -0.2], rotation=[-6.0, 6.0, 14.0])
    # Layered winged gilded-ivory pauldron sitting cleanly outside chest
    mb.box("right_arm", [-3.0, -2.6, -2.8], [5.4, 4.2, 5.6], p_ivory_armor, None,
           rot=[0.0, 0.0, 12.0], rot_pivot=[-0.2, -1.0, 0.0], tag="armor")
    mb.box("right_arm", [-3.8, -1.2, -2.4], [2.4, 3.0, 4.8], p_gold, None,
           rot=[0.0, 0.0, 26.0], rot_pivot=[-2.4, -0.4, 0.0], tag="gold")
    # Deep cobalt silk upper sleeve (high contrast against ivory & porcelain skin!)
    mb.box("right_arm", [-2.2, 0.8, -1.85], [3.7, 5.8, 3.7], p_cobalt_silk, None, tag="robe")

    mb.part("right_forearm", "right_arm", [-0.35, 6.4, 0.0], rotation=[-18.0, 0.0, 4.0])
    # Sculpted ivory vambrace + burnished gold cuff
    mb.box("right_forearm", [-1.95, 0.0, -1.95], [3.9, 5.0, 3.9], p_ivory_armor, None, tag="armor")
    mb.box("right_forearm", [-2.2, 4.4, -2.2], [4.4, 1.35, 4.4], p_gold, p_halo_glow, tag="gold")

    mb.part("right_hand", "right_forearm", [0.0, 5.75, 0.0], rotation=[-4.0, 0.0, 0.0])
    # Clearly sculpted porcelain right hand + thumb + wrapped fingers gripping sword hilt
    mb.box("right_hand", [-1.55, 0.0, -1.25], [3.1, 2.7, 2.5], p_hand_skin, None, tag="hand")
    mb.box("right_hand", [1.25, 0.4, -1.45], [1.05, 1.85, 1.15], p_hand_skin, None,
           rot=[-22.0, 0.0, -14.0], rot_pivot=[1.4, 0.6, -0.9], tag="hand")
    for fi in range(4):
        fx = -1.35 + fi * 0.78
        mb.box("right_hand", [fx, 2.45, -1.2], [0.64, 1.45, 0.95], p_hand_skin, None,
               rot=[42.0, 0.0, 0.0], rot_pivot=[fx + 0.32, 2.5, -0.75], tag="hand")

    # Ornate Radiant Law Greatsword angled cleanly OUTWARD-DOWNWARD so face & halo stay 100% clear!
    mb.part("greatsword", "right_hand", [-0.1, 1.8, -1.4], rotation=[18.0, -12.0, 18.0])
    mb.box("greatsword", [-0.85, -3.6, -0.85], [1.7, 7.6, 1.7], p_gold, None, tag="gold")  # grip
    mb.box("greatsword", [-1.45, -5.2, -1.35], [2.9, 1.9, 2.7], p_gold, p_halo_glow, tag="gold")  # pommel
    mb.box("greatsword", [-5.4, 3.6, -1.25], [10.8, 2.0, 2.5], p_gold, p_halo_glow, tag="gold")  # winged crossguard
    mb.box("greatsword", [-1.6, 2.8, -1.45], [3.2, 3.6, 2.9], p_orb, p_orb_glow,
           rot=[0.0, 0.0, 45.0], rot_pivot=[0.0, 4.6, 0.0], tag="glow")  # glowing gem heart
    # Long gleaming tapered blade pointing downward-outward in front of viewer
    mb.box("greatsword", [-2.2, 5.4, -0.68], [4.4, 18.0, 1.36], p_sword_blade, p_sword_glow, tag="sword")
    mb.box("greatsword", [-1.65, 23.0, -0.58], [3.3, 6.2, 1.16], p_sword_blade, p_sword_glow, tag="sword")
    mb.box("greatsword", [-0.95, 28.8, -0.46], [1.9, 4.2, 0.92], p_sword_blade, p_sword_glow, tag="sword")

    # ===== LEFT ARM (+X): Regal Raised Open Porcelain Hand Cradling Glowing Law Orb =====
    mb.part("left_arm", "torso", [6.6, -11.4, -0.2], rotation=[-16.0, -8.0, -18.0])
    mb.box("left_arm", [-2.4, -2.6, -2.8], [5.4, 4.2, 5.6], p_ivory_armor, None,
           rot=[0.0, 0.0, -12.0], rot_pivot=[0.2, -1.0, 0.0], tag="armor")
    mb.box("left_arm", [1.4, -1.2, -2.4], [2.4, 3.0, 4.8], p_gold, None,
           rot=[0.0, 0.0, -26.0], rot_pivot=[2.4, -0.4, 0.0], tag="gold")
    mb.box("left_arm", [-1.5, 0.8, -1.85], [3.7, 5.8, 3.7], p_cobalt_silk, None, tag="robe")

    mb.part("left_forearm", "left_arm", [0.35, 6.4, 0.0], rotation=[-58.0, 14.0, -8.0])
    mb.box("left_forearm", [-1.95, 0.0, -1.95], [3.9, 5.0, 3.9], p_ivory_armor, None, tag="armor")
    mb.box("left_forearm", [-2.2, 4.4, -2.2], [4.4, 1.35, 4.4], p_gold, p_halo_glow, tag="gold")

    # Expressive open left palm with clearly separated sculpted thumb & 4 fingers!
    mb.part("left_hand", "left_forearm", [0.0, 5.75, 0.0], rotation=[20.0, -6.0, 0.0])
    mb.box("left_hand", [-1.55, 0.0, -1.2], [3.1, 2.7, 2.3], p_hand_skin, None, tag="hand")
    mb.box("left_hand", [-2.35, 0.35, -1.15], [1.05, 1.95, 1.05], p_hand_skin, None,
           rot=[-12.0, 0.0, 32.0], rot_pivot=[-1.5, 0.6, -0.6], tag="hand")  # thumb
    for fi, (flen, spread) in enumerate([(1.75, 12.0), (2.15, 4.0), (2.05, -4.0), (1.60, -12.0)]):
        fx = -1.38 + fi * 0.78
        mb.box("left_hand", [fx, 2.55, -1.0], [0.60, flen, 0.85], p_hand_skin, None,
               rot=[-14.0, 0.0, spread], rot_pivot=[fx + 0.3, 2.55, -0.58], tag="hand")

    # Luminous Law Orb floating cleanly above the open palm (keeps fingers 100% visible!)
    mb.part("hand_orb", "left_hand", [0.0, 0.2, -5.2])
    mb.box("hand_orb", [-1.35, -1.35, -1.35], [2.7, 2.7, 2.7], p_orb, p_orb_glow,
           rot=[25.0, 45.0, 0.0], tag="glow")
    for i in range(8):
        a = (i / 8.0) * math.tau
        mx, mz = math.cos(a) * 2.35, math.sin(a) * 2.35
        mb.box("hand_orb", [mx - 0.90, -0.30, mz - 0.30], [1.8, 0.6, 0.6],
               p_halo_gold, p_halo_glow, rot=[0.0, -math.degrees(a) + 90.0, 0.0],
               rot_pivot=[mx, 0.0, mz], tag="halo")

    # ===== HOVERING GREAVED LEGS =====
    mb.part("right_leg", "torso", [-2.4, 0.0, 0.0], rotation=[6.0, 0.0, 2.0])
    mb.box("right_leg", [-1.85, 0.0, -1.85], [3.7, 6.2, 3.7], p_cobalt_silk, None, tag="robe")
    mb.box("right_leg", [-2.05, 5.6, -2.05], [4.1, 5.8, 4.1], p_ivory_armor, None, tag="armor")
    mb.box("right_leg", [-2.2, 5.2, -2.2], [4.4, 1.3, 4.4], p_gold, None, tag="gold")
    mb.box("right_leg", [-2.1, 10.6, -2.75], [4.2, 1.8, 5.0], p_gold, None, tag="gold")

    mb.part("left_leg", "torso", [2.4, 0.0, 0.0], rotation=[10.0, 0.0, -2.0])
    mb.box("left_leg", [-1.85, 0.0, -1.85], [3.7, 6.2, 3.7], p_cobalt_silk, None, tag="robe")
    mb.box("left_leg", [-2.05, 5.6, -2.05], [4.1, 5.8, 4.1], p_ivory_armor, None, tag="armor")
    mb.box("left_leg", [-2.2, 5.2, -2.2], [4.4, 1.3, 4.4], p_gold, None, tag="gold")
    mb.box("left_leg", [-2.1, 10.6, -2.75], [4.2, 1.8, 5.0], p_gold, None, tag="gold")

    # ===== 6 MAJESTIC SCULPTED ANGELIC WINGS (sweeping wide & soaring OUTSIDE halo!) =====
    # Upper grand soaring pair — anchored high on shoulder blades, soaring high & wide past halo
    mb.part("wing_upper_r", "torso", [-4.0, -12.6, 3.4], rotation=[0.0, 12.0, 0.0])
    mb.part("wing_upper_l", "torso", [4.0, -12.6, 3.4], rotation=[0.0, -12.0, 0.0])
    add_sculpted_wing(mb, "wing_upper_r", -1, arch_scale=1.10, num_primaries=8, num_secondaries=5,
                      arch_lift=52.0, sweep_back=3.0, fan_spread=48.0, primary_len=20.5)
    add_sculpted_wing(mb, "wing_upper_l", 1, arch_scale=1.10, num_primaries=8, num_secondaries=5,
                      arch_lift=52.0, sweep_back=3.0, fan_spread=48.0, primary_len=20.5)

    # Middle sweeping pair — majestic wide span beneath upper wings
    mb.part("wing_mid_r", "torso", [-4.2, -7.4, 4.0], rotation=[0.0, 20.0, 0.0])
    mb.part("wing_mid_l", "torso", [4.2, -7.4, 4.0], rotation=[0.0, -20.0, 0.0])
    add_sculpted_wing(mb, "wing_mid_r", -1, arch_scale=0.98, num_primaries=7, num_secondaries=4,
                      arch_lift=22.0, sweep_back=3.5, fan_spread=52.0, primary_len=17.4)
    add_sculpted_wing(mb, "wing_mid_l", 1, arch_scale=0.98, num_primaries=7, num_secondaries=4,
                      arch_lift=22.0, sweep_back=3.5, fan_spread=52.0, primary_len=17.4)

    # Lower graceful guarding pair — sweeping softly downward framing the robes
    mb.part("wing_lower_r", "torso", [-3.4, -2.4, 4.4], rotation=[0.0, 26.0, 0.0])
    mb.part("wing_lower_l", "torso", [3.4, -2.4, 4.4], rotation=[0.0, -26.0, 0.0])
    add_sculpted_wing(mb, "wing_lower_r", -1, arch_scale=0.78, num_primaries=6, num_secondaries=4,
                      arch_lift=-4.0, sweep_back=2.8, fan_spread=48.0, primary_len=12.4, is_lower=True)
    add_sculpted_wing(mb, "wing_lower_l", 1, arch_scale=0.78, num_primaries=6, num_secondaries=4,
                      arch_lift=-4.0, sweep_back=2.8, fan_spread=48.0, primary_len=12.4, is_lower=True)

    # ===== 2 FLOATING RUNE-CARVED LAW TABLETS (ivory stone slabs flanking clearly outside!) =====
    mb.part("tablets", "torso", [0.0, -11.5, 2.0])
    mb.box("tablets", [-25.0, -5.0, -0.7], [5.2, 9.6, 1.3], p_tablet, p_tablet_glow,
           rot=[0.0, 24.0, -8.0], rot_pivot=[-22.4, -0.2, 0.0], tag="tablet")
    mb.box("tablets", [19.8, -5.0, -0.7], [5.2, 9.6, 1.3], p_tablet, p_tablet_glow,
           rot=[0.0, -24.0, 8.0], rot_pivot=[22.4, -0.2, 0.0], tag="tablet")

    # Save assets
    mb.base.save(T_ENT / "archangel.png")
    mb.glow.save(T_ENT / "archangel_glow.png")
    geo = {
        "texture_size": [ATLAS_W, ATLAS_H],
        "scale": 1.45,
        "role": "archangel",
        "parts": mb.parts,
    }
    (M_ENT / "archangel.geo.json").write_text(json.dumps(geo, indent=2) + "\n", encoding="utf-8")
    total_boxes = sum(len(p["boxes"]) for p in mb.parts)
    print(f"Archangel built: {len(mb.parts)} bones, {total_boxes} sculpted boxes, atlas 512x512 (packed {len(mb.packer.used)} UVs, max y={mb.packer.y + mb.packer.shelf_h})")
    return mb


# ---- Faithful Hierarchical Preview Renderer (exact MC PartPose Z -> Y -> X!) ----
def rot_euler_zyx(p: tuple[float, float, float], rot_deg: list[float]) -> tuple[float, float, float]:
    rx, ry, rz = (math.radians(a) for a in rot_deg)
    x, y, z = p
    # MC ModelPart applies Z -> Y -> X (same as Matrix4f.rotateZ * rotateY * rotateX)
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


def apply_bone_chain(p: tuple[float, float, float], bone_name: str, pmap: dict[str, dict[str, Any]]) -> tuple[float, float, float]:
    cur = bone_name
    while cur is not None:
        b = pmap[cur]
        if "rotation" in b:
            p = rot_euler_zyx(p, b["rotation"])
        px, py, pz = b["pivot"]
        p = (p[0] + px, p[1] + py, p[2] + pz)
        cur = b["parent"]
    return p


def sample_face(base: Image.Image, glow: Image.Image, uv: list[int], sx: float, sy: float, sz: float, fname: str):
    u, v = uv[0], uv[1]
    iw, ih, id_ = max(1, int(round(sx))), max(1, int(round(sy))), max(1, int(round(sz)))
    rx, ry, rw, rh = {
        "top": (u + id_, v, iw, id_),
        "bot": (u + id_ + iw, v, iw, id_),
        "right": (u, v + id_, id_, ih),
        "front": (u + id_, v + id_, iw, ih),
        "left": (u + id_ + iw, v + id_, id_, ih),
        "back": (u + 2 * id_ + iw, v + id_, iw, ih),
    }[fname]
    bpx, gpx = base.load(), glow.load()
    rs = gs = bs = gr = gg = gb = ga = n = 0
    step_y = max(1, rh // 4)
    step_x = max(1, rw // 4)
    for yy in range(ry, ry + rh, step_y):
        for xx in range(rx, rx + rw, step_x):
            c = bpx[xx, yy]
            g = gpx[xx, yy]
            rs += c[0]; gs += c[1]; bs += c[2]
            gr += g[0] * g[3]; gg += g[1] * g[3]; gb += g[2] * g[3]; ga += g[3]
            n += 1
    if n == 0:
        return (220, 220, 220), False
    col = (rs // n, gs // n, bs // n)
    if ga > 45 * n:
        mix = min(0.82, ga / (255.0 * n))
        col = lrgb(col, (gr // max(1, ga), gg // max(1, ga), gb // max(1, ga)), mix)
        return col, mix > 0.35
    return col, False


def render_view(
    mb: ModelBuilder,
    size: tuple[int, int],
    yaw_deg: float,
    pitch_deg: float = 4.0,
    scale_px: float = 3.2,
    target: tuple[float, float, float] = (0.0, 4.0, 0.0),
    bg: tuple[int, int, int] = (18, 22, 36),
) -> Image.Image:
    w, h = size
    im = Image.new("RGBA", (w, h), bg + (255,))
    d = ImageDraw.Draw(im)
    pmap = mb.part_map
    quads = []

    for part in mb.parts:
        bname = part["name"]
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
                wp = apply_bone_chain(pt, bname, pmap)
                rel = (wp[0] - target[0], wp[1] - target[1], wp[2] - target[2])
                vs[k] = rot_euler_zyx(rel, [pitch_deg, yaw_deg, 0.0])

            faces = [
                ("front", ("000", "010", "110", "100")),
                ("back",  ("101", "111", "011", "001")),
                ("right", ("001", "011", "010", "000")),
                ("left",  ("100", "110", "111", "101")),
                ("bot",   ("010", "011", "111", "110")),
                ("top",   ("001", "000", "100", "101")),
            ]
            for fname, ks in faces:
                ps = [vs[k] for k in ks]
                e1 = (ps[1][0] - ps[0][0], ps[1][1] - ps[0][1], ps[1][2] - ps[0][2])
                e2 = (ps[2][0] - ps[0][0], ps[2][1] - ps[0][1], ps[2][2] - ps[0][2])
                nx = e1[1] * e2[2] - e1[2] * e2[1]
                ny = e1[2] * e2[0] - e1[0] * e2[2]
                nz = e1[0] * e2[1] - e1[1] * e2[0]
                nl = math.sqrt(nx * nx + ny * ny + nz * nz) or 1.0
                nx, ny, nz = nx / nl, ny / nl, nz / nl
                # Backface cull facing away from viewer (-Z camera looks toward +Z)
                ld = max(0.0, nx * (-0.30) + ny * (-0.52) + nz * (-0.72))
                col, is_gl = sample_face(mb.base, mb.glow, bx["uv"], sx, sy, sz, fname)
                tag = bx.get("tag", "armor")
                shade = (0.98 + 0.06 * ld) if (is_gl or tag in ("halo", "glow", "sword")) else (0.76 + 0.28 * ld)
                fcol = (clamp(col[0] * shade), clamp(col[1] * shade), clamp(col[2] * shade), 255)
                z_avg = sum(p[2] for p in ps) * 0.25
                proj = [(w * 0.5 + p[0] * scale_px / (1.0 + p[2] * 0.005),
                         h * 0.5 + p[1] * scale_px / (1.0 + p[2] * 0.005)) for p in ps]
                edge = (255, 238, 174, 255) if (tag in ("halo", "glow") and is_gl) else (
                    clamp(fcol[0] * 0.68), clamp(fcol[1] * 0.68), clamp(fcol[2] * 0.68), 255)
                uv_info = (bx["uv"], sx, sy, sz, fname) if tag in ("head", "tablet", "wing") else None
                quads.append((z_avg, proj, fcol, edge, uv_info, shade))

    bpx_r, gpx_r = mb.base.load(), mb.glow.load()
    quads.sort(key=lambda q: -q[0])
    for _, proj, fcol, edge, uv_info, shade in quads:
        if uv_info is not None:
            (u0_, v0_), sx_, sy_, sz_, fn_ = uv_info
            iw_, ih_, id_ = max(1, int(round(sx_))), max(1, int(round(sy_))), max(1, int(round(sz_)))
            rx_, ry_, rw_, rh_ = {
                "top": (u0_ + id_, v0_, iw_, id_), "bot": (u0_ + id_ + iw_, v0_, iw_, id_),
                "right": (u0_, v0_ + id_, id_, ih_), "front": (u0_ + id_, v0_ + id_, iw_, ih_),
                "left": (u0_ + id_ + iw_, v0_ + id_, id_, ih_), "back": (u0_ + 2 * id_ + iw_, v0_ + id_, iw_, ih_),
            }[fn_]
            # proj order is (TL, BL, BR, TR) for front/back/right/left
            sx_st, sy_st = min(rw_, 8), min(rh_, 8)
            for ty in range(sy_st):
                fv0, fv1 = ty / sy_st, (ty + 1) / sy_st
                py = ry_ + min(rh_ - 1, int((ty + 0.5) / sy_st * rh_))
                for tx in range(sx_st):
                    fu0, fu1 = tx / sx_st, (tx + 1) / sx_st
                    px = rx_ + min(rw_ - 1, int((tx + 0.5) / sx_st * rw_))
                    bc = bpx_r[px, py]; gc = gpx_r[px, py]
                    if gc[3] > 35:
                        cc = lrgb(bc[:3], gc[:3], min(0.85, gc[3] / 255.0))
                        fs = 1.0
                    else:
                        cc = bc[:3]
                        fs = shade
                    def bl(uu, vv):
                        # (0)=TL, (1)=BL, (2)=BR, (3)=TR
                        lx = proj[0][0] * (1 - vv) + proj[1][0] * vv
                        ly = proj[0][1] * (1 - vv) + proj[1][1] * vv
                        rxp = proj[3][0] * (1 - vv) + proj[2][0] * vv
                        ryp = proj[3][1] * (1 - vv) + proj[2][1] * vv
                        return (lx * (1 - uu) + rxp * uu, ly * (1 - uu) + ryp * uu)
                    d.polygon([bl(fu0, fv0), bl(fu1, fv0), bl(fu1, fv1), bl(fu0, fv1)],
                              fill=(clamp(cc[0] * fs), clamp(cc[1] * fs), clamp(cc[2] * fs), 255))
            d.line(proj + [proj[0]], fill=edge, width=1)
        else:
            d.polygon(proj, fill=fcol, outline=edge)
    return im


def load_font(sz: int) -> ImageFont.ImageFont:
    for fp in ("C:/Windows/Fonts/meiryo.ttc", "C:/Windows/Fonts/YuGothM.ttc", "C:/Windows/Fonts/arial.ttf"):
        if Path(fp).exists():
            try:
                return ImageFont.truetype(fp, sz)
            except OSError:
                pass
    return ImageFont.load_default()


def make_preview(mb: ModelBuilder) -> None:
    W, H = 1520, 920
    canvas = Image.new("RGBA", (W, H), (14, 18, 30, 255))
    d = ImageDraw.Draw(canvas)
    ft, fm, fs = load_font(22), load_font(14), load_font(12)

    d.rectangle([0, 0, W, 56], fill=(24, 30, 50, 255))
    d.line([(0, 56), (W, 56)], fill=GOLD_HI + (255,), width=2)
    d.text((22, 14), "大天使 [BOSS] (solarion:archangel) — 3Dモデル大幅改修（天使の羽翼・明確な手腕・多重太陽輪・512×512 UV）",
           fill=IVORY_HI + (255,), font=ft)

    # Top row: Full-body 4 angles (FRONT, SIDE, 3/4, BACK)
    views = [
        ("正面 (FRONT)", 0.0, 2.0, 355, 430, 3.8),
        ("側面 (SIDE)", 90.0, 2.0, 315, 430, 3.8),
        ("斜め (3/4 VIEW)", 32.0, 6.0, 390, 430, 3.7),
        ("背面 (BACK)", 180.0, 2.0, 360, 430, 3.8),
    ]
    x = 22
    for label, yaw, pitch, vw, vh, sc in views:
        v = render_view(mb, (vw, vh), yaw, pitch, scale_px=sc, target=(0.0, 2.0, 0.0))
        canvas.paste(v, (x, 74))
        d.rectangle([x, 74, x + vw - 1, 74 + vh - 1], outline=GOLD + (255,), width=2)
        d.text((x + 12, 82), label, fill=GOLD_HI + (255,), font=fm)
        x += vw + 18

    # Bottom row: 3 High-Zoom Close-Up Panels verifying Head/Halo, Hands/Sword/Orb, Wing Feather Anatomy!
    zooms = [
        ("拡大①：頭部・王冠・二重太陽輪（遮蔽ゼロ・正面Z回転）", 0.0, 4.0, 480, 350, 7.2, (0.0, -7.8, 1.0)),
        ("拡大②：左手・右手・宝珠・大剣（紺袖×白磁肌×金甲の明確な対比）", 16.0, 10.0, 480, 350, 7.8, (0.0, 5.2, -1.8)),
        ("拡大③：天使の羽翼（湾曲した翼骨・層状覆羽・軸付き風切羽）", 155.0, 4.0, 480, 350, 4.8, (10.0, -1.5, 4.5)),
    ]
    zx = 22
    for label, yaw, pitch, zw, zh, sc, tgt in zooms:
        zv = render_view(mb, (zw, zh), yaw, pitch, scale_px=sc, target=tgt, bg=(20, 25, 42))
        canvas.paste(zv, (zx, 524))
        d.rectangle([zx, 524, zx + zw - 1, 524 + zh - 1], outline=AZURE_GLOW + (255,), width=2)
        d.text((zx + 12, 532), label, fill=RADIANT + (255,), font=fs)
        zx += zw + 18

    # Footer info bar
    d.rectangle([22, 886, W - 22, 912], fill=(22, 26, 44, 255))
    total_boxes = sum(len(p["boxes"]) for p in mb.parts)
    d.text((34, 891),
           f"骨数: {len(mb.parts)}階層  |  立体パーツ: {total_boxes}箱  |  テクスチャ: 512×512 (重なりゼロ・自動棚パック)  |  AI・ステータス・ID・当たり判定は一切未変更",
           fill=IVORY + (255,), font=fs)

    for out_d in (PREV_BUILD, PREV_ART):
        canvas.save(out_d / "archangel_overhaul_preview.png")
    print(f"Saved archangel_overhaul_preview.png to {PREV_BUILD} and {PREV_ART}")


def main() -> None:
    mb = build_archangel()
    make_preview(mb)


if __name__ == "__main__":
    main()
