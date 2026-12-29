"""Generate pixel-art Player Progression assets & comprehensive studio previews:
  1) Sculpted pixel-art 3D Evolution Parts (256x256 zero-overlap atlas + pinpoint _glow.png + .geo.json):
     - NATURE: NATURE (body), NATURE_FEET (feet), NATURE_EXTRA (body), NATURE_FEET_EXTRA (feet)
       Leaves, blossoms, briar vines/thorns & sprouts growing on shoulders and feet, swaying gently.
     - SPACE: SPACE (body), SPACE_RIFTS (body), SPACE_EXTRA (body)
       Glass shards, jagged spatial rifts & broken rings orbiting at a clear radius around torso center.
     - ORDER: ORDER (head), ORDER_FEATHERS (body), ORDER_EXTRA (head), ORDER_FEATHERS_EXTRA (body)
       Platinum halo, cross crest & neat ivory-gold feather fan pulsing regularly.
     - CHAOS: CHAOS (trail), CHAOS_ORNAMENTS (trail), CHAOS_EXTRA (trail)
       Dark-violet smoke shards, crimson fragments & small eye/fang ornaments trailing behind & flickering.
  2) Pixel-art Aura Sprite Atlas (64x64 RGBA + pinpoint _glow.png): 4 affinities x 4 crisp 8x8 sprites.
  3) Crisp pixel-art 16x16 crest.png & 10 bespoke 32x32 item icons (renewal_dew + 9 boss revival items).
  4) Studio previews (in build/progression_previews/):
     - evolution_states_base.png (6 rows x 4 views: Front / Side / Back / Far)
     - evolution_states_stacked_mixed.png (6 rows x 4 views: Front / Side / Back / Far)
     - progression_items_preview.png (10 items x 3 views: Inventory / Held / Dropped)

Run from anywhere: python tools/progression_assets_art.py
"""
from __future__ import annotations

import json
import math
from pathlib import Path
from typing import Any

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/solarion"
GEO_OUT = ASSETS / "models/entity/evolution_parts.geo.json"
TEX_OUT = ASSETS / "textures/entity/evolution_parts.png"
GLOW_OUT = ASSETS / "textures/entity/evolution_parts_glow.png"
AURA_OUT = ASSETS / "textures/entity/evolution_aura.png"
AURA_GLOW_OUT = ASSETS / "textures/entity/evolution_aura_glow.png"
CREST_OUT = ASSETS / "textures/entity/crest.png"
ITEM_DIR = ASSETS / "textures/item"

PREVIEW_DIR = ROOT / "build/progression_previews"
PREVIEW_DIR.mkdir(parents=True, exist_ok=True)
GEO_OUT.parent.mkdir(parents=True, exist_ok=True)
TEX_OUT.parent.mkdir(parents=True, exist_ok=True)
ITEM_DIR.mkdir(parents=True, exist_ok=True)


def hash2(x: int, y: int, seed: int) -> float:
    n = (x * 374761393 + y * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def clamp_byte(v: float) -> int:
    return max(0, min(255, int(round(v))))


def quantize_step(t: float, palette: list[tuple[int, int, int]]) -> tuple[int, int, int]:
    idx = max(0, min(len(palette) - 1, int(math.floor(t * len(palette)))))
    return palette[idx]


def make_pixel_painter(
    palette: list[tuple[int, int, int]],
    glow_col: tuple[int, int, int] | None = None,
    glow_mode: str = "none",
    glow_alpha: int = 235,
    seed: int = 1,
    outline: bool = True,
):
    """Discrete 3-4 tone pixel-art face painter with crisp dark rim & pinpoint-only glow."""
    dark = palette[0]
    mid = palette[min(1, len(palette) - 1)]
    hi = palette[min(2, len(palette) - 1)]
    spec = palette[-1]

    def bfn(x: int, y: int, rw: int, rh: int, fn: str):
        is_edge = (x == 0 or y == 0 or x == rw - 1 or y == rh - 1)
        is_top_left = (x == 0 or y == 0)
        is_bot_right = (x == rw - 1 or y == rh - 1)
        if outline and rw >= 3 and rh >= 3:
            if is_bot_right:
                return dark + (255,)
            if is_top_left:
                return (hi if (x + y) % 2 == 0 else mid) + (255,)
        elif rw >= 2 and rh >= 2 and is_bot_right:
            return dark + (255,)
        n = hash2(x, y, seed + (17 if fn in ("top", "front") else 3))
        if y == 0 and rw >= 2 and rh >= 2 and n > 0.35:
            return spec + (255,)
        if n > 0.78 and len(palette) >= 4:
            return spec + (255,)
        if n > 0.44:
            return hi + (255,)
        if n > 0.16:
            return mid + (255,)
        return dark + (255,)

    def gfn(x: int, y: int, rw: int, rh: int, fn: str):
        if glow_col is None or glow_mode == "none":
            return None
        if glow_mode == "center":
            cx, cy = rw // 2, rh // 2
            if x == cx and y == cy:
                return glow_col + (glow_alpha,)
            return None
        if glow_mode == "tip":
            if (x == 0 and y == 0) or (rw == 1 and rh == 1):
                return glow_col + (glow_alpha,)
            if fn in ("top", "front") and x == rw // 2 and y == 0:
                return glow_col + (glow_alpha,)
            return None
        if glow_mode == "edge_hi":
            if x == 0 and (y % 2 == 0 or rh <= 2):
                return glow_col + (glow_alpha,)
            return None
        if glow_mode == "core_dot":
            if x == rw // 2 and y == rh // 2:
                return glow_col + (glow_alpha,)
            return None
        if glow_mode == "solid_point":
            return glow_col + (glow_alpha,)
        return None

    return bfn, gfn


def make_eye_painter():
    """Small chaos eye ornament: dark-violet rim, crimson iris, glowing vertical slit pupil."""
    def bfn(x: int, y: int, rw: int, rh: int, fn: str):
        if fn in ("front", "back"):
            cx = (rw - 1) * 0.5
            cy = (rh - 1) * 0.5
            if abs(x - cx) <= 0.55 and abs(y - cy) <= 1.05:
                return (255, 240, 192, 255)  # sharp vertical slit pupil
            if y == 0 or y == rh - 1:
                return (28, 10, 42, 255)
            if x == 0 or x == rw - 1:
                return (62, 16, 78, 255)
            return (220, 34, 72, 255) if (x + y) % 2 == 0 else (152, 18, 52, 255)
        return (42, 14, 58, 255) if (x + y) % 2 == 0 else (20, 8, 30, 255)

    def gfn(x: int, y: int, rw: int, rh: int, fn: str):
        if fn in ("front", "back"):
            cx = (rw - 1) * 0.5
            cy = (rh - 1) * 0.5
            if abs(x - cx) <= 0.55 and abs(y - cy) <= 1.05:
                return (255, 224, 150, 255)
            if abs(x - cx) <= 1.15 and abs(y - cy) <= 0.55:
                return (255, 58, 96, 210)
        return None

    return bfn, gfn


def make_rift_painter():
    """Jagged spatial rift: void-black core, indigo-violet serrated rim, crisp center glint."""
    def bfn(x: int, y: int, rw: int, rh: int, fn: str):
        if fn in ("front", "back"):
            cx = (rw - 1) * 0.5
            if abs(x - cx) <= 0.55 and 1 <= y <= rh - 2:
                return (6, 4, 16, 255)
            if y == 0 or y == rh - 1:
                return (142, 218, 255, 255)
            if (x + y) % 2 == 0:
                return (96, 84, 212, 255)
            return (54, 42, 134, 255)
        return (28, 22, 74, 255) if (x + y) % 2 == 0 else (10, 8, 28, 255)

    def gfn(x: int, y: int, rw: int, rh: int, fn: str):
        if fn in ("front", "back"):
            cx = (rw - 1) * 0.5
            cy = (rh - 1) * 0.5
            if abs(x - cx) <= 0.55 and abs(y - cy) <= 0.6:
                return (206, 244, 255, 255)
            if y == 0 or y == rh - 1:
                return (132, 186, 255, 220)
        return None

    return bfn, gfn


def make_feather_painter():
    """Neat platinum-ivory feather with antique gold quill edge & pinpoint gold tip."""
    def bfn(x: int, y: int, rw: int, rh: int, fn: str):
        if y == rh - 1:
            return (176, 138, 64, 255)
        if x == 0 and y % 2 == 0:
            return (248, 226, 152, 255)
        if y <= 1:
            return (252, 250, 242, 255)
        if (x + y) % 3 == 0:
            return (212, 210, 200, 255)
        if x == rw - 1:
            return (156, 154, 150, 255)
        return (236, 232, 222, 255)

    def gfn(x: int, y: int, rw: int, rh: int, fn: str):
        if fn in ("front", "back") and x == rw // 2 and y == 0:
            return (255, 244, 198, 220)
        return None

    return bfn, gfn


class ShelfPacker:
    def __init__(self, w: int = 256, h: int = 256, pad: int = 1) -> None:
        self.w, self.h, self.pad = w, h, pad
        self.x = pad
        self.y = pad
        self.sh = 0

    def alloc(self, sx: float, sy: float, sz: float) -> tuple[int, int, int, int, int]:
        iw = max(1, int(math.ceil(sx)))
        ih = max(1, int(math.ceil(sy)))
        id_ = max(1, int(math.ceil(sz)))
        rw = 2 * (iw + id_)
        rh = id_ + ih
        if self.x + rw + self.pad > self.w:
            self.x = self.pad
            self.y += self.sh + self.pad
            self.sh = 0
        if self.y + rh + self.pad > self.h:
            raise RuntimeError(f"Atlas overflow at ({self.x},{self.y}) needing {rw}x{rh}")
        u, v = self.x, self.y
        self.x += rw + self.pad
        self.sh = max(self.sh, rh)
        return u, v, iw, ih, id_


def paint_box(
    base: Image.Image,
    glow: Image.Image,
    u: int,
    v: int,
    iw: int,
    ih: int,
    id_: int,
    bfn,
    gfn=None,
) -> None:
    bpx = base.load()
    gpx = glow.load()
    faces = [
        ("top",    u + id_,           v,       iw,  id_),
        ("bottom", u + id_ + iw,      v,       iw,  id_),
        ("right",  u,                 v + id_, id_, ih),
        ("front",  u + id_,           v + id_, iw,  ih),
        ("left",   u + id_ + iw,      v + id_, id_, ih),
        ("back",   u + 2 * id_ + iw,  v + id_, iw,  ih),
    ]
    for fn, fx, fy, fw, fh in faces:
        for dy in range(fh):
            for dx in range(fw):
                c = bfn(dx, dy, fw, fh, fn)
                if c is not None:
                    bpx[fx + dx, fy + dy] = c
                if gfn is not None:
                    gc = gfn(dx, dy, fw, fh, fn)
                    if gc is not None and gc[3] > 0:
                        gpx[fx + dx, fy + dy] = gc


# ===========================================================================
# 1B. Sculpted Pixel-Art 3D Evolution Parts (14 groups, 256x256 atlas)
# ===========================================================================
def build_evolution_parts() -> dict[str, Any]:
    packer = ShelfPacker(256, 256, pad=1)
    base = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    glow = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    groups: list[dict[str, Any]] = []

    def add_group(name: str, attach: str, pivot: list[float]) -> list[dict[str, Any]]:
        boxes: list[dict[str, Any]] = []
        groups.append({"name": name, "attach": attach, "pivot": pivot, "boxes": boxes})
        return boxes

    def put_box(
        boxes: list[dict[str, Any]],
        orig: list[float],
        sz: list[float],
        painter,
        rot: list[float] | None = None,
        rot_pivot: list[float] | None = None,
    ) -> None:
        bfn, gfn = painter
        u, v, iw, ih, id_ = packer.alloc(sz[0], sz[1], sz[2])
        paint_box(base, glow, u, v, iw, ih, id_, bfn, gfn)
        entry: dict[str, Any] = {
            "origin": [round(c, 3) for c in orig],
            "size": [round(c, 3) for c in sz],
            "uv": [u, v],
        }
        if rot is not None:
            entry["rot"] = [round(c, 3) for c in rot]
            rp = rot_pivot if rot_pivot is not None else [
                orig[0] + sz[0] * 0.5,
                orig[1] + sz[1] * 0.5,
                orig[2] + sz[2] * 0.5,
            ]
            entry["rot_pivot"] = [round(c, 3) for c in rp]
        boxes.append(entry)

    # --- NATURE palettes (bark/briar, leaf, blossom, dew) ---
    p_briar = make_pixel_painter(
        [(38, 26, 20), (68, 46, 30), (102, 68, 42)], seed=11
    )
    p_thorn = make_pixel_painter(
        [(46, 20, 26), (94, 34, 42), (146, 56, 58)], seed=12
    )
    p_leaf = make_pixel_painter(
        [(18, 68, 36), (34, 126, 58), (74, 194, 92), (154, 240, 142)],
        glow_col=(118, 250, 148), glow_mode="tip", glow_alpha=155, seed=13,
    )
    p_sprout = make_pixel_painter(
        [(26, 102, 46), (62, 186, 82), (132, 238, 128), (218, 255, 196)],
        glow_col=(172, 255, 178), glow_mode="tip", glow_alpha=215, seed=14,
    )
    p_petal = make_pixel_painter(
        [(168, 74, 104), (228, 128, 158), (250, 198, 212), (255, 242, 244)],
        seed=15,
    )
    p_flower_core = make_pixel_painter(
        [(182, 134, 34), (242, 204, 72), (255, 246, 172)],
        glow_col=(255, 236, 124), glow_mode="solid_point", glow_alpha=235, seed=16,
    )
    p_dew = make_pixel_painter(
        [(98, 204, 156), (174, 248, 208), (240, 255, 246)],
        glow_col=(168, 255, 214), glow_mode="solid_point", glow_alpha=235, seed=17,
    )

    # NATURE (attach: body) — asymmetric small briar vines, leaves, sprouts & buds on shoulders
    nb = add_group("NATURE", "body", [0.0, 0.2, 0.5])
    # Right shoulder (x > 0): briar vine climbing gently from back shoulder corner
    put_box(nb, [3.8, -0.5, -0.9], [4.0, 1.1, 1.1], p_briar, rot=[0, -8, -12])
    put_box(nb, [6.4, -2.5, -0.5], [1.2, 2.6, 1.2], p_briar, rot=[-12, 0, 18])
    put_box(nb, [7.2, -4.3, -0.2], [1.1, 2.2, 1.0], p_sprout, rot=[-10, 0, 26])
    put_box(nb, [5.0, 0.6, 1.4], [2.6, 1.1, 0.9], p_briar, rot=[18, 24, 12])
    # Small thorns on briar
    put_box(nb, [5.4, -1.3, -1.1], [0.9, 1.0, 0.9], p_thorn, rot=[0, 0, -35])
    put_box(nb, [7.4, -1.9, 0.7], [0.9, 1.0, 0.9], p_thorn, rot=[0, 0, 38])
    # Fuller crisp shoulder leaves
    put_box(nb, [7.0, -2.8, -1.2], [3.2, 1.0, 1.6], p_leaf, rot=[-16, -20, -24])
    put_box(nb, [4.6, -1.8, 0.9], [2.6, 1.0, 1.4], p_leaf, rot=[22, 18, -30])
    # Small shoulder blossom bud
    put_box(nb, [6.4, -3.7, -1.2], [2.0, 1.2, 1.8], p_petal, rot=[0, 0, 12])
    put_box(nb, [6.95, -3.5, -0.8], [0.9, 0.9, 1.0], p_flower_core)
    # Left shoulder (x < 0): slightly smaller asymmetric vine + leaf + sprout
    put_box(nb, [-7.6, -0.4, -0.7], [3.8, 1.1, 1.1], p_briar, rot=[0, 10, 14])
    put_box(nb, [-7.8, -2.6, 0.2], [1.1, 2.6, 1.1], p_briar, rot=[10, 0, -22])
    put_box(nb, [-8.6, -4.1, 0.4], [1.0, 2.0, 1.0], p_sprout, rot=[8, 0, -28])
    put_box(nb, [-6.2, -1.2, 1.3], [0.9, 1.0, 0.9], p_thorn, rot=[0, 0, 35])
    put_box(nb, [-9.8, -1.9, -1.0], [3.0, 1.0, 1.5], p_leaf, rot=[-10, 20, 24])
    put_box(nb, [-6.6, -1.4, 1.0], [2.5, 1.0, 1.3], p_leaf, rot=[18, -22, 26])

    # NATURE_FEET (attach: feet) — y=0 is ground, negative Y is UP
    nf = add_group("NATURE_FEET", "feet", [0.0, 0.0, 0.0])
    feet_spots = [
        (6.8, -2.8, 1, 1.15),
        (-6.6, -2.2, -1, 1.05),
        (6.0, 4.4, 1, 1.1),
        (-6.2, 3.8, -1, 0.95),
    ]
    for fx, fz, sd, sc in feet_spots:
        h = 2.9 * sc
        put_box(nf, [fx - 0.55, -h, fz - 0.55], [1.1, h, 1.1], p_briar, rot=[sd * 10, 0, sd * -12])
        put_box(nf, [fx - 0.55 + sd * 0.9, -h - 1.3, fz - 0.45], [1.2, 1.7, 0.9], p_sprout, rot=[0, 0, sd * -22])
        put_box(nf, [fx - 1.5, -1.3, fz - 0.6], [3.0, 0.9, 1.3], p_leaf, rot=[0, sd * 28, sd * 14])
        if sd > 0:
            put_box(nf, [fx - 0.85, -h - 0.9, fz - 0.9], [1.7, 1.1, 1.7], p_petal)
            put_box(nf, [fx - 0.4, -h - 1.2, fz - 0.45], [0.8, 0.8, 0.8], p_flower_core)
        else:
            put_box(nf, [fx - 0.45, -1.9, fz - 0.9], [0.9, 1.1, 0.9], p_thorn, rot=[18, 0, 20])

    # NATURE_EXTRA (attach: body) — opened shoulder blossoms & extra dew sprout (stack >= 2)
    nbe = add_group("NATURE_EXTRA", "body", [0.0, -1.5, 0.2])
    for sd in (-1, 1):
        cx = sd * 8.2
        put_box(nbe, [cx - 1.1, -3.5, -0.5], [2.2, 1.1, 1.1], p_petal, rot=[0, 0, sd * 16])
        put_box(nbe, [cx - 0.55, -4.1, -0.5], [1.1, 2.2, 1.1], p_petal, rot=[0, 0, sd * 16])
        put_box(nbe, [cx - 0.45, -3.4, -0.8], [0.9, 0.9, 0.9], p_flower_core)
        put_box(nbe, [sd * 5.6 - 0.45, -2.9, 1.6], [0.9, 0.9, 0.9], p_dew)
    put_box(nbe, [5.8, 2.2, 1.8], [2.0, 0.9, 1.0], p_leaf, rot=[16, 12, 24])
    put_box(nbe, [-6.0, 1.8, 1.8], [2.0, 0.9, 1.0], p_leaf, rot=[16, -12, -24])

    # NATURE_FEET_EXTRA (attach: feet) — extra lower blossom & briar sprig (stack >= 2)
    nfe = add_group("NATURE_FEET_EXTRA", "feet", [0.0, 0.0, 0.0])
    for fx, fz, sd in ((7.6, 0.8, 1), (-7.4, 0.6, -1), (0.8, 6.2, 1)):
        put_box(nfe, [fx - 0.45, -3.4, fz - 0.45], [0.9, 3.4, 0.9], p_briar, rot=[0, 0, sd * 14])
        put_box(nfe, [fx - 0.9, -4.2, fz - 0.9], [1.8, 1.0, 1.8], p_petal, rot=[0, 45, 0])
        put_box(nfe, [fx - 0.4, -4.4, fz - 0.4], [0.8, 0.8, 0.8], p_flower_core)
        put_box(nfe, [fx + sd * 0.8 - 0.45, -2.0, fz - 0.45], [1.0, 0.9, 0.9], p_thorn, rot=[0, 0, sd * 35])

    # --- SPACE palettes (hard navy/ice glass, broken ring metal, jagged rift) ---
    p_glass = make_pixel_painter(
        [(26, 44, 118), (58, 108, 198), (126, 206, 246), (228, 250, 255)],
        glow_col=(156, 232, 255), glow_mode="edge_hi", glow_alpha=225, seed=21,
    )
    p_ring = make_pixel_painter(
        [(36, 40, 88), (78, 92, 168), (144, 166, 224), (218, 236, 255)],
        glow_col=(136, 186, 255), glow_mode="tip", glow_alpha=185, seed=22,
    )
    p_ring_end = make_pixel_painter(
        [(76, 118, 228), (142, 212, 255), (242, 252, 255)],
        glow_col=(176, 232, 255), glow_mode="solid_point", glow_alpha=245, seed=23,
    )
    p_rift = make_rift_painter()

    # SPACE (attach: body, centered at (0,0,0) = torso center in EvolutionClient)
    sp = add_group("SPACE", "body", [0.0, 0.0, 0.0])
    ring_r = 11.4
    # Broken ring arc 1 (0..112 deg)
    for i in range(5):
        ang = math.radians(10.0 + i * 24.0)
        x = math.cos(ang) * ring_r
        z = math.sin(ang) * ring_r
        put_box(sp, [x - 2.1, -0.55, z - 0.5], [4.2, 1.0, 1.0], p_ring,
                rot=[0, -math.degrees(ang) + 90.0, 0], rot_pivot=[x, 0.0, z])
    # Glowing fractured endpoint on arc 1
    e1 = math.radians(122.0)
    put_box(sp, [math.cos(e1) * ring_r - 0.6, -0.7, math.sin(e1) * ring_r - 0.6], [1.2, 1.3, 1.2], p_ring_end)
    # Broken ring arc 2 (196..292 deg)
    for i in range(4):
        ang = math.radians(200.0 + i * 26.0)
        x = math.cos(ang) * ring_r
        z = math.sin(ang) * ring_r
        put_box(sp, [x - 2.0, -0.5, z - 0.5], [4.0, 1.0, 1.0], p_ring,
                rot=[0, -math.degrees(ang) + 90.0, 0], rot_pivot=[x, 0.0, z])
    e2 = math.radians(188.0)
    put_box(sp, [math.cos(e2) * ring_r - 0.55, -0.65, math.sin(e2) * ring_r - 0.55], [1.1, 1.2, 1.1], p_ring_end)
    # 3 sharp floating glass shards outside body radius
    shard_specs = [
        (12.2, -3.4, -2.2, 1.2, 4.6, 2.2, [14, -24, 22]),
        (-11.8, 2.4, -3.8, 1.1, 4.2, 2.0, [-18, 28, -26]),
        (2.8, -5.2, 11.4, 2.0, 3.8, 1.0, [20, 14, -18]),
    ]
    for sx, sy, sz, bw, bh, bd, srot in shard_specs:
        put_box(sp, [sx - bw * 0.5, sy - bh * 0.5, sz - bd * 0.5], [bw, bh, bd], p_glass, rot=srot)

    # SPACE_RIFTS (attach: body, centered at (0,0,0), counter-orbiting)
    sr = add_group("SPACE_RIFTS", "body", [0.0, 0.0, 0.0])
    # Jagged vertical-diagonal rift 1 (front-right arc)
    put_box(sr, [10.4, -4.6, 5.2], [2.4, 6.2, 0.8], p_rift, rot=[12, -52, 18])
    put_box(sr, [9.9, -1.6, 5.8], [1.6, 3.8, 0.7], p_rift, rot=[12, -52, -14])
    # Jagged rift 2 (rear-left arc)
    put_box(sr, [-11.2, -2.0, 4.6], [2.2, 5.6, 0.8], p_rift, rot=[-10, 46, -20])
    put_box(sr, [-10.8, 0.4, 5.1], [1.5, 3.2, 0.7], p_rift, rot=[-10, 46, 16])
    # Smaller tilted broken arc segment
    for i in range(3):
        ang = math.radians(60.0 + i * 28.0)
        rx = math.cos(ang) * 10.6
        ry = math.sin(ang) * 4.2 + 2.0
        rz = -math.sin(ang) * 9.6
        put_box(sr, [rx - 1.6, ry - 0.45, rz - 0.45], [3.2, 0.9, 0.9], p_ring,
                rot=[18, math.degrees(ang), 14], rot_pivot=[rx, ry, rz])

    # SPACE_EXTRA (attach: body, centered at (0,0,0), stack >= 2)
    spe = add_group("SPACE_EXTRA", "body", [0.0, 0.0, 0.0])
    extra_shards = [
        (13.2, 2.8, 1.8, 1.0, 3.8, 1.8, [-16, -20, -28]),
        (-13.0, -3.2, -1.4, 1.0, 3.8, 1.9, [16, 22, 26]),
        (-3.6, -5.8, -11.6, 1.8, 3.4, 1.0, [-18, 10, 24]),
        (6.4, 4.4, -10.8, 1.6, 3.0, 1.0, [22, -32, -16]),
    ]
    for sx, sy, sz, bw, bh, bd, srot in extra_shards:
        put_box(spe, [sx - bw * 0.5, sy - bh * 0.5, sz - bd * 0.5], [bw, bh, bd], p_glass, rot=srot)
    # Extra mini rift & outer broken arc piece
    put_box(spe, [-2.4, -6.2, 12.2], [2.0, 4.4, 0.7], p_rift, rot=[10, 12, 24])
    put_box(spe, [11.8, 0.8, -6.8], [3.6, 0.9, 0.9], p_ring, rot=[0, 30, 18])
    put_box(spe, [13.2, 1.4, -7.8], [1.0, 1.0, 1.0], p_ring_end)

    # --- ORDER palettes (platinum, antique gold, ivory feather, pinpoint diamond core) ---
    p_plat = make_pixel_painter(
        [(138, 140, 148), (190, 192, 198), (232, 232, 236), (254, 252, 244)],
        glow_col=(255, 248, 220), glow_mode="tip", glow_alpha=125, seed=31,
    )
    p_gold = make_pixel_painter(
        [(132, 92, 28), (192, 144, 48), (238, 200, 96), (255, 240, 168)],
        glow_col=(255, 228, 138), glow_mode="tip", glow_alpha=135, seed=32,
    )
    p_order_core = make_pixel_painter(
        [(214, 186, 108), (246, 228, 164), (255, 254, 238)],
        glow_col=(255, 246, 198), glow_mode="solid_point", glow_alpha=245, seed=33,
    )
    p_feather = make_feather_painter()

    # ORDER (attach: head) — crisp octagonal platinum halo & centered cross emblem overhead/behind
    ob = add_group("ORDER", "head", [0.0, -11.8, 1.8])
    cy, hz = -11.8, 2.2
    for i in range(8):
        ang = i * 45.0
        rad = math.radians(ang)
        rx = math.cos(rad) * 4.5
        ry = cy + math.sin(rad) * 4.5
        put_box(ob, [rx - 1.6, ry - 0.45, hz - 0.35], [3.2, 0.9, 0.7],
                p_plat if i % 2 == 0 else p_gold,
                rot=[-22, 0, ang + 90.0], rot_pivot=[rx, ry, hz])
    # 4 cardinal cross ticks & jewel points
    put_box(ob, [-0.5, cy - 8.2, hz - 0.4], [1.0, 3.2, 0.7], p_plat, rot=[-22, 0, 0], rot_pivot=[0, cy, hz])
    put_box(ob, [-0.5, cy + 4.9, hz - 0.4], [1.0, 2.4, 0.7], p_gold, rot=[-22, 0, 0], rot_pivot=[0, cy, hz])
    put_box(ob, [-7.8, cy - 0.5, hz - 0.4], [2.8, 1.0, 0.7], p_plat, rot=[-22, 0, 0], rot_pivot=[0, cy, hz])
    put_box(ob, [5.0, cy - 0.5, hz - 0.4], [2.8, 1.0, 0.7], p_plat, rot=[-22, 0, 0], rot_pivot=[0, cy, hz])
    # Center cross crest + glowing heart point
    put_box(ob, [-0.5, cy - 2.3, hz - 0.4], [1.0, 4.6, 0.7], p_plat, rot=[-22, 0, 0], rot_pivot=[0, cy, hz])
    put_box(ob, [-2.2, cy - 0.5, hz - 0.4], [4.4, 1.0, 0.7], p_plat, rot=[-22, 0, 0], rot_pivot=[0, cy, hz])
    put_box(ob, [-0.65, cy - 0.65, hz - 0.5], [1.3, 1.3, 0.9], p_order_core, rot=[-22, 0, 45], rot_pivot=[0, cy, hz])
    for rx, ry in ((0.0, -4.6), (0.0, 4.6), (-4.6, 0.0), (4.6, 0.0)):
        put_box(ob, [rx - 0.45, cy + ry - 0.45, hz - 0.45], [0.9, 0.9, 0.8], p_order_core,
                rot=[-22, 0, 45], rot_pivot=[0, cy, hz])

    # ORDER_FEATHERS (attach: body) — neat compact symmetrical fan of platinum-ivory feathers behind back
    of = add_group("ORDER_FEATHERS", "body", [0.0, 2.2, 3.6])
    # Small back cross clasp
    put_box(of, [-0.6, 0.6, 3.0], [1.2, 3.6, 0.8], p_gold)
    put_box(of, [-1.8, 1.8, 3.0], [3.6, 1.1, 0.8], p_plat)
    put_box(of, [-0.55, 1.8, 3.3], [1.1, 1.1, 0.7], p_order_core, rot=[0, 0, 45])
    # 3 crisp fanned pairs of feathers extending neatly outward from shoulder blades
    for sd in (-1, 1):
        put_box(of, [sd * 3.8 - 0.7, -2.6, 3.5], [1.4, 6.2, 0.7], p_feather,
                rot=[-8, sd * -10, sd * -36], rot_pivot=[sd * 1.9, 2.4, 3.5])
        put_box(of, [sd * 5.2 - 0.65, -0.3, 3.8], [1.3, 5.8, 0.7], p_feather,
                rot=[-6, sd * -14, sd * -64], rot_pivot=[sd * 2.1, 2.8, 3.8])
        put_box(of, [sd * 4.6 - 0.6, 2.6, 4.0], [1.2, 4.8, 0.7], p_feather,
                rot=[-4, sd * -12, sd * -92], rot_pivot=[sd * 2.0, 3.8, 4.0])

    # ORDER_EXTRA (attach: head) — diagonal small crosses & crown cross (stack >= 2)
    obe = add_group("ORDER_EXTRA", "head", [0.0, cy, hz])
    for ang in (45.0, 135.0, 225.0, 315.0):
        rad = math.radians(ang)
        rx = math.cos(rad) * 6.9
        ry = cy + math.sin(rad) * 6.9
        put_box(obe, [rx - 0.4, ry - 1.3, hz + 0.15], [0.8, 2.6, 0.6], p_gold,
                rot=[-22, 0, 0], rot_pivot=[0, cy, hz])
        put_box(obe, [rx - 1.3, ry - 0.4, hz + 0.15], [2.6, 0.8, 0.6], p_plat,
                rot=[-22, 0, 0], rot_pivot=[0, cy, hz])
        put_box(obe, [rx - 0.4, ry - 0.4, hz + 0.1], [0.8, 0.8, 0.7], p_order_core,
                rot=[-22, 0, 0], rot_pivot=[0, cy, hz])
    # Top miniature upright cross
    put_box(obe, [-0.45, cy - 10.6, hz + 0.05], [0.9, 2.6, 0.6], p_gold, rot=[-22, 0, 0], rot_pivot=[0, cy, hz])
    put_box(obe, [-1.2, cy - 9.8, hz + 0.05], [2.4, 0.8, 0.6], p_order_core, rot=[-22, 0, 0], rot_pivot=[0, cy, hz])

    # ORDER_FEATHERS_EXTRA (attach: body) — extra outer pair of gold-rimmed feathers (stack >= 2)
    ofe = add_group("ORDER_FEATHERS_EXTRA", "body", [0.0, 2.2, 4.1])
    for sd in (-1, 1):
        put_box(ofe, [sd * 6.8 - 0.65, -3.2, 4.2], [1.3, 6.4, 0.7], p_feather,
                rot=[-10, sd * -16, sd * -48], rot_pivot=[sd * 2.6, 1.8, 4.2])
        put_box(ofe, [sd * 6.0 - 0.55, 4.4, 4.3], [1.1, 4.2, 0.7], p_gold,
                rot=[-6, sd * -14, sd * -108], rot_pivot=[sd * 2.4, 5.0, 4.3])

    # --- CHAOS palettes (dark-violet smoke shards, crimson fragments, bone fangs, slit eye) ---
    p_smoke = make_pixel_painter(
        [(16, 8, 28), (36, 16, 56), (68, 28, 92), (108, 44, 134)],
        seed=41,
    )
    p_crimson = make_pixel_painter(
        [(68, 10, 26), (144, 18, 46), (222, 36, 74), (255, 118, 132)],
        glow_col=(255, 56, 92), glow_mode="tip", glow_alpha=240, seed=42,
    )
    p_fang = make_pixel_painter(
        [(132, 116, 122), (196, 182, 178), (242, 232, 224)],
        seed=43,
    )
    p_fang_tip = make_pixel_painter(
        [(164, 24, 48), (236, 54, 86), (255, 162, 172)],
        glow_col=(255, 68, 96), glow_mode="tip", glow_alpha=225, seed=44,
    )
    p_eye = make_eye_painter()

    # CHAOS (attach: trail) — trailing dark-violet smoke chips & sharp crimson shards behind/beside
    ch = add_group("CHAOS", "trail", [0.0, 2.0, 7.6])
    smoke_boxes = [
        (6.8, -1.8, 6.2, 2.8, 2.2, 1.4, [12, -20, 24]),
        (-7.4, 1.4, 6.6, 3.0, 2.0, 1.5, [-14, 18, -28]),
        (4.6, 4.2, 8.6, 2.6, 2.6, 1.4, [20, 14, -18]),
        (-5.2, -3.4, 8.2, 2.4, 2.4, 1.3, [-16, -24, 32]),
        (8.4, 2.8, 7.8, 2.2, 2.8, 1.2, [8, -28, -14]),
        (-8.2, -1.2, 7.6, 2.2, 2.6, 1.2, [-10, 26, 22]),
    ]
    for sx, sy, sz, bw, bh, bd, srot in smoke_boxes:
        put_box(ch, [sx - bw * 0.5, sy - bh * 0.5, sz - bd * 0.5], [bw, bh, bd], p_smoke, rot=srot)
    crimson_shards = [
        (7.8, -3.2, 5.8, 1.0, 3.4, 1.1, [16, -14, 26]),
        (-8.0, 3.2, 6.2, 1.0, 3.2, 1.1, [-18, 22, -24]),
        (6.0, 6.4, 8.2, 0.9, 3.0, 1.0, [22, 10, -34]),
        (-6.2, 6.0, 7.8, 0.9, 2.8, 1.0, [-14, -16, 36]),
        (0.6, -4.6, 9.2, 1.1, 3.2, 0.9, [24, 8, -12]),
    ]
    for sx, sy, sz, bw, bh, bd, srot in crimson_shards:
        put_box(ch, [sx - bw * 0.5, sy - bh * 0.5, sz - bd * 0.5], [bw, bh, bd], p_crimson, rot=srot)

    # CHAOS_ORNAMENTS (attach: trail) — eye ornament & flanking small curved fangs
    cho = add_group("CHAOS_ORNAMENTS", "trail", [0.0, 0.5, 6.8])
    # Single watchful eye ornament peering past upper-right shoulder
    put_box(cho, [5.8, -6.6, 5.8], [4.2, 2.8, 1.2], p_eye, rot=[8, -16, -8])
    # Flanking small curved fang ornaments (lower rear flanks)
    for sd in (-1, 1):
        put_box(cho, [sd * 8.2 - 0.7, 2.6, 5.4], [1.4, 3.0, 1.4], p_fang, rot=[-24, sd * 18, sd * 24])
        put_box(cho, [sd * 8.5 - 0.45, 0.4, 4.9], [0.9, 2.4, 0.9], p_fang_tip, rot=[-32, sd * 18, sd * 30])

    # CHAOS_EXTRA (attach: trail) — second eye ornament + extra fangs/shards/smoke (stack >= 2)
    che = add_group("CHAOS_EXTRA", "trail", [0.0, 0.5, 7.4])
    put_box(che, [-9.8, -6.0, 6.4], [4.2, 2.8, 1.2], p_eye, rot=[6, 20, 10])
    put_box(che, [9.2, 0.4, 8.8], [2.6, 2.6, 1.4], p_smoke, rot=[-12, -20, 42])
    put_box(che, [-9.4, 4.2, 8.6], [2.4, 2.4, 1.4], p_smoke, rot=[14, 18, -38])
    put_box(che, [9.6, -2.0, 7.4], [1.0, 3.6, 1.0], p_crimson, rot=[22, -24, 34])
    put_box(che, [-9.8, -2.6, 7.4], [1.0, 3.4, 1.0], p_crimson, rot=[-18, 22, -32])
    for sd in (-1, 1):
        put_box(che, [sd * 8.6 - 0.5, 6.4, 6.4], [1.0, 2.6, 1.0], p_fang, rot=[-18, sd * 14, sd * -28])
        put_box(che, [sd * 8.9 - 0.4, 4.8, 6.0], [0.8, 1.8, 0.8], p_fang_tip, rot=[-28, sd * 14, sd * -34])

    base.save(TEX_OUT)
    glow.save(GLOW_OUT)
    geo = {"texture_size": [256, 256], "groups": groups}
    GEO_OUT.write_text(json.dumps(geo, indent=2) + "\n", encoding="utf-8")
    tot = sum(len(g["boxes"]) for g in groups)
    print(f"Evolution parts: {len(groups)} groups, {tot} boxes, atlas max_y={packer.y + packer.sh}/256")
    return geo


# ===========================================================================
# 1C. Pixel-Art Aura Sprite Atlas (64x64 RGBA, 4 affinities x 4 8x8 sprites)
# ===========================================================================
def stamp_sprite(img: Image.Image, glow: Image.Image, cell_x: int, cell_y: int,
                 rows: list[str], g_rows: list[str], colors: dict[str, tuple[int, int, int, int]],
                 g_colors: dict[str, tuple[int, int, int, int]]) -> None:
    ox, oy = cell_x * 16 + 4, cell_y * 16 + 4
    # Draw crisp 8x8 centered in each 16x16 cell to eliminate atlas bleeding with mipmaps/linear edge
    px = img.load()
    gpx = glow.load()
    for y, r in enumerate(rows):
        for x, ch in enumerate(r):
            if ch in colors:
                px[ox + x, oy + y] = colors[ch]
    for y, r in enumerate(g_rows):
        for x, ch in enumerate(r):
            if ch in g_colors:
                gpx[ox + x, oy + y] = g_colors[ch]


def build_aura_atlas() -> None:
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    glow = Image.new("RGBA", (64, 64), (0, 0, 0, 0))

    # Row 0: NATURE (leaf, flower, sprout, dew)
    nc = {
        "d": (20, 74, 38, 255),
        "m": (48, 168, 76, 255),
        "l": (122, 236, 134, 255),
        "p": (244, 152, 182, 255),
        "w": (255, 240, 244, 255),
        "y": (255, 224, 96, 255),
        "b": (96, 62, 38, 255),
        "e": (182, 255, 220, 255),
    }
    ng = {"g": (156, 255, 192, 235), "y": (255, 234, 136, 245)}
    stamp_sprite(img, glow, 0, 0, [
        "....dd..",
        "...dml..",
        "..dmml..",
        ".dmmmd..",
        ".dmmmd..",
        "..bmd...",
        ".bd.....",
        "........",
    ], [
        "........",
        ".....g..",
        "........",
        "........",
        "........",
        "........",
        "........",
        "........",
    ], nc, ng)
    stamp_sprite(img, glow, 1, 0, [
        "...pp...",
        "..pwwp..",
        ".ppyypp.",
        "pwwyywwp",
        ".ppyypp.",
        "..pwwp..",
        "...pp...",
        "........",
    ], [
        "........",
        "........",
        "...yy...",
        "...yy...",
        "........",
        "........",
        "........",
        "........",
    ], nc, ng)
    stamp_sprite(img, glow, 2, 0, [
        ".dl..ld.",
        "dmmddmmd",
        ".dmbmmd.",
        "...bb...",
        "...bb...",
        "..bmmb..",
        "...bb...",
        "........",
    ], [
        "..g..g..",
        "........",
        "........",
        "........",
        "........",
        "........",
        "........",
        "........",
    ], nc, ng)
    stamp_sprite(img, glow, 3, 0, [
        "........",
        "...mm...",
        "..meem..",
        "..meem..",
        "..mllm..",
        "...mm...",
        "........",
        "........",
    ], [
        "........",
        "........",
        "...gg...",
        "........",
        "........",
        "........",
        "........",
        "........",
    ], nc, ng)

    # Row 1: SPACE (glass shard, rift, broken arc, star cross)
    sc = {
        "d": (26, 36, 98, 255),
        "m": (66, 122, 224, 255),
        "l": (146, 224, 255, 255),
        "w": (244, 252, 255, 255),
        "v": (104, 78, 212, 255),
        "k": (8, 6, 18, 255),
    }
    sg = {"g": (152, 226, 255, 245), "w": (232, 250, 255, 255)}
    stamp_sprite(img, glow, 0, 1, [
        "....lw..",
        "...lml..",
        "..dmm...",
        "..dmmd..",
        ".dmmmd..",
        ".dmd....",
        "..d.....",
        "........",
    ], [
        ".....w..",
        "........",
        "........",
        "........",
        "........",
        "........",
        "........",
        "........",
    ], sc, sg)
    stamp_sprite(img, glow, 1, 1, [
        "...vl...",
        "..vkvl..",
        "..vkvl..",
        ".vkwwv..",
        "..vkvl..",
        "..vkv...",
        "...vl...",
        "........",
    ], [
        "....g...",
        "........",
        "........",
        "...ww...",
        "........",
        "........",
        "....g...",
        "........",
    ], sc, sg)
    stamp_sprite(img, glow, 2, 1, [
        "..dlll..",
        ".dl..w..",
        "dm......",
        "dm......",
        ".dm.....",
        "..dlw...",
        "........",
        "........",
    ], [
        "........",
        ".....g..",
        "........",
        "........",
        "........",
        "....g...",
        "........",
        "........",
    ], sc, sg)
    stamp_sprite(img, glow, 3, 1, [
        "...w....",
        "...l....",
        "..dmd...",
        "wlmmmlw.",
        "..dmd...",
        "...l....",
        "...w....",
        "........",
    ], [
        "...g....",
        "........",
        "........",
        "...w....",
        "........",
        "........",
        "...g....",
        "........",
    ], sc, sg)

    # Row 2: ORDER (platinum cross, diamond, feather, four-point star)
    oc = {
        "d": (146, 128, 88, 255),
        "g": (232, 188, 84, 255),
        "p": (212, 212, 216, 255),
        "w": (255, 252, 240, 255),
        "k": (118, 120, 130, 255),
    }
    og = {"y": (255, 238, 168, 245), "w": (255, 254, 236, 255)}
    stamp_sprite(img, glow, 0, 2, [
        "...pg...",
        "...pg...",
        "..kppk..",
        "gpwwwwpg",
        "..kppk..",
        "...pg...",
        "...pg...",
        "........",
    ], [
        "........",
        "........",
        "........",
        "...ww...",
        "........",
        "........",
        "........",
        "........",
    ], oc, og)
    stamp_sprite(img, glow, 1, 2, [
        "...g....",
        "..pwp...",
        ".pwgwp..",
        "..pwp...",
        "...g....",
        "........",
        "........",
        "........",
    ], [
        "........",
        "........",
        "...y....",
        "........",
        "........",
        "........",
        "........",
        "........",
    ], oc, og)
    stamp_sprite(img, glow, 2, 2, [
        "....ww..",
        "...wpw..",
        "..kppw..",
        "..gpp...",
        ".gpk....",
        ".gd.....",
        "d.......",
        "........",
    ], [
        ".....y..",
        "........",
        "........",
        "........",
        "........",
        "........",
        "........",
        "........",
    ], oc, og)
    stamp_sprite(img, glow, 3, 2, [
        "...w....",
        "...p....",
        ".g.g.g..",
        "wpgwgp..",
        ".g.g.g..",
        "...p....",
        "...w....",
        "........",
    ], [
        "........",
        "........",
        "........",
        "...w....",
        "........",
        "........",
        "........",
        "........",
    ], oc, og)

    # Row 3: CHAOS (dark-violet smoke shard, crimson fragment, small eye, small fang)
    cc = {
        "k": (18, 8, 30, 255),
        "v": (56, 20, 84, 255),
        "p": (108, 42, 134, 255),
        "r": (196, 24, 62, 255),
        "h": (255, 92, 122, 255),
        "b": (236, 224, 214, 255),
        "d": (144, 126, 128, 255),
        "y": (255, 232, 152, 255),
    }
    cg = {"r": (255, 58, 92, 245), "y": (255, 226, 146, 255)}
    stamp_sprite(img, glow, 0, 3, [
        "..kk.k..",
        ".kvvk...",
        "kvppvk..",
        "kvvvpk..",
        ".kvvkk..",
        "..kvk...",
        "........",
        "........",
    ], [
        "........",
        "........",
        "........",
        "........",
        "........",
        "........",
        "........",
        "........",
    ], cc, cg)
    stamp_sprite(img, glow, 1, 3, [
        "....hh..",
        "...rrh..",
        "..krr...",
        "..krrk..",
        ".krrk...",
        ".kk.....",
        "........",
        "........",
    ], [
        ".....r..",
        "........",
        "........",
        "........",
        "........",
        "........",
        "........",
        "........",
    ], cc, cg)
    stamp_sprite(img, glow, 2, 3, [
        "........",
        "..kkkk..",
        ".kvrvyk.",
        "kvryyrvk",
        ".kvrvyk.",
        "..kkkk..",
        "........",
        "........",
    ], [
        "........",
        "........",
        "....y...",
        "...yy...",
        "........",
        "........",
        "........",
        "........",
    ], cc, cg)
    stamp_sprite(img, glow, 3, 3, [
        "..ddbb..",
        "..dbbb..",
        "...dbb..",
        "...drb..",
        "....hr..",
        "....h...",
        "........",
        "........",
    ], [
        "........",
        "........",
        "........",
        "........",
        "....r...",
        "........",
        "........",
        "........",
    ], cc, cg)

    img.save(AURA_OUT)
    glow.save(AURA_GLOW_OUT)
    print(f"Wrote aura atlas {AURA_OUT.name} & {AURA_GLOW_OUT.name} (64x64)")


def build_crest_png() -> None:
    """Crisp pixel-art faceted diamond crest (no soft radial blur)."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    cx, cy = 7.5, 7.5
    for y in range(16):
        for x in range(16):
            d = abs(x - cx) + abs(y - cy)
            if d <= 7.0:
                if d >= 6.0:
                    px[x, y] = (176, 160, 128, 255)
                elif d >= 4.5:
                    px[x, y] = (232, 224, 206, 255)
                elif d >= 2.5:
                    px[x, y] = (212, 218, 232, 255) if x + y < 15 else (182, 186, 206, 255)
                else:
                    px[x, y] = (255, 255, 252, 255)
    img.save(CREST_OUT)
    print(f"Wrote pixel-art {CREST_OUT.name}")


# ===========================================================================
# 1D. 10 Crisp Pixel-Art 32x32 Item Icons (discrete palettes, sharp facets)
# ===========================================================================
def add_dark_outline(img: Image.Image, col=(18, 12, 24, 255)) -> Image.Image:
    out = img.copy()
    src = img.load()
    dst = out.load()
    w, h = img.size
    for y in range(h):
        for x in range(w):
            if src[x, y][3] > 20:
                continue
            for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < w and 0 <= ny < h and src[nx, ny][3] > 180:
                    dst[x, y] = col
                    break
    return out


def new_icon() -> Image.Image:
    return Image.new("RGBA", (32, 32), (0, 0, 0, 0))


def px_dot(px, x: int, y: int, col) -> None:
    if 0 <= x < 32 and 0 <= y < 32:
        px[x, y] = col


def draw_sparkle(px, cx: int, cy: int, r: int, core=(255, 255, 246, 255), ray=(200, 242, 255, 255)) -> None:
    px_dot(px, cx, cy, core)
    for d in range(1, r + 1):
        c = ray if d == r else core
        px_dot(px, cx + d, cy, c)
        px_dot(px, cx - d, cy, c)
        px_dot(px, cx, cy + d, c)
        px_dot(px, cx, cy - d, c)


def dither_pick(x: int, y: int, t: float, pal: list[tuple[int, int, int]]) -> tuple[int, int, int]:
    """Stepped pixel-art shading with subtle Bayer 2x2 dither between discrete tones."""
    bayer = ((0, 2), (3, 1))[y & 1][x & 1] * 0.14 - 0.21
    return quantize_step(max(0.0, min(0.999, t + bayer * 0.35)), pal)


def color_tinted_outline(img: Image.Image, bias=(12, 8, 22)) -> Image.Image:
    """Material-aware dark outline: samples adjacent opaque pixel and shifts toward cool dark shadow."""
    out = img.copy()
    src = img.load()
    dst = out.load()
    w, h = img.size
    for y in range(h):
        for x in range(w):
            if src[x, y][3] > 20:
                continue
            r_sum = g_sum = b_sum = n = 0
            for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < w and 0 <= ny < h and src[nx, ny][3] > 180:
                    c = src[nx, ny]
                    r_sum += c[0]
                    g_sum += c[1]
                    b_sum += c[2]
                    n += 1
            if n > 0:
                r = max(10, min(68, int((r_sum / n) * 0.27 + bias[0] * 0.45)))
                g = max(8, min(58, int((g_sum / n) * 0.24 + bias[1] * 0.45)))
                b = max(14, min(74, int((b_sum / n) * 0.28 + bias[2] * 0.55)))
                dst[x, y] = (r, g, b, 255)
    return out


def make_icon_from_rows(
    rows: list[str],
    palette: dict[str, tuple[int, int, int, int]],
    outline_bias=(12, 8, 22),
) -> Image.Image:
    assert len(rows) == 32, f"Expected 32 rows, got {len(rows)}"
    im = new_icon()
    px = im.load()
    for y, row in enumerate(rows):
        assert len(row) == 32, f"Row {y} expected 32 chars, got {len(row)}"
        for x, ch in enumerate(row):
            if ch != ".":
                px[x, y] = palette[ch]
    return color_tinted_outline(im, outline_bias)


def make_icon_renewal_dew() -> Image.Image:
    """再誕の露: Crystal teardrop phial in silver/gold filigree cradle, sprout stopper, swirling emerald-aqua dew."""
    pal = {
        "G": (255, 248, 186, 255), "g": (240, 198, 86, 255), "o": (192, 134, 42, 255), "O": (126, 78, 24, 255),
        "S": (246, 252, 255, 255), "s": (184, 206, 228, 255), "c": (118, 148, 184, 255), "C": (68, 92, 128, 255),
        "w": (236, 255, 254, 255), "a": (146, 244, 232, 255), "b": (76, 178, 204, 255), "B": (34, 104, 138, 255),
        "e": (152, 255, 202, 255), "m": (58, 214, 166, 255), "t": (22, 144, 128, 255), "T": (12, 82, 92, 255),
        "l": (128, 238, 122, 255), "L": (42, 148, 68, 255),
    }
    rows = [
        "................................",
        "................................",
        "..............l..l..............",
        ".............lL..Ll.............",
        "..............lGGg..............",
        ".............GgogoO.............",
        ".............gGggoO.............",
        "..............SscC..............",
        ".............SwabbB.............",
        "............gGgogoOG............",
        "............sSabbBCs............",
        "............SswabbCc............",
        "...........oGgogggoOo...........",
        "...........lL.SsbC.Ll...........",
        "..........SwawmmmewacC..........",
        ".........SwaeemGmemmmbC.........",
        "........SwamemmmemttmmbC........",
        ".......SwSmeeGmmttttmmtbC.......",
        ".......SwaemmttmmGttmttBC.......",
        ".......SSamttmttmmttttTBc.......",
        ".......SSmmttmttttmttTTBc.......",
        ".......CSmttGttmtttTTTBBc.......",
        ".......cCStttmttTtTTTBBcc.......",
        "........SctmttTTTTTTBBcc........",
        "........oGctTTTTTTTBBcGo........",
        ".........OgscCTTTTBBcsO.........",
        "..........OgGscCCcsGgO..........",
        "...........OoGgssggOo...........",
        ".............OoggoO.............",
        "................................",
        "................................",
        "................................",
    ]
    # Add sparkle accent top-right
    im = make_icon_from_rows(rows, pal, (10, 18, 32))
    px = im.load()
    draw_sparkle(px, 24, 9, 2, (255, 255, 244, 255), (126, 255, 224, 255))
    # Subtle side filigree ribs curving up the lower bottle
    for x, y, c in (
        (6, 18, pal["g"]), (6, 19, pal["o"]), (6, 20, pal["o"]), (7, 21, pal["O"]),
        (25, 18, pal["G"]), (25, 19, pal["g"]), (25, 20, pal["o"]), (24, 21, pal["O"]),
        (9, 16, pal["w"]), (8, 18, pal["w"]), (8, 19, pal["w"]), (8, 20, pal["w"]), (9, 22, pal["a"]),
        (22, 13, pal["l"]), (23, 12, pal["e"]),
    ):
        px[x, y] = c
    return im


def make_icon_bloom_return() -> Image.Image:
    """再花の雫: Layered crimson-blush multi-petal blossom, golden dew pearl, thorny emerald calyx & hanging cyan drop."""
    pal = {
        "P": (255, 214, 226, 255), "p": (246, 126, 158, 255), "r": (204, 48, 88, 255),
        "R": (136, 18, 52, 255), "W": (78, 10, 34, 255),
        "Y": (255, 252, 220, 255), "y": (255, 224, 98, 255), "o": (222, 156, 36, 255), "O": (152, 86, 22, 255),
        "L": (156, 244, 138, 255), "l": (76, 196, 88, 255), "g": (36, 136, 56, 255), "G": (18, 76, 38, 255),
        "d": (232, 255, 255, 255), "a": (106, 228, 232, 255), "b": (36, 138, 168, 255),
        "t": (162, 34, 58, 255), "T": (96, 16, 36, 255),
    }
    rows = [
        "................................",
        "................................",
        "..............PPpp..............",
        ".............PpprrR.............",
        "............PPprrrRW............",
        "............ppprRrRW............",
        ".....PPpp...pprRYrrR...ppRR.....",
        "....PpprrR..RrRryorW..rprrRW....",
        "....ppprrrRRWPrryoRWRrrprRRW....",
        "....PprprrRrRppYyoppRrRrRRRW....",
        ".....prrprRppPYYyyOppRrRRRR.....",
        "......RRrRrpPYyyyoopRRrRRW......",
        ".......WWWRpppyyooopRWWWW.......",
        "........pPprppyyooRrprrR........",
        ".......PpprRrrROORrrRrrRW.......",
        "......pprrrRWpprrRpRWrrrRW......",
        "......prrRRRW.RrrRW.WRRRWW......",
        ".......RRWWW..gLlGG..WWGW.......",
        ".....Lllg....GglgGG....gllL.....",
        "....LllggG..GgGlggGG..GggllG....",
        "...lggGG.GggGGggGgGGggG.GGggd...",
        "..LggG....GGggGGggGGG....daab...",
        ".............tTglG........ab....",
        "..............GgLG..............",
        "..............gglTt.............",
        "..............GglG..............",
        "..............tTgG..............",
        "..............GgLG..............",
        "..............GGgG..............",
        "...............GG...............",
        "................................",
        "................................",
    ]
    im = make_icon_from_rows(rows, pal, (20, 8, 20))
    px = im.load()
    # Accent thorns + crisp pearl specular + sparkle
    px_dot(px, 13, 22, pal["t"])
    px_dot(px, 17, 24, pal["t"])
    px_dot(px, 18, 24, pal["T"])
    px_dot(px, 14, 10, pal["Y"])
    px_dot(px, 15, 10, pal["Y"])
    draw_sparkle(px, 26, 7, 2, (255, 255, 242, 255), (255, 206, 108, 255))
    return im


def make_icon_geode_return() -> Image.Image:
    """脈動する晶核: Split basalt geode shell cradling radiating multi-faceted amethyst crystals & cyan edge glints."""
    pal = {
        "k": (26, 22, 38, 255), "s": (54, 48, 72, 255), "S": (86, 80, 112, 255), "h": (124, 116, 150, 255),
        "D": (34, 10, 56, 255), "v": (78, 22, 128, 255), "p": (132, 42, 206, 255), "m": (196, 88, 248, 255),
        "l": (236, 168, 255, 255), "w": (255, 242, 255, 255),
        "c": (152, 232, 255, 255), "C": (72, 162, 232, 255),
    }
    rows = [
        "................................",
        "................................",
        "................................",
        "......cw.......cw.......wc......",
        ".....clm.......clm.....mlc......",
        ".....cmlp.Sss.clmp.ssS.pmlc.....",
        "......clmShSs.clmp.sShSmlc......",
        "......clmSsDv.cmmp.vDsSmlc......",
        ".....ShSsDvl..cmmp..lvDsShs.....",
        "....ShSkDvmpl.cmpv.lpmvDsShk....",
        "...ShSkDvmmpl.cmvv.lmmvDskShk...",
        "...hSkDDvmmpvvcvvvvpmmvDDskhk...",
        "...SkkDvvmppvvcmmpvvpmvvDDkkS...",
        "..ShkDDvvmppvcmwmlpvppvvDDksSs..",
        "..hskDcvvvpvcmlmpvppvvvcDkksSs..",
        "..hskDDclmmvlmmmpvpmmlcDDkksSs..",
        "..skkDDvplmpplmpvvpmmpvDDkkssS..",
        "..skkDDDvpmppvpmvvpppvDDDkksss..",
        "...skkDDvvpmvvpvvvmvvvDDkksss...",
        "...skkDDDvvmvvDDDvvmvDDDkkssS...",
        "....skkDDmDvDDDDDDDDmDDkksss....",
        ".....skkDDDmDDDDDDmDDDkksss.....",
        "......skkkDDDmmDDmDDkkksss......",
        ".......skkkDDvDDDDDkkksss.......",
        "........skkkkDDDDkkkksss........",
        ".........sskkkkkkkkksss.........",
        "...........ssssksssss...........",
        "..............ssss..............",
        "................................",
        "................................",
        "................................",
        "................................",
    ]
    im = make_icon_from_rows(rows, pal, (14, 10, 26))
    px = im.load()
    for x, y, c in (
        (6, 12, pal["m"]), (5, 13, pal["l"]), (4, 13, pal["c"]),
        (25, 17, pal["m"]), (26, 18, pal["p"]), (24, 20, pal["l"]),
        (10, 23, pal["p"]), (11, 22, pal["m"]), (21, 22, pal["p"]),
        (16, 4, pal["w"]), (15, 5, pal["w"]), (14, 12, pal["c"]),
    ):
        px[x, y] = c
    draw_sparkle(px, 16, 8, 2, (255, 255, 255, 255), (156, 232, 255, 255))
    return im


def make_icon_heaven_return() -> Image.Image:
    """天秤の召集印: Layered ivory-platinum angel wings cradling antique-gold scales & faceted sapphire heart."""
    pal = {
        "W": (255, 254, 244, 255), "i": (236, 234, 224, 255), "s": (188, 198, 220, 255), "S": (128, 142, 172, 255),
        "Y": (255, 246, 188, 255), "g": (244, 202, 88, 255), "o": (192, 134, 34, 255), "O": (126, 80, 20, 255),
        "b": (176, 236, 255, 255), "c": (68, 146, 244, 255), "B": (24, 72, 176, 255), "N": (14, 38, 108, 255),
        "q": (255, 255, 255, 255),
    }
    rows = [
        "................................",
        "...............qq...............",
        "..............qYYq..............",
        "...............Yg...............",
        "...............go...............",
        "....gY.........gO.........Yg....",
        "...gWWg........go........gWWg...",
        "..gWWig..gYYYYgYYgYYYYg..giWWg..",
        ".gWWissg.oOOOggYYggOOOo.gssiiWg.",
        ".gWiissg..g...gbbg...g..gssiiWg.",
        ".WWiisSg..o..gbbcbN..o..gSssiiW.",
        ".WiissSg..g.gqbccBBN.g..gSssiiW.",
        "..WissSS..o.gbccBBNg.o..SSssiW..",
        "..issSS...g..gBBNNg..g...SSssi..",
        "...isSS..ggg..gYYg..ggg..SSsi...",
        "...sSS..gYYgo..go..ogYYg..SSs...",
        "....SS..oOOOo..gO..oOOOo..SS....",
        "....S..........go..........S....",
        "...............gO...............",
        "...............go...............",
        "...............gO...............",
        "...............go...............",
        "............gYYgYgYYg...........",
        "...........gYYYYYYYYYg..........",
        "..........gOoooYYoooOg..........",
        "...........OOOOooOOOO...........",
        "................................",
        "................................",
        "................................",
        "................................",
        "................................",
        "................................",
    ]
    im = make_icon_from_rows(rows, pal, (18, 14, 28))
    px = im.load()
    # Extra feather tip sculpting + glowing jewel center
    for x, y, c in (
        (3, 14, pal["W"]), (4, 15, pal["i"]), (28, 14, pal["W"]), (27, 15, pal["i"]),
        (2, 11, pal["i"]), (29, 11, pal["i"]), (15, 11, pal["q"]), (15, 12, pal["b"]),
        (16, 12, pal["c"]), (10, 14, pal["q"]), (21, 14, pal["q"]),
    ):
        px[x, y] = c
    draw_sparkle(px, 15, 2, 2, (255, 255, 248, 255), (255, 224, 126, 255))
    return im


def make_icon_astral_return() -> Image.Image:
    """星蝕の欠片: Jagged indigo starstone framing black-hole eclipse, accretion ring & 4 colored orbiting planets."""
    pal = {
        "n": (12, 10, 30, 255), "d": (24, 26, 68, 255), "m": (48, 58, 134, 255), "l": (96, 120, 218, 255), "h": (162, 194, 252, 255),
        "k": (4, 3, 10, 255), "v": (108, 66, 228, 255), "p": (176, 124, 255, 255),
        "c": (168, 236, 255, 255), "w": (255, 255, 255, 255),
        "R": (255, 92, 102, 255), "r": (172, 28, 56, 255),
        "G": (255, 224, 112, 255), "g": (204, 134, 32, 255),
        "A": (96, 248, 212, 255), "a": (24, 152, 156, 255),
        "P": (244, 142, 255, 255),
    }
    rows = [
        "................................",
        "................................",
        "..............hlm...............",
        ".............hlmmd..............",
        "............hlmmmdd.............",
        "........w..hlmmwmmdd..RG........",
        "...........lmmnnnmmdd.rG........",
        ".......hl.lmmnnnnnmmdd..........",
        "......hlmmmnnnpcpnnnmdm.........",
        ".....hlmmmnnnpcwcpmnndm.c.......",
        ".....hlmmnnnppkkpppnmdmcw.......",
        "....hlmmnnnpvkkkkkvpnmmcw.......",
        "....hlmmnnnpkkkkkkkpnmmmc.......",
        "....lmmnnnppkkkkkkkpmnmdh.......",
        "...lmmmnnccckkkkkkkppnmmd.......",
        "..cclmmnncwckkkkkkkpcnmmmd......",
        "...llmmnnnppkkkkkkkcccnnmd..Aa..",
        "....lmmnnnppvkkkkkvpcwnnmdd.aa..",
        "....dmmnnnnppvkkkvppnmmdd.......",
        ".....dmmnnnnpppppppnmmdd........",
        ".....dmmnnnnnnvvvnnnmdm.........",
        "......dmmwnnnnnnnnnmdd..........",
        "...PP..dmmnnnnnnnmmdd...........",
        "...Pp...dmmdmmwmmdd.............",
        ".........dmmdmmmd...............",
        "..........dddmmdd...............",
        "...........ddmdd................",
        "............ddd.................",
        "................................",
        "................................",
        "................................",
        "................................",
    ]
    im = make_icon_from_rows(rows, pal, (10, 8, 24))
    px = im.load()
    # Clean diagonal accretion streak & 4-planet Tzitzimitl lore accents
    for x, y, c in (
        (6, 17, pal["c"]), (7, 16, pal["w"]), (8, 16, pal["c"]),
        (22, 11, pal["c"]), (23, 10, pal["w"]), (24, 10, pal["c"]),
        (21, 5, pal["R"]), (22, 5, pal["R"]), (21, 6, pal["r"]),  # Red planet
        (27, 15, pal["A"]), (28, 15, pal["a"]),                   # Cyan/emerald planet
        (5, 8, pal["G"]), (6, 8, pal["g"]),                       # Gold planet
        (4, 22, pal["P"]), (5, 22, pal["v"]),                     # Violet planet
    ):
        px[x, y] = c
    draw_sparkle(px, 24, 9, 2, (255, 255, 255, 255), (156, 232, 255, 255))
    return im


def make_icon_shrine_return() -> Image.Image:
    """再封の御札: Slightly curled washi talisman, vermilion torii-fox calligraphy, mizuhiki cord, gold suzu bell & dual foxfire."""
    pal = {
        "W": (255, 246, 220, 255), "i": (240, 222, 182, 255), "s": (208, 184, 138, 255), "S": (166, 138, 96, 255),
        "R": (255, 92, 68, 255), "r": (208, 28, 36, 255), "d": (142, 18, 26, 255),
        "w": (252, 248, 240, 255),
        "Y": (255, 242, 158, 255), "g": (236, 182, 62, 255), "o": (162, 104, 24, 255),
        "c": (232, 255, 252, 255), "a": (86, 236, 222, 255), "t": (24, 148, 152, 255),
        "f": (255, 178, 92, 255),
    }
    rows = [
        "................................",
        "................................",
        "................................",
        "..........dddrrrddd.............",
        ".........dRWWiiiWWrd............",
        "........wrrwrYgYwrrw............",
        ".......wrrwrgYggYrwwrw..........",
        "......w.dWWigoogoiWWd.w.........",
        "........dWWiWWiiWWiWd...........",
        "........dWiRRRRRRRiiS...........",
        "........dWirrrrrrriis...........",
        "........dWiWWrRrWWiis...........",
        "...c....dWirrRRRrriis...........",
        "..aca...dWiWWrrRWWiis...........",
        "..ata...dWiWrWrrWrWis.....f.....",
        "...t....dWirrWrrWrRis....fRf....",
        "........dWiWWrrRWWiis...fRrf....",
        "........dWirWrrrWrRis....rr.....",
        "........dWirrrWrrrRis....d......",
        "........dWiWWrrrWWiis...........",
        "........dWirrrrrrriis...........",
        "........dWiWWWrrWWiiS...........",
        "........dWWiiWWWWiiSS...........",
        "........dSWiiiiiiiSSS...........",
        ".........dSSsiiiSSSs............",
        "..........ddSSSSSSd.............",
        "...........dddrrdd..............",
        "................................",
        "................................",
        "................................",
        "................................",
        "................................",
    ]
    im = make_icon_from_rows(rows, pal, (26, 12, 14))
    px = im.load()
    # Decorative cord loops, tiny vermilion seal stamp & foxfire sparks
    for x, y, c in (
        (6, 5, pal["r"]), (5, 6, pal["w"]), (22, 5, pal["r"]), (23, 6, pal["w"]),
        (14, 5, pal["Y"]), (15, 5, pal["g"]), (14, 6, pal["g"]), (15, 6, pal["o"]),
        (12, 22, pal["r"]), (12, 23, pal["d"]), (13, 22, pal["R"]),
        (4, 11, pal["c"]), (26, 14, pal["Y"]),
    ):
        px[x, y] = c
    return im


def make_icon_forge_return_one() -> Image.Image:
    """一の炉の火種 (溶岩獣): Symmetrical basalt dragon-beast horned skull crest w/ curved ivory horns, magma eyes & flame spines."""
    pal = {
        "Y": (255, 250, 186, 255), "f": (255, 192, 58, 255), "o": (236, 94, 24, 255), "r": (166, 32, 16, 255),
        "b": (244, 232, 204, 255), "B": (196, 168, 132, 255), "n": (132, 98, 72, 255),
        "s": (106, 92, 96, 255), "k": (62, 52, 60, 255), "d": (36, 28, 38, 255),
        "D": (20, 16, 24, 255),
    }
    skull_rows = [
        "................................",
        "................................",
        "...............YY...............",
        "..............YfYo..............",
        "...bb.........Yfoo.........bb...",
        "..bbBn..Y....ofoor....Y..nBbb...",
        "..bBBn.Yf...rksskr...fY.nBBb...",
        "..nBBn.of..rksssskr..fo.nBBn...",
        "...nBBnrkskskskkskskskrBBn...",
        "....nBBkssdkdssssdkdsskBBn...",
        ".....nBssdkkskkkskkdssBn.....",
        ".....ksskdkkskkkskkdkkssk...",
        "....kssskkksksssskskkksssk..",
        "....ksskddkfYokkYoYfdkkssk..",
        "....ksskddkYYokkYookddkssk..",
        "....kssdddkfoDkkDofkdddssk..",
        ".....kssddksdkkkkdskddssk...",
        ".....ksskkdkksffskkdkkssk...",
        "......kskdkkooffookdkskk....",
        "......kskdbkbffffbkbdksk....",
        ".......dkdbboorrroobbdsk....",
        ".......dkkdbbrYYrbbdkkd.....",
        "........ddkdbroorbdskd......",
        ".........ddkdrffrdkdd.......",
        "..........ddkkoookdd........",
        "...........dddrrddd.........",
        "................................",
        "................................",
        "................................",
        "................................",
        "................................",
        "................................",
    ]
    # Center-mirror clean left half onto right half for razor-sharp symmetry on the dragon skull
    half_rows = [
        "................................",
        "................................",
        "...............Y",
        "..............Yf",
        "...bb.........Yf",
        "..bbBn..Y....ofo",
        "..bBBn.Yf...rkss",
        "..nBBn.of..rksss",
        "...nBBnrkskskskk",
        "....nBBkssdkdsss",
        ".....nBssdkkskkk",
        ".....ksskdkkskkk",
        "....kssskkksksss",
        "....ksskddkYffok",
        "....ksskddkYYoDk",
        "....kssdddkroDkk",
        ".....kssddksdkkk",
        ".....ksskkdkksfo",
        "......kskdkkooff",
        "......kskdbkbfff",
        ".......dkdbboorr",
        ".......dkkdbbrYY",
        "........ddkdbroo",
        ".........ddkdrff",
        "..........ddkkoo",
        "...........dddrr",
        "................................",
        "................................",
        "................................",
        "................................",
        "................................",
        "................................",
    ]
    im = new_icon()
    px = im.load()
    for y in range(32):
        h = half_rows[y]
        if len(h) == 32:
            full = h
        else:
            full = h.ljust(16, ".")[:16] + h.ljust(16, ".")[:16][::-1]
        for x, ch in enumerate(full):
            if ch != ".":
                px[x, y] = pal[ch]
    # Crisp bright flame highlight on left/right spines, fangs & molten eyes
    for x, y, c in (
        (11, 13, pal["Y"]), (12, 13, pal["f"]), (19, 13, pal["f"]), (20, 13, pal["Y"]),
        (12, 14, pal["o"]), (19, 14, pal["o"]),
        (10, 18, pal["b"]), (11, 19, pal["b"]), (21, 18, pal["b"]), (20, 19, pal["b"]),
        (13, 19, pal["Y"]), (18, 19, pal["Y"]),
        (15, 20, pal["Y"]), (16, 20, pal["f"]),
    ):
        px[x, y] = c
    return color_tinted_outline(im, (24, 10, 10))


def make_icon_forge_return_two() -> Image.Image:
    """二の炉の火種 (古代の鍛冶師の霊): Bold diagonal forged-steel warhammer w/ cyan soul core, leather handle & gilded rune halo."""
    pal = {
        "W": (244, 255, 255, 255), "c": (132, 242, 255, 255), "a": (44, 176, 214, 255), "A": (18, 104, 148, 255),
        "S": (208, 224, 244, 255), "s": (134, 152, 182, 255), "k": (72, 84, 108, 255), "K": (38, 44, 62, 255),
        "Y": (255, 240, 158, 255), "g": (232, 182, 72, 255), "o": (164, 114, 34, 255),
        "l": (146, 92, 58, 255), "L": (86, 48, 30, 255),
    }
    im = new_icon()
    px = im.load()
    # Segmented antique-gold rune halo orbiting behind the warhammer
    for deg in range(0, 360, 7):
        if deg % 90 in (77, 84):
            continue
        rad = math.radians(deg)
        hx = int(round(16.0 + math.cos(rad) * 10.6))
        hy = int(round(14.5 + math.sin(rad) * 10.6))
        if 0 <= hx < 32 and 0 <= hy < 32:
            c = pal["Y"] if deg % 49 == 0 else (pal["g"] if math.sin(rad) < 0.35 else pal["o"])
            px[hx, hy] = c
    # Ghostly cyan spirit fire trailing off the upper-left hammer head
    for y in range(4, 15):
        for x in range(16, 28):
            dx = (x - 21.5) / 5.0
            dy = (y - 9.5) / 5.0
            if dx * dx + dy * dy <= 1.0 and hash2(x, y, 27) > 0.3:
                d = math.hypot(dx, dy)
                px[x, y] = pal["W" if d < 0.28 else ("c" if d < 0.56 else ("a" if d < 0.82 else "A"))]
    # Bold diagonal warhammer haft running cleanly from bottom-left (6,26) up to hammer head (17,15)
    for t in np.linspace(0.0, 15.5, 42):
        cx = 17.5 - t * 0.72
        cy = 14.5 + t * 0.72
        for w in (-1.1, 0.0, 1.1):
            xx = int(round(cx + w * 0.70))
            yy = int(round(cy + w * 0.70))
            if 0 <= xx < 32 and 0 <= yy < 32:
                if t > 13.6:
                    px[xx, yy] = pal["Y" if w < 0 else ("g" if w == 0 else "o")]  # bold gold pommel
                elif int(round(t)) % 3 == 0:
                    px[xx, yy] = pal["l" if w <= 0 else "L"]  # leather grip wrap
                else:
                    px[xx, yy] = pal["s" if w < 0 else ("k" if w == 0 else "K")]
    # Heavy forged-steel sledgehammer head sitting diagonally at upper-center-left
    for u in np.linspace(-7.4, 7.4, 34):
        for v in np.linspace(-3.6, 3.6, 18):
            xx = int(round(14.5 + u * 0.70 + v * 0.70))
            yy = int(round(11.5 - u * 0.70 + v * 0.70))
            if 0 <= xx < 32 and 0 <= yy < 32:
                if abs(u) > 5.8:
                    c = pal["Y" if v < -0.5 else ("g" if v < 1.2 else "o")]  # brass striking collar
                elif abs(u) < 2.2 and abs(v) < 2.0:
                    c = pal["W" if (abs(u) < 0.95 and abs(v) < 0.95) else "c"]  # cyan soul core
                elif v < -1.7:
                    c = pal["S"]
                elif v < 0.5:
                    c = pal["s"]
                elif v < 2.1:
                    c = pal["k"]
                else:
                    c = pal["K"]
                px[xx, yy] = c
    draw_sparkle(px, 23, 6, 2, pal["W"], pal["c"])
    px_dot(px, 14, 11, pal["W"])
    return color_tinted_outline(im, (10, 18, 30))


def make_icon_furnace_return() -> Image.Image:
    """炉心の残り火 (炉の心臓): Octagonal riveted blast-furnace iron cage, dual brass gyro rings & crossed floating blades."""
    pal = {
        "W": (255, 254, 226, 255), "Y": (255, 218, 86, 255), "o": (255, 132, 26, 255), "r": (198, 46, 18, 255), "R": (118, 20, 16, 255),
        "i": (112, 118, 134, 255), "I": (62, 66, 78, 255), "d": (32, 32, 42, 255),
        "g": (244, 202, 92, 255), "b": (192, 136, 44, 255), "B": (122, 76, 22, 255),
        "S": (228, 238, 250, 255), "s": (146, 164, 188, 255),
    }
    im = new_icon()
    px = im.load()
    # Two protruding crossed legendary floating blade tips behind cage (signature of Heart of the Furnace!)
    for d in range(-12, 13):
        if abs(d) < 6:
            continue
        # Blade 1 (top-left <-> bottom-right)
        x1, y1 = int(round(15.5 + d)), int(round(15.5 + d))
        px_dot(px, x1, y1, pal["S" if d < 0 else "s"])
        px_dot(px, x1, y1 + 1 if d > 0 else y1 - 1, pal["o"])
        # Blade 2 (top-right <-> bottom-left)
        x2, y2 = int(round(15.5 + d)), int(round(15.5 - d))
        px_dot(px, x2, y2, pal["S" if d > 0 else "s"])
        px_dot(px, x2, y2 - 1 if d > 0 else y2 + 1, pal["o"])
    # Outer brass gyro ring arcs
    for deg in range(0, 360, 6):
        rad = math.radians(deg)
        gx = int(round(15.5 + math.cos(rad) * 11.2))
        gy = int(round(15.5 + math.sin(rad) * 7.6))
        if abs(math.sin(rad)) < 0.72:
            px_dot(px, gx, gy, pal["g" if gy < 16 else "b"])
    # Octagonal riveted blast-furnace iron cage framing white-hot molten core
    for y in range(6, 26):
        for x in range(6, 26):
            dx, dy = abs(x - 15.5), abs(y - 15.5)
            oct_r = max(dx, dy, (dx + dy) * 0.72)
            if oct_r <= 8.8:
                hd = math.hypot(dx, dy)
                if oct_r >= 7.0:
                    c = pal["g" if (x + y) % 4 == 0 else ("i" if y < 14 else ("I" if y < 20 else "d"))]
                elif dx < 1.1 or dy < 1.1:
                    # Heavy vertical & horizontal furnace grate bars
                    c = pal["i" if (x < 16 and y < 16) else "I"]
                elif hd <= 2.3:
                    c = pal["W"]
                elif hd <= 3.8:
                    c = pal["Y"]
                elif hd <= 5.4:
                    c = pal["o"]
                else:
                    c = pal["r" if (x + y) % 2 == 0 else "R"]
                px[x, y] = c
    # Brass corner rivets + central furnace clasp + top/bottom chimneys
    for rx, ry in ((11, 8), (20, 8), (11, 23), (20, 23), (8, 11), (23, 11), (8, 20), (23, 20)):
        px_dot(px, rx, ry, pal["g"])
    px_dot(px, 15, 15, pal["W"])
    px_dot(px, 16, 15, pal["W"])
    px_dot(px, 15, 16, pal["Y"])
    px_dot(px, 16, 16, pal["Y"])
    # Small twin top exhaust studs
    for x in (12, 13, 18, 19):
        px_dot(px, x, 5, pal["I"])
        px_dot(px, x, 4, pal["o"])
    return color_tinted_outline(im, (20, 10, 12))


def make_icon_queens_return() -> Image.Image:
    """女王の帰還: Antique-gold Gothic crown over crimson velvet rose & blood-ruby teardrop brooch framed by bat wings."""
    pal = {
        "W": (255, 240, 244, 255), "p": (255, 122, 148, 255), "r": (218, 34, 68, 255), "R": (146, 14, 42, 255), "d": (78, 8, 28, 255),
        "v": (118, 22, 56, 255), "V": (58, 12, 34, 255), "k": (28, 8, 22, 255),
        "Y": (255, 242, 166, 255), "g": (236, 184, 68, 255), "o": (164, 108, 26, 255),
        "s": (224, 228, 240, 255), "S": (142, 146, 168, 255),
    }
    im = new_icon()
    px = im.load()
    # Gothic spread velvet bat wings with bone-gold leading ribs & scalloped tips
    for sd in (-1, 1):
        for lx in range(4, 15):
            top = int(round(9.0 + (lx - 4) * 0.22 - (0.6 if lx in (9, 10) else 0.0)))
            bot = int(round(23.5 - (lx - 4) * 0.55 - 2.2 * abs(math.sin((lx - 4) * 0.78))))
            for y in range(top, bot + 1):
                x = int(round(15.5 + sd * lx))
                if 0 <= x < 32 and 0 <= y < 32:
                    if y == top:
                        c = pal["g" if lx % 2 == 0 else "Y"]
                    elif y == top + 1:
                        c = pal["o"]
                    elif lx in (7, 11) and y < bot - 1:
                        c = pal["v"]  # subtle wing bone rib
                    elif y > bot - 2:
                        c = pal["k"]
                    else:
                        c = pal["R" if y < top + 5 else "V"]
                    px[x, y] = c
    # Antique-gold 5-point Gothic crown atop crest
    for x in range(11, 21):
        px_dot(px, x, 8, pal["g" if x % 2 == 0 else "o"])
        px_dot(px, x, 9, pal["o"])
    for cx, h in ((11, 3), (13, 2), (15, 4), (16, 4), (18, 2), (20, 3)):
        for dy in range(1, h + 1):
            px_dot(px, cx, 8 - dy, pal["Y" if dy == h else "g"])
    px_dot(px, 15, 4, pal["p"])
    px_dot(px, 16, 4, pal["r"])
    # Crimson velvet rose nestled beneath crown
    for y in range(10, 18):
        for x in range(11, 21):
            dx, dy = (x - 15.5) / 4.4, (y - 13.8) / 3.8
            d = math.hypot(dx, dy)
            if d <= 1.0:
                if d < 0.34:
                    c = pal["d"]
                elif d < 0.62:
                    c = pal["r" if (x + y) % 2 == 0 else "R"]
                elif d < 0.85:
                    c = pal["p" if dy < 0 else "r"]
                else:
                    c = pal["R" if dy > 0 else "r"]
                px[x, y] = c
    # Silver filigree clasp framing blood-ruby teardrop pendant
    for y in range(17, 27):
        t = (y - 17) / 9.0
        hw = 1.4 + 3.2 * math.sin(min(1.0, t) * math.pi * 0.92)
        for x in range(11, 21):
            dx = x - 15.5
            if abs(dx) <= hw:
                if abs(dx) >= hw - 0.95 or y == 26:
                    px_dot(px, x, y, pal["s" if dx < 0 else "S"])
                elif dx < -0.5 and y in (20, 21):
                    px_dot(px, x, y, pal["W"])
                elif math.hypot(dx + 0.5, y - 20.5) < 2.2:
                    px_dot(px, x, y, pal["p"])
                elif y < 23:
                    px_dot(px, x, y, pal["r"])
                else:
                    px_dot(px, x, y, pal["R"])
    px_dot(px, 15, 27, pal["s"])
    px_dot(px, 16, 27, pal["S"])
    draw_sparkle(px, 24, 6, 1, pal["W"], pal["p"])
    return color_tinted_outline(im, (22, 8, 18))


ICON_BUILDERS = [
    ("renewal_dew",      "再誕の露",      "Dew of Renewal",     make_icon_renewal_dew),
    ("bloom_return",     "再花の雫",      "Bloom Again",        make_icon_bloom_return),
    ("geode_return",     "脈動する晶核",  "Pulsing Geode",      make_icon_geode_return),
    ("heaven_return",    "天秤の召集印",  "Seal of Judgment",   make_icon_heaven_return),
    ("astral_return",    "星蝕の欠片",    "Eclipse Shard",      make_icon_astral_return),
    ("shrine_return",    "再封の御札",    "Resealing Talisman", make_icon_shrine_return),
    ("forge_return_one", "一の炉の火種",  "First Forge Ember",  make_icon_forge_return_one),
    ("forge_return_two", "二の炉の火種",  "Second Forge Ember", make_icon_forge_return_two),
    ("furnace_return",   "炉心の残り火",  "Heartfire Ember",    make_icon_furnace_return),
    ("queens_return",    "女王の帰還",    "Queen's Return",     make_icon_queens_return),
]


def build_all_icons() -> list[tuple[str, str, str, Image.Image]]:
    seen_hashes: dict[bytes, str] = {}
    out = []
    for item_id, jp, en, fn in ICON_BUILDERS:
        im = fn()
        assert im.size == (32, 32)
        arr = np.array(im)
        opaque = arr[arr[:, :, 3] > 200][:, :3]
        uniq = len({(int(r), int(g), int(b)) for r, g, b in opaque})
        assert uniq >= 15, f"{item_id} too monochrome ({uniq} opaque colors)"
        h = im.tobytes()
        assert h not in seen_hashes, f"Duplicate icon bytes: {item_id} == {seen_hashes[h]}"
        seen_hashes[h] = item_id
        im.save(ITEM_DIR / f"{item_id}.png")
        out.append((item_id, jp, en, im))
        print(f"  icon {item_id:18s}: {uniq:3d} colors, opaque_px={len(opaque)}")
    return out


# ===========================================================================
# 3. Studio 3D Preview Renderer (All requested states & item views)
# ===========================================================================
def rx_m(rad: float) -> np.ndarray:
    c, s = math.cos(rad), math.sin(rad)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]], dtype=np.float64)


def ry_m(rad: float) -> np.ndarray:
    c, s = math.cos(rad), math.sin(rad)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]], dtype=np.float64)


def rz_m(rad: float) -> np.ndarray:
    c, s = math.cos(rad), math.sin(rad)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]], dtype=np.float64)


def make_box_quads_world(ox, oy, oz, sx, sy, sz, col_rgb):
    x0, x1 = ox, ox + sx
    y0, y1 = oy, oy + sy
    z0, z1 = oz, oz + sz
    rgb = np.array(col_rgb, dtype=np.float64)
    out = []
    for verts, nrm in [
        ([(x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0)], (0, 1, 0)),
        ([(x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1)], (0, -1, 0)),
        ([(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)], (1, 0, 0)),
        ([(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)], (0, 0, -1)),
        ([(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)], (-1, 0, 0)),
        ([(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)], (0, 0, 1)),
    ]:
        out.append((np.array(verts), rgb, np.array(nrm), False, 1.0))
    return out


def make_human_quads(with_ground: bool = True):
    s = 0.9375 / 16.0
    quads = []
    if with_ground:
        for gx in range(-2, 2):
            for gz in range(-2, 2):
                col = (52, 56, 68) if (gx + gz) % 2 == 0 else (44, 48, 58)
                quads += make_box_quads_world(gx * 0.5, -0.06, gz * 0.5, 0.5, 0.06, 0.5, col)
    parts = [
        (-4, 24, -4, 8, 8, 8, (226, 186, 158)),   # head
        (-4, 12, -2, 8, 12, 4, (74, 114, 152)),   # torso
        (-8, 12, -2, 4, 12, 4, (92, 134, 170)),   # right arm
        (4, 12, -2, 4, 12, 4, (92, 134, 170)),    # left arm
        (-4, 0, -2, 4, 12, 4, (56, 62, 98)),      # right leg
        (0, 0, -2, 4, 12, 4, (56, 62, 98)),       # left leg
        (-4.1, 29.8, -4.1, 8.2, 2.4, 8.2, (62, 48, 42)),
        (-2.6, 27.0, -4.15, 1.4, 1.2, 0.2, (36, 48, 72)),
        (1.2, 27.0, -4.15, 1.4, 1.2, 0.2, (36, 48, 72)),
    ]
    for ox, oy, oz, sx, sy, sz, col in parts:
        quads += make_box_quads_world(ox * s, oy * s, oz * s, sx * s, sy * s, sz * s, col)
    return quads


def make_star_spirit_quads():
    """Transformed silhouette stand-in (Solarion star spirit form, hides all evolution visuals)."""
    quads = []
    for gx in range(-2, 2):
        for gz in range(-2, 2):
            col = (44, 46, 64) if (gx + gz) % 2 == 0 else (36, 38, 54)
            quads += make_box_quads_world(gx * 0.5, -0.06, gz * 0.5, 0.5, 0.06, 0.5, col)
    # Floating luminous astral robe/core/crown silhouette
    quads += make_box_quads_world(-0.24, 1.22, -0.24, 0.48, 0.48, 0.48, (218, 232, 255))
    quads += make_box_quads_world(-0.26, 0.52, -0.18, 0.52, 0.68, 0.36, (94, 132, 224))
    quads += make_box_quads_world(-0.32, 0.22, -0.20, 0.64, 0.32, 0.40, (56, 72, 148))
    quads += make_box_quads_world(-0.56, 0.68, -0.12, 0.24, 0.46, 0.24, (144, 194, 255))
    quads += make_box_quads_world(0.32, 0.68, -0.12, 0.24, 0.46, 0.24, (144, 194, 255))
    quads += make_box_quads_world(-0.18, 1.72, -0.18, 0.36, 0.16, 0.36, (255, 228, 132))
    return quads


def collect_group_quads(
    geo: dict[str, Any],
    group_name: str,
    group_scale: float = 1.0,
    group_rot_deg: tuple[float, float, float] = (0.0, 0.0, 0.0),
    group_offset_world: tuple[float, float, float] = (0.0, 0.0, 0.0),
    glow_mult: float = 1.0,
):
    """Exact mirror of EvolutionClient coordinate transforms."""
    g = next(x for x in geo["groups"] if x["name"] == group_name)
    attach = g["attach"]
    s = 0.9375 / 16.0
    # Model-space origin -> player world height
    if group_name in ("SPACE", "SPACE_RIFTS", "SPACE_EXTRA"):
        base_y = 0.98
    elif attach == "feet":
        base_y = 0.0
    else:  # head, body, trail
        base_y = 1.407

    gR = rz_m(math.radians(group_rot_deg[2])) @ ry_m(math.radians(group_rot_deg[1])) @ rx_m(math.radians(group_rot_deg[0]))
    off = np.array(group_offset_world, dtype=np.float64)

    quads = []
    for b in g["boxes"]:
        ox, oy, oz = b["origin"]
        sx, sy, sz = b["size"]
        u, v = b["uv"]
        iw, ih, id_ = int(math.ceil(sx)), int(math.ceil(sy)), int(math.ceil(sz))
        if "rot" in b:
            rx, ry, rz = [math.radians(a) for a in b["rot"]]
            rp = np.array(b["rot_pivot"], dtype=np.float64)
            R = rz_m(rz) @ ry_m(ry) @ rx_m(rx)
        else:
            rp = np.zeros(3)
            R = np.eye(3)

        def tx_pt(p):
            q = R @ (np.array(p, dtype=np.float64) - rp) + rp
            # Mojang (-Y up, -Z front) -> world (+Y up, -Z front)
            wpt = np.array([q[0] * s * group_scale, -q[1] * s * group_scale, q[2] * s * group_scale])
            wpt = gR @ wpt
            return np.array([wpt[0] + off[0], wpt[1] + base_y + off[1], wpt[2] + off[2]])

        def tx_nrm(n):
            q = R @ np.array(n, dtype=np.float64)
            q = gR @ np.array([q[0], -q[1], q[2]])
            ln = np.linalg.norm(q)
            return q / ln if ln > 0 else q

        x0, x1 = ox, ox + sx
        y0, y1 = oy, oy + sy
        z0, z1 = oz, oz + sz
        faces = [
            ([(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)], (u + id_, v, iw, id_), (0, -1, 0)),
            ([(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], (u + id_ + iw, v, iw, id_), (0, 1, 0)),
            ([(x0, y0, z1), (x0, y0, z0), (x0, y1, z0), (x0, y1, z1)], (u, v + id_, id_, ih), (-1, 0, 0)),
            ([(x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0)], (u + id_, v + id_, iw, ih), (0, 0, -1)),
            ([(x1, y0, z0), (x1, y0, z1), (x1, y1, z1), (x1, y1, z0)], (u + id_ + iw, v + id_, id_, ih), (1, 0, 0)),
            ([(x1, y0, z1), (x0, y0, z1), (x0, y1, z1), (x1, y1, z1)], (u + 2 * id_ + iw, v + id_, iw, ih), (0, 0, 1)),
        ]
        for verts, uvr, nrm in faces:
            quads.append((np.array([tx_pt(p) for p in verts]), uvr, tx_nrm(nrm), True, glow_mult))
    return quads


def make_sprite_billboard_list(counts: dict[str, int], visible: bool, transformed: bool, far: bool = False):
    """Build pixel-art aura sprite placements mirroring EvolutionClient.renderPixelAura."""
    if not visible or transformed or not counts:
        return []
    row_map = {"NATURE": 0, "SPACE": 1, "ORDER": 2, "CHAOS": 3}
    items = []
    mixed = len(counts)
    for aff, stack in counts.items():
        row = row_map[aff]
        base_n = 4 if mixed >= 3 else (5 if mixed == 2 else 6)
        n = min(9, base_n + min(3, stack - 1))
        if far:
            n = max(2, (n + 1) // 2)
        for i in range(n):
            col = i % 4
            ang = i * (2.0 * math.pi / n) + row * 0.7
            if aff == "NATURE":
                r = 0.56 + 0.14 * (i % 2)
                px, py, pz = math.cos(ang) * r, 0.22 + (i * 0.24) % 1.38, math.sin(ang) * r
                sz = 0.17
            elif aff == "SPACE":
                r = 0.76 + 0.12 * (i % 2)
                px, py, pz = math.cos(ang) * r, 0.96 + 0.36 * math.sin(ang * 2.0), math.sin(ang) * r
                sz = 0.19
            elif aff == "ORDER":
                r = 0.62
                px, py, pz = math.cos(ang) * r, 1.88 if i % 2 == 0 else 1.24, math.sin(ang) * r * 0.55 + 0.18
                sz = 0.18
            else:  # CHAOS trailing behind
                r = 0.58 + 0.14 * (i % 2)
                px = math.cos(ang) * r
                py = 0.58 + (i * 0.22) % 1.20
                pz = 0.42 + abs(math.sin(ang)) * 0.36
                sz = 0.20
            items.append((np.array([px, py, pz]), col, row, sz))
    return items


def rasterize_scene(
    quads,
    tex_arr,
    glow_arr,
    aura_arr,
    aura_glow_arr,
    w: int,
    h: int,
    yaw_deg: float,
    pitch_deg: float,
    target=(0.0, 1.15, 0.0),
    ppb=110.0,
    aura_sprites=None,
) -> Image.Image:
    img = np.zeros((h, w, 3), dtype=np.float64)
    gy = np.linspace(0.0, 1.0, h)[:, None]
    for c, (bt, bb) in enumerate(((26, 15), (23, 14), (40, 24))):
        img[:, :, c] = bt * (1.0 - gy) + bb * gy
    zbuf = np.full((h, w), -1e18, dtype=np.float64)
    ctr = np.array(target, dtype=np.float64)
    cam_R = rx_m(-math.radians(pitch_deg)) @ ry_m(math.radians(yaw_deg))
    ld = np.array([0.36, 0.56, -0.74]); ld /= np.linalg.norm(ld)
    rd = np.array([-0.48, 0.25, 0.84]); rd /= np.linalg.norm(rd)
    th, tw = tex_arr.shape[:2]

    for wv, uvc, wn, textured, gmult in quads:
        cv = (cam_R @ (wv - ctr).T).T
        cn = cam_R @ wn
        if cn[2] > 0:
            cn = -cn
        sx = -cv[:, 0] * ppb + w * 0.5
        sy = -cv[:, 1] * ppb + h * 0.5
        sz = -cv[:, 2]
        ndotl = max(0.0, float(np.dot(-cn, ld)))
        rim = max(0.0, float(np.dot(-cn, rd))) ** 2
        shade = 0.58 + 0.44 * ndotl
        uvs = [(0, 0), (1, 0), (1, 1), (0, 1)]
        for i0, i1, i2 in ((0, 1, 2), (0, 2, 3)):
            x0, y0, z0 = sx[i0], sy[i0], sz[i0]
            x1, y1, z1 = sx[i1], sy[i1], sz[i1]
            x2, y2, z2 = sx[i2], sy[i2], sz[i2]
            denom = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
            if abs(denom) < 1e-8:
                continue
            bx0 = max(0, int(math.floor(min(x0, x1, x2))))
            bx1 = min(w - 1, int(math.ceil(max(x0, x1, x2))))
            by0 = max(0, int(math.floor(min(y0, y1, y2))))
            by1 = min(h - 1, int(math.ceil(max(y0, y1, y2))))
            if bx0 > bx1 or by0 > by1:
                continue
            yy, xx = np.mgrid[by0:by1 + 1, bx0:bx1 + 1]
            a = ((y1 - y2) * (xx + 0.5 - x2) + (x2 - x1) * (yy + 0.5 - y2)) / denom
            b = ((y2 - y0) * (xx + 0.5 - x2) + (x0 - x2) * (yy + 0.5 - y2)) / denom
            c = 1.0 - a - b
            mask = (a >= -1e-4) & (b >= -1e-4) & (c >= -1e-4)
            if not np.any(mask):
                continue
            zz = a * z0 + b * z1 + c * z2
            vis = mask & (zz > zbuf[by0:by1 + 1, bx0:bx1 + 1])
            if not np.any(vis):
                continue
            sub_z = zbuf[by0:by1 + 1, bx0:bx1 + 1]
            sub_i = img[by0:by1 + 1, bx0:bx1 + 1]
            if textured:
                ux, uy, uw, uh = uvc
                uu = np.clip(a * uvs[i0][0] + b * uvs[i1][0] + c * uvs[i2][0], 0.0, 0.9999)
                vv = np.clip(a * uvs[i0][1] + b * uvs[i1][1] + c * uvs[i2][1], 0.0, 0.9999)
                tx = np.clip((ux + uu * uw).astype(np.int32), 0, tw - 1)
                ty = np.clip((uy + vv * uh).astype(np.int32), 0, th - 1)
                tc = tex_arr[ty, tx]
                vis = vis & (tc[:, :, 3] > 128)
                if not np.any(vis):
                    continue
                sub_z[vis] = zz[vis]
                col = tc[vis, :3].astype(np.float64) * shade + rim * np.array([18.0, 16.0, 24.0])
                gc = glow_arr[ty[vis], tx[vis]]
                ga = (gc[:, 3:4].astype(np.float64) / 255.0) * gmult
                col += gc[:, :3].astype(np.float64) * ga
                sub_i[vis] = np.clip(col, 0, 255)
            else:
                sub_z[vis] = zz[vis]
                sub_i[vis] = np.clip(uvc * shade + rim * np.array([10.0, 10.0, 16.0]), 0, 255)

    # Composite crisp nearest-neighbor pixel-art aura sprites (z-tested against player/parts)
    if aura_sprites:
        for pos, col_i, row_i, sz_w in aura_sprites:
            cv = cam_R @ (pos - ctr)
            scx = -cv[0] * ppb + w * 0.5
            scy = -cv[1] * ppb + h * 0.5
            scz = -cv[2]
            px_sz = max(6, int(round(sz_w * ppb)))
            x0 = int(round(scx - px_sz * 0.5))
            y0 = int(round(scy - px_sz * 0.5))
            cell = aura_arr[row_i * 16 + 4:row_i * 16 + 12, col_i * 16 + 4:col_i * 16 + 12]
            gcell = aura_glow_arr[row_i * 16 + 4:row_i * 16 + 12, col_i * 16 + 4:col_i * 16 + 12]
            for dy in range(px_sz):
                iy = y0 + dy
                if iy < 0 or iy >= h:
                    continue
                sy_i = min(7, int(dy * 8 / px_sz))
                for dx in range(px_sz):
                    ix = x0 + dx
                    if ix < 0 or ix >= w:
                        continue
                    if scz <= zbuf[iy, ix]:
                        continue
                    sx_i = min(7, int(dx * 8 / px_sz))
                    c_px = cell[sy_i, sx_i]
                    if c_px[3] > 128:
                        g_px = gcell[sy_i, sx_i]
                        col = c_px[:3].astype(np.float64) + g_px[:3].astype(np.float64) * (g_px[3] / 255.0)
                        img[iy, ix] = np.clip(col, 0, 255)
                        zbuf[iy, ix] = scz

    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), "RGB")


def get_font(size: int):
    for fp in ("C:/Windows/Fonts/meiryo.ttc", "C:/Windows/Fonts/YuGothM.ttc", "C:/Windows/Fonts/arial.ttf"):
        if Path(fp).exists():
            return ImageFont.truetype(fp, size)
    return ImageFont.load_default()


def build_state_scene(geo: dict[str, Any], counts: dict[str, int], visible: bool, transformed: bool):
    if transformed:
        return make_star_spirit_quads()
    scene = make_human_quads(with_ground=True)
    if not visible or not counts:
        return scene
    for aff, stack in counts.items():
        boost = 1.0 + min(0.14, (stack - 1) * 0.045)
        if aff == "NATURE":
            scene += collect_group_quads(geo, "NATURE", boost, (0, 0, 1.5), (0, 0, 0), 1.0)
            scene += collect_group_quads(geo, "NATURE_FEET", boost, (0, 0, 1.0), (0, 0, 0), 1.0)
            if stack >= 2:
                scene += collect_group_quads(geo, "NATURE_EXTRA", boost, (0, 0, 1.5), (0, 0, 0), 1.0)
                scene += collect_group_quads(geo, "NATURE_FEET_EXTRA", boost, (0, 0, 1.0), (0, 0, 0), 1.0)
        elif aff == "SPACE":
            scene += collect_group_quads(geo, "SPACE", boost, (12, 18, -8), (0, 0.04, 0), 1.0)
            scene += collect_group_quads(geo, "SPACE_RIFTS", boost, (-14, -22, 10), (0, -0.02, 0), 1.0)
            if stack >= 2:
                scene += collect_group_quads(geo, "SPACE_EXTRA", boost, (6, 42, 16), (0, 0.03, 0), 1.0)
        elif aff == "ORDER":
            scene += collect_group_quads(geo, "ORDER", boost, (0, 0, 0), (0, 0.02, 0), 1.0)
            scene += collect_group_quads(geo, "ORDER_FEATHERS", boost, (0, 0, 0), (0, 0, 0), 1.0)
            if stack >= 2:
                scene += collect_group_quads(geo, "ORDER_EXTRA", boost, (0, 0, 0), (0, 0.02, 0), 1.0)
                scene += collect_group_quads(geo, "ORDER_FEATHERS_EXTRA", boost, (0, 0, 0), (0, 0, 0), 1.0)
        elif aff == "CHAOS":
            lag = (0.04, 0.02, 0.16)
            scene += collect_group_quads(geo, "CHAOS", boost, (0, 4, 0), lag, 0.92)
            scene += collect_group_quads(geo, "CHAOS_ORNAMENTS", boost, (0, 4, 0), lag, 1.0)
            if stack >= 2:
                scene += collect_group_quads(geo, "CHAOS_EXTRA", boost, (0, 4, 0), lag, 0.85)
    return scene


def draw_pixel_ribbon_overlay(img: Image.Image, counts: dict[str, int], visible: bool, transformed: bool, far: bool):
    if not visible or transformed or not counts or far:
        return
    names = {"NATURE": "芽吹き", "SPACE": "星渡り", "ORDER": "白金の律", "CHAOS": "宵闇"}
    cols = {
        "NATURE": (104, 246, 155),
        "SPACE": (137, 162, 255),
        "ORDER": (255, 228, 151),
        "CHAOS": (255, 80, 145),
    }
    segs = [(f"{names[a]} ×{n}" if n > 1 else names[a], cols[a]) for a, n in counts.items()]
    full_txt = " · ".join(t for t, _ in segs)
    f = get_font(10 if len(segs) >= 3 else 11)
    d = ImageDraw.Draw(img, "RGBA")
    bbox = d.textbbox((0, 0), full_txt, font=f)
    tw = bbox[2] - bbox[0]
    w, _ = img.size
    x0 = (w - tw) // 2 - 10
    x1 = (w + tw) // 2 + 10
    y0, y1 = 10, 28
    lead = segs[0][1]
    # Stepped pixel corners
    d.rectangle([x0 + 1, y0, x1 - 1, y1], fill=(14, 10, 22, 220))
    d.rectangle([x0, y0 + 1, x1, y1 - 1], fill=(14, 10, 22, 220))
    # Segmented top color strip
    seg_w = (x1 - x0 - 2) / len(segs)
    for i, (_, c) in enumerate(segs):
        sx0 = int(x0 + 1 + i * seg_w)
        sx1 = int(x0 + 1 + (i + 1) * seg_w)
        d.rectangle([sx0, y0, sx1, y0 + 2], fill=c + (255,))
    # Pixel corner gems
    d.rectangle([x0 + 2, y0 + 7, x0 + 5, y0 + 10], fill=lead + (255,))
    d.rectangle([x1 - 5, y0 + 7, x1 - 2, y0 + 10], fill=segs[-1][1] + (255,))
    d.rectangle([x0 + 1, y1 - 1, x1 - 1, y1], fill=(198, 168, 96, 235))
    # Colored text segments
    cx = x0 + 10
    for i, (t, c) in enumerate(segs):
        if i > 0:
            d.text((cx, y0 + 3), " · ", font=f, fill=(180, 174, 198, 255))
            cx += d.textlength(" · ", font=f)
        d.text((cx, y0 + 3), t, font=f, fill=c + (255,))
        cx += d.textlength(t, font=f)


def render_state_sheet(
    filename: str,
    title: str,
    rows_spec: list[tuple[str, dict[str, int], bool, bool]],
    geo: dict[str, Any],
    tex, glow, aura, aura_glow,
) -> None:
    pw, ph = 240, 272
    views = [
        ("正面 FRONT", 0.0, 6.0, 66.0, (0.0, 1.28, 0.0), False),
        ("横 SIDE", -90.0, 6.0, 66.0, (0.0, 1.28, 0.08), False),
        ("背面 BACK", 180.0, 6.0, 66.0, (0.0, 1.28, 0.0), False),
        ("遠距離 FAR", -26.0, 10.0, 32.0, (0.0, 1.20, 0.0), True),
    ]
    label_w = 158
    sheet = Image.new("RGB", (label_w + len(views) * (pw + 8) + 12, len(rows_spec) * (ph + 8) + 76), (12, 10, 18))
    draw = ImageDraw.Draw(sheet)
    tf, hf, lf = get_font(18), get_font(13), get_font(12)
    draw.text((14, 12), title, font=tf, fill=(246, 224, 180))
    for ci, (vn, *_rest) in enumerate(views):
        draw.text((label_w + ci * (pw + 8) + 8, 46), vn, font=hf, fill=(224, 206, 162))

    for ri, (rlabel, counts, visible, transformed) in enumerate(rows_spec):
        ry = 70 + ri * (ph + 8)
        draw.rectangle([8, ry, label_w - 6, ry + ph - 1], fill=(22, 18, 32), outline=(66, 56, 86))
        draw.text((16, ry + ph // 2 - 16), rlabel, font=lf, fill=(238, 226, 200))
        scene = build_state_scene(geo, counts, visible, transformed)
        for ci, (_, yaw, pitch, ppb, tgt, far) in enumerate(views):
            sprites = make_sprite_billboard_list(counts, visible, transformed, far=far)
            panel = rasterize_scene(scene, tex, glow, aura, aura_glow, pw, ph, yaw, pitch, tgt, ppb, sprites)
            sheet.paste(panel, (label_w + ci * (pw + 8), ry))
    out = PREVIEW_DIR / filename
    sheet.save(out)
    print(f"Saved {out}")


def render_item_3d_quads(im: Image.Image, center, scale: float, yaw_deg: float, pitch_deg: float):
    """Extrude opaque pixels of a 32x32 item icon into crisp voxel quads for held / ground preview."""
    arr = np.array(im)
    R = ry_m(math.radians(yaw_deg)) @ rx_m(math.radians(pitch_deg))
    c = np.array(center, dtype=np.float64)
    px_s = scale / 32.0
    thick = max(px_s * 1.4, 0.025)
    quads = []
    # Only emit front/back + exposed outer rim for speed
    for y in range(32):
        for x in range(32):
            a = arr[y, x, 3]
            if a < 180:
                continue
            rgb = arr[y, x, :3].astype(np.float64)
            lx = (x - 15.5) * px_s
            ly = (15.5 - y) * px_s
            pts_f = np.array([
                [lx - px_s * 0.5, ly + px_s * 0.5, -thick * 0.5],
                [lx + px_s * 0.5, ly + px_s * 0.5, -thick * 0.5],
                [lx + px_s * 0.5, ly - px_s * 0.5, -thick * 0.5],
                [lx - px_s * 0.5, ly - px_s * 0.5, -thick * 0.5],
            ])
            pts_b = pts_f.copy()
            pts_b[:, 2] = thick * 0.5
            quads.append(((R @ pts_f.T).T + c, rgb, R @ np.array([0, 0, -1.0]), False, 1.0))
            quads.append(((R @ pts_b.T).T + c, rgb * 0.9, R @ np.array([0, 0, 1.0]), False, 1.0))
    return quads


def render_items_preview(icons, tex, glow, aura, aura_glow) -> None:
    cw = 310
    rh = 188
    cols = 5
    sheet = Image.new("RGB", (cols * (cw + 10) + 22, rh * 2 + 86), (14, 12, 22))
    draw = ImageDraw.Draw(sheet)
    tf, jf, mf = get_font(20), get_font(14), get_font(10)
    draw.text((16, 12), "振り直し・復活アイテム 10種 — 高精細4倍拡大 / インベントリ1倍 / 手持ち(3D) / 地面(3D)",
              font=tf, fill=(246, 224, 180))

    base_human = make_human_quads(with_ground=True)
    ground_block = make_box_quads_world(-0.42, 0.0, -0.42, 0.84, 0.42, 0.84, (86, 98, 72))
    ground_top = make_box_quads_world(-0.42, 0.42, -0.42, 0.84, 0.04, 0.84, (98, 138, 78))

    for i, (item_id, jp, en, im) in enumerate(icons):
        col_i = i % cols
        row_i = i // cols
        gx = 14 + col_i * (cw + 10)
        gy = 54 + row_i * (rh + 12)
        draw.rectangle([gx, gy, gx + cw, gy + rh], fill=(24, 20, 36), outline=(74, 62, 98))

        # 4x zoomed crisp preview (128x128)
        z4 = im.resize((128, 128), Image.Resampling.NEAREST)
        sheet.paste(z4, (gx + 10, gy + 10), z4)

        # 1x Minecraft inventory slot
        sx, sy = gx + 150, gy + 16
        draw.rectangle([sx - 4, sy - 4, sx + 36, sy + 36], fill=(139, 139, 139), outline=(55, 55, 55))
        draw.rectangle([sx - 2, sy - 2, sx + 34, sy + 34], fill=(56, 56, 62))
        sheet.paste(im, (sx, sy), im)
        draw.text((gx + 148, gy + 56), "INV 1x", font=mf, fill=(136, 204, 228))

        # Held in player right hand (3D)
        held_q = base_human + render_item_3d_quads(im, (-0.38, 0.78, -0.32), 0.56, -24.0, -18.0)
        held_img = rasterize_scene(held_q, tex, glow, aura, aura_glow, 102, 72, -28.0, 12.0, (-0.18, 0.88, -0.10), 50.0)
        sheet.paste(held_img, (gx + 198, gy + 8))
        draw.text((gx + 202, gy + 10), "HELD", font=mf, fill=(250, 220, 146))

        # Dropped floating over grass block (3D)
        drop_q = ground_block + ground_top + render_item_3d_quads(im, (0.0, 0.76, 0.0), 0.50, 28.0, 0.0)
        drop_img = rasterize_scene(drop_q, tex, glow, aura, aura_glow, 102, 72, 18.0, 22.0, (0.0, 0.58, 0.0), 60.0)
        sheet.paste(drop_img, (gx + 198, gy + 86))
        draw.text((gx + 202, gy + 88), "GROUND", font=mf, fill=(144, 232, 166))

        draw.text((gx + 12, gy + 142), f"{jp}  ({en})", font=jf, fill=(246, 232, 188))
        draw.text((gx + 12, gy + 164), item_id, font=mf, fill=(162, 152, 188))

    out = PREVIEW_DIR / "progression_items_preview.png"
    sheet.save(out)
    print(f"Saved {out}")


def main() -> None:
    geo = build_evolution_parts()
    build_aura_atlas()
    build_crest_png()
    icons = build_all_icons()

    tex = np.array(Image.open(TEX_OUT).convert("RGBA"))
    glow = np.array(Image.open(GLOW_OUT).convert("RGBA"))
    aura = np.array(Image.open(AURA_OUT).convert("RGBA"))
    aura_glow = np.array(Image.open(AURA_GLOW_OUT).convert("RGBA"))

    base_rows = [
        ("進化なし\n(NONE)", {}, True, False),
        ("単系統: 自然 ×1\n(葉・花・茨・芽吹き)", {"NATURE": 1}, True, False),
        ("単系統: 空間 ×1\n(ガラス片・裂け目・欠輪)", {"SPACE": 1}, True, False),
        ("単系統: 秩序 ×1\n(白金光輪・十字・羽)", {"ORDER": 1}, True, False),
        ("単系統: 混沌 ×1\n(黒紫煙・紅片・眼と牙)", {"CHAOS": 1}, True, False),
        ("表示オフ\n(visible=false)", {"NATURE": 2, "SPACE": 1, "ORDER": 1, "CHAOS": 1}, False, False),
    ]
    render_state_sheet(
        "evolution_states_base.png",
        "進化の見た目確認 1/2: 進化なし・各単系統・表示オフ（正面 / 横 / 背面 / 遠距離）",
        base_rows, geo, tex, glow, aura, aura_glow,
    )

    stacked_rows = [
        ("同系統重複: 自然 ×3\n(肩花・足元芽増量)", {"NATURE": 3}, True, False),
        ("同系統重複: 空間 ×3\n(追加ガラス・裂け目)", {"SPACE": 3}, True, False),
        ("同系統重複: 秩序 ×3\n(外周十字・外羽追加)", {"ORDER": 3}, True, False),
        ("同系統重複: 混沌 ×3\n(双眸・牙と紅片増量)", {"CHAOS": 3}, True, False),
        ("4系統混合\n(自然×2・空・秩・混)", {"NATURE": 2, "SPACE": 1, "ORDER": 1, "CHAOS": 1}, True, False),
        ("変身中\n(transformed=true)", {"NATURE": 2, "SPACE": 1, "ORDER": 1, "CHAOS": 1}, True, True),
    ]
    render_state_sheet(
        "evolution_states_stacked_mixed.png",
        "進化の見た目確認 2/2: 同系統重複・4系統混合・変身中非表示（正面 / 横 / 背面 / 遠距離）",
        stacked_rows, geo, tex, glow, aura, aura_glow,
    )

    render_items_preview(icons, tex, glow, aura, aura_glow)


if __name__ == "__main__":
    main()
