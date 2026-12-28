"""Generate high-craft Player Progression assets & studio previews:
  1) Sculpted 3D Evolution Parts (256x256 zero-overlap atlas + selective _glow.png + .geo.json):
     - NATURE  (attach: head) — Upper-temple verdant antler-sprout circlet (+ NATURE_EXTRA blossom buds)
     - SPACE   (attach: body) — Upper-back orbital astrolabe star-fins (+ SPACE_EXTRA prism motes)
     - ORDER   (attach: head) — High rear platinum-gold sun-halo (+ ORDER_EXTRA outer star-points)
     - CHAOS   (attach: head) — Swept-back obsidian-crimson twilight horns (+ CHAOS_EXTRA floating sigils)
  2) Upgraded faceted 16x16 crest.png
  3) 10 bespoke 32x32 jewel-craft item icons (renewal_dew + 9 boss revival items)
  4) Studio preview sheets:
     - progression_evolution_preview.png (4x2: individual + stacked Front/Side/Back/3/4)
     - progression_icons_preview.png (4x zoom + 1x GUI slot scale w/ JP/EN labels)

Run from anywhere: python solarion/tools/progression_assets_art.py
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
CREST_OUT = ASSETS / "textures/entity/crest.png"
ITEM_DIR = ASSETS / "textures/item"

OUT_DIRS = [
    ROOT / "build/progression_previews",
    Path(r"C:/Users/hosshi/.gemini/antigravity/brain/9d24963a-da7b-4077-93d2-353cf25f61cc/previews"),
]
for _d in OUT_DIRS:
    _d.mkdir(parents=True, exist_ok=True)
GEO_OUT.parent.mkdir(parents=True, exist_ok=True)
TEX_OUT.parent.mkdir(parents=True, exist_ok=True)
ITEM_DIR.mkdir(parents=True, exist_ok=True)


def clamp(v: float, lo: int = 0, hi: int = 255) -> int:
    return max(lo, min(hi, int(round(v))))


def lerp(a: tuple[int, ...], b: tuple[int, ...], t: float) -> tuple[int, ...]:
    t = max(0.0, min(1.0, t))
    return tuple(clamp(a[i] + (b[i] - a[i]) * t) for i in range(len(a)))


def hash2(x: int, y: int, seed: int) -> float:
    n = (x * 374761393 + y * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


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


def paint_box(base: Image.Image, glow: Image.Image, u: int, v: int, iw: int, ih: int, id_: int,
              bfn, gfn=None) -> None:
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


def make_mat_painter(dk, mid, hi, glow_col=None, glow_alpha=0, seed=1):
    def bfn(x, y, rw, rh, fn):
        t = 0.30 + 0.45 * (1.0 - y / max(1, rh)) + 0.25 * (hash2(x, y, seed) - 0.5)
        c = lerp(dk, hi, t)
        c = lerp(c, mid, 0.25)
        if x == 0 or y == 0:
            c = lerp(c, hi, 0.38)
        elif x == rw - 1 or y == rh - 1:
            c = lerp(c, dk, 0.45)
        return c + (255,)

    def gfn(x, y, rw, rh, fn):
        if glow_col is None:
            return None
        return glow_col + (glow_alpha,)

    return bfn, gfn


def make_horn_vein_painter(obs_dk, obs_hi, vein_col, glow_col, seed=7):
    def bfn(x, y, rw, rh, fn):
        t = hash2(x, y, seed)
        if (x + y * 2) % 4 == 1 and rh >= 2:
            return lerp(obs_hi, vein_col, 0.8) + (255,)
        return lerp(obs_dk, obs_hi, 0.25 + 0.55 * t) + (255,)

    def gfn(x, y, rw, rh, fn):
        if (x + y * 2) % 4 == 1 and rh >= 2:
            return glow_col + (215,)
        return (0, 0, 0, 0)

    return bfn, gfn


# ===========================================================================
# 1A. Evolution 3D Parts (256x256 zero-overlap atlas + selective _glow.png)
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

    def put_box(boxes: list[dict[str, Any]], orig: list[float], sz: list[float], painter,
                rot: list[float] | None = None, rot_pivot: list[float] | None = None) -> None:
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
            rp = rot_pivot if rot_pivot is not None else [orig[0] + sz[0] * 0.5, orig[1] + sz[1] * 0.5, orig[2] + sz[2] * 0.5]
            entry["rot_pivot"] = [round(c, 3) for c in rp]
        boxes.append(entry)

    # --- NATURE: Upper-temple verdant antler-sprout circlet ---
    p_bark = make_mat_painter((56, 38, 26), (92, 62, 42), (128, 92, 62), seed=11)
    p_leaf = make_mat_painter((22, 114, 58), (46, 186, 94), (118, 244, 152), (96, 252, 148), 95, seed=12)
    p_dew = make_mat_painter((152, 246, 188), (196, 255, 222), (242, 255, 246), (138, 255, 198), 235, seed=13)
    p_bloom = make_mat_painter((208, 178, 62), (248, 224, 112), (255, 250, 196), (255, 232, 128), 210, seed=14)

    nb = add_group("NATURE", "head", [0.0, -8.5, -1.2])
    # Vine circlet brow band
    put_box(nb, [-4.3, -8.3, -4.3], [8.6, 0.9, 0.8], p_bark)
    put_box(nb, [-4.4, -8.1, -3.5], [0.8, 0.9, 4.0], p_bark)
    put_box(nb, [3.6, -8.1, -3.5], [0.8, 0.9, 4.0], p_bark)
    for s in (-1, 1):
        # Primary slender antler branch rising upward & slightly outward from upper temple
        put_box(nb, [s * 3.8 - 0.55, -11.4, -2.0], [1.1, 3.6, 1.1], p_bark,
                rot=[-10, 0, s * 18], rot_pivot=[s * 3.8, -8.0, -1.5])
        # Secondary upper fork
        put_box(nb, [s * 4.7 - 0.45, -14.2, -1.6], [0.9, 3.2, 0.9], p_bark,
                rot=[-18, 0, s * 26], rot_pivot=[s * 4.6, -11.2, -1.3])
        # Small inner sprout leaf anchored snugly onto branch
        put_box(nb, [s * 3.7 - 0.5, -12.3, -2.2], [1.1, 2.2, 0.5], p_leaf,
                rot=[-14, s * -16, s * -28], rot_pivot=[s * 4.0, -10.8, -1.9])
        # Sweeping outer emerald leaf blade anchored snugly onto fork
        put_box(nb, [s * 5.0 - 0.8, -12.2, -1.4], [2.2, 1.1, 0.6], p_leaf,
                rot=[-8, s * -12, s * -14], rot_pivot=[s * 4.7, -11.6, -1.3])
        # Luminous mint dewdrop bud at tip
        put_box(nb, [s * 5.5 - 0.5, -14.8, -1.1], [1.0, 1.1, 1.0], p_dew)
    # Central small brow sprout leaf
    put_box(nb, [-0.55, -9.8, -4.6], [1.1, 1.8, 0.6], p_leaf, rot=[-18, 0, 0], rot_pivot=[0, -8.2, -4.4])

    nbe = add_group("NATURE_EXTRA", "head", [0.0, -11.0, -1.2])
    for s in (-1, 1):
        put_box(nbe, [s * 4.6 - 0.7, -10.5, -2.8], [1.4, 1.4, 0.7], p_bloom, rot=[0, 0, 45])
        put_box(nbe, [s * 6.4 - 0.55, -13.6, -0.8], [1.1, 1.1, 0.7], p_bloom, rot=[0, 0, 45])
        put_box(nbe, [s * 3.4 - 0.5, -13.8, -2.2], [1.0, 1.0, 1.0], p_dew, rot=[20, 45, 0])

    # --- SPACE: Upper-back orbital astrolabe star-fins (attached to BODY!) ---
    p_navy = make_mat_painter((22, 28, 68), (44, 58, 126), (86, 112, 198), (72, 118, 255), 85, seed=21)
    p_silv = make_mat_painter((132, 148, 186), (186, 202, 232), (236, 244, 255), (146, 198, 255), 115, seed=22)
    p_star = make_mat_painter((140, 214, 255), (192, 238, 255), (244, 252, 255), (138, 224, 255), 245, seed=23)

    sb = add_group("SPACE", "body", [0.0, 3.5, 4.4])
    # Central delicate spine clasp behind shoulder blades
    put_box(sb, [-1.4, 1.4, 3.6], [2.8, 3.2, 0.9], p_silv)
    put_box(sb, [-0.8, 2.2, 4.1], [1.6, 1.6, 0.8], p_star, rot=[0, 0, 45])
    for s in (-1, 1):
        # Upper soaring crescent astrolabe fin
        put_box(sb, [s * 5.0 - 2.6, 0.2, 4.0], [5.2, 1.2, 0.9], p_silv,
                rot=[0, s * -16, s * -22], rot_pivot=[s * 2.0, 1.6, 4.2])
        put_box(sb, [s * 8.2 - 1.8, -1.8, 4.4], [4.2, 1.8, 0.7], p_navy,
                rot=[0, s * -22, s * -34], rot_pivot=[s * 6.8, -0.4, 4.4])
        # Lower sweeping orbital fin
        put_box(sb, [s * 5.2 - 2.2, 4.0, 4.1], [4.6, 1.1, 0.8], p_silv,
                rot=[0, s * -14, s * 20], rot_pivot=[s * 2.2, 4.0, 4.2])
        put_box(sb, [s * 8.0 - 1.6, 5.2, 4.5], [3.6, 1.5, 0.7], p_navy,
                rot=[0, s * -20, s * 28], rot_pivot=[s * 6.6, 5.0, 4.4])
        # Constellation glowing nodes embedded between upper & lower arcs
        put_box(sb, [s * 7.2 - 0.65, 2.0, 4.3], [1.3, 1.3, 0.8], p_star, rot=[0, 0, 45])
        put_box(sb, [s * 10.1 - 0.55, -2.5, 4.8], [1.1, 1.1, 0.7], p_star, rot=[0, 0, 45])

    sbe = add_group("SPACE_EXTRA", "body", [0.0, 3.5, 4.6])
    for s in (-1, 1):
        put_box(sbe, [s * 11.4 - 0.6, 1.4, 5.0], [1.2, 1.8, 1.2], p_star, rot=[18, 45, 0])
        put_box(sbe, [s * 9.8 - 0.5, 7.0, 5.0], [1.0, 1.4, 1.0], p_star, rot=[-14, 45, 0])
        put_box(sbe, [s * 5.6 - 0.5, -3.4, 5.0], [1.0, 1.0, 1.0], p_star, rot=[0, 45, 45])

    # --- ORDER: High rear platinum-gold sun-halo (attached to HEAD, tilted cleanly backward!) ---
    p_gold = make_mat_painter((132, 88, 22), (208, 158, 48), (248, 218, 114), (242, 198, 92), 95, seed=31)
    p_plat = make_mat_painter((176, 174, 162), (222, 218, 202), (252, 246, 228), (248, 232, 178), 115, seed=32)
    p_core = make_mat_painter((236, 208, 112), (252, 238, 176), (255, 252, 236), (255, 232, 152), 165, seed=33)

    ob = add_group("ORDER", "head", [0.0, -11.8, 4.6])
    hz = 4.4
    cy = -11.8
    # Crisp octagonal filigree ring behind upper head (tilted -18 deg back as a unified plane)
    for i in range(8):
        ang = i * 45.0
        rad = math.radians(ang)
        rx = math.cos(rad) * 4.7
        ry = cy + math.sin(rad) * 4.7
        put_box(ob, [rx - 1.7, ry - 0.45, hz], [3.4, 0.9, 0.7], p_gold if i % 2 == 0 else p_plat,
                rot=[-18, 0, ang + 90.0], rot_pivot=[rx, ry, hz + 0.35])
    # 4 cardinal slender radiant rays
    put_box(ob, [-0.55, cy - 8.4, hz - 0.05], [1.1, 3.3, 0.7], p_plat, rot=[-18, 0, 0], rot_pivot=[0, cy, hz + 0.35])   # top
    put_box(ob, [-0.55, cy + 5.1, hz - 0.05], [1.1, 2.4, 0.7], p_gold, rot=[-18, 0, 0], rot_pivot=[0, cy, hz + 0.35])   # bottom
    put_box(ob, [-8.0, cy - 0.5, hz - 0.05], [2.9, 1.0, 0.7], p_plat, rot=[-18, 0, 0], rot_pivot=[0, cy, hz + 0.35])    # right
    put_box(ob, [5.1, cy - 0.5, hz - 0.05], [2.9, 1.0, 0.7], p_plat, rot=[-18, 0, 0], rot_pivot=[0, cy, hz + 0.35])     # left
    # Central luminous diamond crest
    put_box(ob, [-0.85, cy - 0.85, hz - 0.1], [1.7, 1.7, 0.8], p_core, rot=[-18, 0, 45], rot_pivot=[0, cy, hz + 0.35])

    obe = add_group("ORDER_EXTRA", "head", [0.0, cy, 4.9])
    for ang in (45.0, 135.0, 225.0, 315.0):
        rad = math.radians(ang)
        rx = math.cos(rad) * 6.8
        ry = cy + math.sin(rad) * 6.8
        put_box(obe, [rx - 0.55, ry - 1.2, hz + 0.3], [1.1, 2.4, 0.6], p_core,
                rot=[-18, 0, ang + 90.0], rot_pivot=[rx, ry, hz + 0.6])

    # --- CHAOS: Swept-back obsidian-crimson twilight horns (attached to HEAD, lower side temples!) ---
    p_horn = make_horn_vein_painter((26, 16, 36), (62, 34, 72), (218, 36, 98), (255, 64, 132), seed=41)
    p_tip = make_mat_painter((162, 22, 74), (242, 58, 126), (255, 164, 198), (255, 72, 142), 235, seed=42)
    p_sig = make_mat_painter((64, 14, 42), (196, 32, 92), (255, 108, 162), (255, 64, 136), 220, seed=43)

    cb = add_group("CHAOS", "head", [0.0, -6.2, 0.2])
    for s in (-1, 1):
        # Segment 1: heavy swept base curving backward from lower side temple
        put_box(cb, [s * 4.5 - 0.9, -7.0, -1.2], [1.8, 1.8, 2.6], p_horn,
                rot=[14, s * 18, s * 8], rot_pivot=[s * 4.2, -6.0, -0.4])
        # Segment 2: mid sweep flaring slightly out & upward
        put_box(cb, [s * 5.3 - 0.75, -8.0, 0.8], [1.5, 1.5, 2.7], p_horn,
                rot=[22, s * 22, s * 14], rot_pivot=[s * 5.0, -6.8, 1.0])
        # Segment 3: narrow curved obsidian-crimson point sweeping back
        put_box(cb, [s * 6.1 - 0.55, -9.3, 2.6], [1.1, 1.1, 2.5], p_horn,
                rot=[28, s * 16, s * 18], rot_pivot=[s * 5.8, -8.2, 2.8])
        # Glowing twilight-crimson crystal tip
        put_box(cb, [s * 6.5 - 0.45, -10.2, 4.3], [0.9, 0.9, 1.5], p_tip,
                rot=[28, s * 12, s * 18], rot_pivot=[s * 6.4, -9.6, 4.5])
        # Tiny lower cheek guard barb
        put_box(cb, [s * 4.8 - 0.4, -5.2, -0.2], [0.8, 1.2, 1.2], p_tip,
                rot=[-18, s * 18, s * 24], rot_pivot=[s * 4.6, -5.2, 0.0])

    cbe = add_group("CHAOS_EXTRA", "head", [0.0, -7.8, 2.2])
    for s in (-1, 1):
        put_box(cbe, [s * 7.6 - 0.65, -8.4, 2.0], [1.3, 1.3, 0.6], p_sig, rot=[0, s * 24, 45])
        put_box(cbe, [s * 7.0 - 0.5, -11.4, 4.0], [1.0, 1.0, 0.6], p_tip, rot=[0, s * 18, 45])

    # Save atlas, glow, and geo JSON
    base.save(TEX_OUT)
    glow.save(GLOW_OUT)
    geo = {"texture_size": [256, 256], "groups": groups}
    GEO_OUT.write_text(json.dumps(geo, indent=2) + "\n", encoding="utf-8")
    tot = sum(len(g["boxes"]) for g in groups)
    print(f"Evolution parts: {len(groups)} groups, {tot} boxes, atlas max_y={packer.y + packer.sh}/256")
    return geo


def build_crest_png() -> None:
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    cx, cy = 7.5, 7.5
    for y in range(16):
        for x in range(16):
            d = abs(x - cx) + abs(y - cy)
            if d <= 7.2:
                edge = d > 5.8
                if edge:
                    px[x, y] = (232, 224, 206, 255)
                else:
                    t = max(0.0, 1.0 - d / 6.0)
                    c = lerp((198, 198, 214), (255, 255, 255), t)
                    px[x, y] = c + (255,)
    img.save(CREST_OUT)
    print(f"Wrote upgraded {CREST_OUT}")


# ===========================================================================
# 1B. 10 Bespoke 32x32 Jewel-Craft Item Icons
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


def new_icon() -> tuple[Image.Image, ImageDraw.ImageDraw]:
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    return im, ImageDraw.Draw(im)


def px_dot(px, x: int, y: int, col) -> None:
    if 0 <= x < 32 and 0 <= y < 32:
        px[x, y] = col


def draw_sparkle(px, cx: int, cy: int, r: int, core=(255, 255, 246, 255), ray=(200, 242, 255, 220)) -> None:
    px_dot(px, cx, cy, core)
    for d in range(1, r + 1):
        c = ray if d == r else core
        px_dot(px, cx + d, cy, c)
        px_dot(px, cx - d, cy, c)
        px_dot(px, cx, cy + d, c)
        px_dot(px, cx, cy - d, c)


def make_icon_renewal_dew() -> Image.Image:
    im, _ = new_icon()
    px = im.load()
    # Crystal teardrop phial w/ swirling aqua-emerald & gold starlight liquid
    for y in range(8, 29):
        for x in range(6, 26):
            dx = x - 15.5
            # Teardrop contour
            if y < 14:
                hw = 2.0 + (y - 8) * 0.55
            else:
                t = (y - 14) / 14.0
                hw = 5.3 + 4.4 * math.sin(min(1.0, t) * math.pi * 0.88)
            if abs(dx) <= hw:
                edge = abs(dx) >= hw - 1.15 or y >= 27.6
                if edge:
                    c = lerp((148, 212, 232), (242, 252, 255), 0.5 + 0.5 * (-dx / max(1, hw)))
                    px[x, y] = c + (255,)
                elif y >= 15:
                    # Swirling aqua-emerald + gold liquid
                    sw = math.sin(dx * 0.55 + y * 0.45)
                    c = lerp((18, 128, 122), (82, 248, 218), 0.5 + 0.48 * sw)
                    if sw > 0.62 and (x + y) % 3 == 0:
                        c = (255, 234, 138)
                    if y == 15:
                        c = lerp(c, (226, 255, 250), 0.65)
                    px[x, y] = c + (255,)
                else:
                    # Clear crystal neck interior
                    px[x, y] = lerp((92, 138, 168), (218, 244, 255), 0.5 - dx / 8.0) + (235,)
    # Silver filigree cap & collar ring
    for x in range(12, 20):
        px[x, 7] = lerp((146, 158, 182), (248, 252, 255), 1.0 - abs(x - 15.5) / 5.0) + (255,)
        px[x, 8] = (232, 198, 92, 255) if x % 2 == 0 else (152, 108, 34, 255)
        px[x, 12] = (242, 206, 102, 255) if x in (12, 15, 16, 19) else (168, 124, 42, 255)
    for x in range(13, 19):
        px[x, 5] = (146, 242, 224, 255) if 14 <= x <= 17 else (92, 164, 182, 255)
        px[x, 6] = (212, 255, 246, 255) if x in (15, 16) else (128, 188, 212, 255)
    # Specular highlight strip on left curve
    for y, x in ((17, 11), (18, 10), (19, 10), (20, 10), (21, 10), (22, 11)):
        px[x, y] = (246, 255, 255, 255)
    # Small gold leaf clasp on neck
    px_dot(px, 19, 13, (255, 226, 124, 255))
    px_dot(px, 20, 14, (112, 242, 158, 255))
    px_dot(px, 11, 14, (112, 242, 158, 255))
    draw_sparkle(px, 23, 9, 2, (255, 255, 244, 255), (126, 255, 228, 240))
    return add_dark_outline(im, (12, 20, 32, 255))


def make_icon_bloom_return() -> Image.Image:
    im, _ = new_icon()
    px = im.load()
    # Emerald thorny calyx & curling leaves underneath
    for y in range(17, 29):
        for x in range(5, 27):
            dx = x - 15.5
            # Stem
            if 22 <= y <= 28 and abs(dx) <= 1.2:
                px[x, y] = lerp((18, 86, 44), (82, 198, 104), 1.0 - (x - 14) / 3.0) + (255,)
            # Sweeping calyx leaves
            if 18 <= y <= 24:
                wing_y = 22.5 - 0.35 * abs(dx) + 0.04 * dx * dx
                if abs(y - wing_y) <= 1.55 and abs(dx) <= 9.5:
                    t = abs(dx) / 9.5
                    px[x, y] = lerp((26, 124, 62), (126, 242, 136), 0.3 + 0.65 * (1.0 - abs(y - wing_y) / 1.8) - t * 0.25) + (255,)
    # Outer rose-crimson crystal petals
    for y in range(5, 22):
        for x in range(6, 26):
            dx, dy = (x - 15.5) / 8.8, (y - 13.8) / 8.2
            r = math.hypot(dx, dy)
            ang = math.atan2(dy, dx)
            petal_r = 0.72 + 0.28 * math.cos(ang * 5.0 - math.pi / 2.0)
            if r <= petal_r:
                if r > petal_r - 0.16:
                    c = lerp((132, 12, 42), (255, 118, 152), 0.5 - dy * 0.5)
                else:
                    t = 1.0 - r / petal_r
                    c = lerp((168, 18, 56), (255, 178, 196), t ** 0.85)
                px[x, y] = c + (255,)
    # Luminous golden-dew pearl cradled in center
    for y in range(10, 18):
        for x in range(12, 20):
            d = math.hypot(x - 15.5, y - 13.8)
            if d <= 3.1:
                c = lerp((232, 162, 34), (255, 255, 222), max(0.0, 1.0 - math.hypot(x - 14.5, y - 12.6) / 3.2))
                px[x, y] = c + (255,)
    # Thorns along stem
    px_dot(px, 13, 25, (148, 22, 54, 255))
    px_dot(px, 18, 26, (148, 22, 54, 255))
    draw_sparkle(px, 23, 7, 2, (255, 255, 240, 255), (255, 212, 112, 235))
    return add_dark_outline(im, (24, 10, 20, 255))


def make_icon_geode_return() -> Image.Image:
    im, _ = new_icon()
    px = im.load()
    # Cracked dark-basalt geode shell splitting open to reveal faceted amethyst prisms
    for y in range(5, 28):
        for x in range(5, 27):
            dx, dy = (x - 15.5) / 10.5, (y - 16.0) / 10.8
            r = math.hypot(dx, dy) + 0.08 * math.sin(math.atan2(dy, dx) * 7.0)
            if r <= 1.0:
                if r >= 0.72:
                    n = hash2(x, y, 71)
                    c = lerp((28, 24, 38), (94, 86, 116), 0.3 + n * 0.6)
                    if r < 0.78:
                        c = lerp(c, (176, 116, 232), 0.5)
                    px[x, y] = c + (255,)
                else:
                    # Interior glowing amethyst cavity
                    t = max(0.0, 1.0 - r / 0.72)
                    c = lerp((48, 12, 78), (222, 108, 255), t ** 0.9)
                    px[x, y] = c + (255,)
    # 5 faceted radiating amethyst-magenta crystal prisms
    prisms = [(15.5, 16.0, 0.0, 7.5, 2.2), (12.5, 18.0, -0.55, 6.2, 1.8), (18.5, 18.0, 0.55, 6.2, 1.8),
              (13.5, 14.0, -1.1, 4.5, 1.4), (17.5, 14.0, 1.1, 4.5, 1.4)]
    for cx, cy, ang, ln, hw in prisms:
        ca, sa = math.cos(ang), math.sin(ang)
        for s in np.linspace(0, ln, 20):
            w = hw * (1.0 - s / (ln * 1.12))
            for k in np.linspace(-w, w, 9):
                xx = int(round(cx + sa * s + ca * k))
                yy = int(round(cy - ca * s + sa * k))
                if 0 <= xx < 32 and 0 <= yy < 32:
                    side = k / max(0.3, hw)
                    if side < -0.1:
                        c = lerp((196, 88, 255), (255, 224, 255), s / ln)
                    else:
                        c = lerp((104, 24, 168), (192, 68, 242), s / ln)
                    px[xx, yy] = c + (255,)
    # Crack highlights on rim
    px_dot(px, 9, 11, (255, 186, 255, 255))
    px_dot(px, 22, 22, (232, 142, 255, 255))
    draw_sparkle(px, 16, 10, 2, (255, 255, 255, 255), (232, 128, 255, 240))
    return add_dark_outline(im, (16, 10, 26, 255))


def make_icon_heaven_return() -> Image.Image:
    im, _ = new_icon()
    px = im.load()
    # Feathered ivory-white angel wings framing gilded balance scales
    for s in (-1, 1):
        for y in range(7, 23):
            for x in range(3, 29):
                lx = (x - 15.5) * s
                if 3.0 <= lx <= 12.6:
                    top = 8.0 + (12.6 - lx) * 0.28 + 0.08 * (lx - 7.5) ** 2
                    bot = 21.0 - (lx - 3.0) * 0.35 - 1.4 * abs(math.sin(lx * 0.9))
                    if top <= y <= bot:
                        t = (y - top) / max(1.0, bot - top)
                        c = lerp((255, 252, 240), (168, 178, 206), t * 0.8)
                        if y - top < 1.3:
                            c = (242, 202, 102)
                        px[x, y] = c + (255,)
    # Ornate gilded balance scale beam & central pillar
    for y in range(5, 27):
        px[15, y] = (252, 224, 122, 255)
        px[16, y] = (182, 128, 32, 255)
    for x in range(11, 21):
        px[x, 26] = (212, 160, 48, 255)
        px[x, 25] = (255, 234, 148, 255) if 13 <= x <= 18 else (168, 118, 30, 255)
    for x in range(8, 24):
        px[x, 9] = (255, 232, 134, 255)
        px[x, 10] = (176, 122, 28, 255)
    # Hanging chains & brass pans
    for sx in (8, 23):
        for dy in range(1, 7):
            px[sx, 10 + dy] = (232, 202, 112, 255)
        for dx in range(-2, 3):
            px[sx + dx, 17] = (252, 224, 124, 255)
            px[sx + dx, 18] = (164, 112, 28, 255)
    # Radiant cobalt-sapphire centerpiece diamond
    for y in range(11, 18):
        for x in range(13, 19):
            if abs(x - 15.5) + abs(y - 14.0) <= 3.0:
                c = lerp((32, 86, 208), (186, 238, 255), 1.0 - math.hypot(x - 14.8, y - 13.0) / 3.2)
                px[x, y] = c + (255,)
    draw_sparkle(px, 16, 4, 2, (255, 255, 246, 255), (255, 224, 128, 240))
    return add_dark_outline(im, (20, 16, 30, 255))


def make_icon_astral_return() -> Image.Image:
    im, _ = new_icon()
    px = im.load()
    # Jagged indigo cosmic shard framing a radiant black-hole eclipse
    for y in range(3, 29):
        for x in range(5, 27):
            dx, dy = (x - 15.5) / 9.2, (y - 15.5) / 11.8
            r = math.hypot(dx, dy) + 0.14 * math.sin(math.atan2(dy, dx) * 5.0 + 0.6)
            if r <= 1.0:
                if r >= 0.72:
                    c = lerp((22, 26, 78), (124, 146, 248), 0.3 + 0.6 * (1.0 - abs(dx)))
                    if hash2(x, y, 91) > 0.88:
                        c = (232, 244, 255)
                    px[x, y] = c + (255,)
                else:
                    c = lerp((10, 8, 26), (52, 42, 126), (1.0 - r / 0.72) * 0.5)
                    px[x, y] = c + (255,)
    # Eclipse black hole core + bright white-cyan corona ring + diagonal accretion streak
    for y in range(8, 23):
        for x in range(8, 24):
            d = math.hypot(x - 15.5, y - 15.5)
            if d < 3.6:
                px[x, y] = (6, 4, 14, 255)
            elif d <= 5.2:
                t = 1.0 - (d - 3.6) / 1.6
                c = lerp((112, 74, 238), (242, 252, 255), t ** 0.75)
                px[x, y] = c + (255,)
    # Diagonal accretion disk flare
    for s in range(-8, 9):
        xx = int(round(15.5 + s))
        yy = int(round(15.5 - s * 0.42))
        if abs(s) >= 4:
            px_dot(px, xx, yy, (186, 236, 255, 255))
            px_dot(px, xx, yy + 1, (132, 86, 242, 220))
    draw_sparkle(px, 23, 8, 2, (255, 255, 255, 255), (142, 226, 255, 240))
    draw_sparkle(px, 8, 22, 1, (255, 255, 255, 255), (196, 128, 255, 230))
    return add_dark_outline(im, (10, 8, 22, 255))


def make_icon_shrine_return() -> Image.Image:
    im, _ = new_icon()
    px = im.load()
    # Layered parchment ofuda talisman tilted slightly w/ vermilion fox-seal calligraphy
    for y in range(5, 28):
        for x in range(9, 23):
            shade = 0.7 + 0.3 * (1.0 - abs(x - 15.5) / 8.0) - (y / 80.0)
            c = lerp((194, 168, 124), (252, 236, 200), shade)
            if x in (9, 22) or y in (5, 27):
                c = (158, 32, 32)
            px[x, y] = c + (255,)
    # Vermilion shrine seal calligraphy (bold stylized Torii/Fox glyph)
    red = (206, 26, 36, 255)
    bright = (255, 76, 62, 255)
    for x in range(12, 20):
        px[x, 10] = bright
        px[x, 11] = red
    for x in range(13, 19):
        px[x, 14] = red
    for y in range(11, 23):
        px[15, y] = red
        px[16, y] = bright if y in (12, 13, 17, 18) else red
    for x in range(12, 20):
        if x in (12, 13, 18, 19):
            px[x, 19] = red
    for x in range(13, 19):
        px[x, 22] = red
    # Red-and-white mizuhiki cord across top & fluttering side knots
    for x in range(7, 25):
        c = (248, 244, 236, 255) if (x % 2 == 0) else (222, 38, 44, 255)
        px[x, 7] = c
    px_dot(px, 8, 8, (222, 38, 44, 255))
    px_dot(px, 7, 9, (248, 244, 236, 255))
    px_dot(px, 23, 8, (222, 38, 44, 255))
    px_dot(px, 24, 9, (248, 244, 236, 255))
    # Floating pale foxfire spirit wisps
    draw_sparkle(px, 6, 15, 1, (255, 255, 246, 255), (126, 242, 232, 235))
    draw_sparkle(px, 26, 19, 1, (255, 255, 246, 255), (255, 112, 92, 235))
    return add_dark_outline(im, (28, 12, 14, 255))


def make_icon_forge_return_one() -> Image.Image:
    im, _ = new_icon()
    px = im.load()
    # Blazing orange-gold volcanic flame rising from iron brazier holding magma-beast fang
    for y in range(4, 21):
        for x in range(8, 24):
            dx = (x - 15.5) / 6.2
            t = 1.0 - (y - 4) / 17.0
            sw = 0.25 * math.sin(y * 0.65)
            hw = max(0.0, (1.0 - t * 0.85) * 1.15)
            if abs(dx - sw) <= hw:
                d = abs(dx - sw) / max(0.15, hw)
                c = lerp((255, 248, 168), (206, 42, 14), min(1.0, d * 0.85 + t * 0.35))
                px[x, y] = c + (255,)
    # Curved bone-ivory magma-beast fang emerging inside flame
    for y in range(7, 20):
        t = (y - 7) / 12.0
        cx = 15.5 - 2.2 * math.sin(t * math.pi * 0.7)
        hw = 0.6 + 1.8 * t
        for x in range(int(cx - hw), int(cx + hw) + 1):
            px_dot(px, x, y, lerp((255, 242, 208), (168, 112, 72), abs(x - cx) / max(0.5, hw)) + (255,))
    # Riveted dark-iron brazier cup
    for y in range(19, 28):
        hw = 8.2 - (y - 19) * 0.45
        for x in range(6, 26):
            if abs(x - 15.5) <= hw:
                if y in (19, 20):
                    c = (212, 152, 54) if x % 3 == 0 else (72, 66, 78)
                elif y >= 26:
                    c = (44, 38, 48)
                else:
                    c = lerp((36, 30, 42), (96, 86, 104), 0.45 - abs(x - 15.5) / 18.0)
                    if y == 23 and abs(x - 15.5) <= 4.0:
                        c = (255, 132, 34)
                px[x, y] = c + (255,)
    draw_sparkle(px, 23, 8, 1, (255, 252, 212, 255), (255, 152, 42, 235))
    return add_dark_outline(im, (22, 12, 10, 255))


def make_icon_forge_return_two() -> Image.Image:
    im, _ = new_icon()
    px = im.load()
    # Turquoise-cyan soul-fire halo behind miniature forged anvil & brass charm
    for y in range(4, 24):
        for x in range(7, 25):
            dx = (x - 15.5) / 7.2
            t = 1.0 - (y - 4) / 20.0
            sw = 0.22 * math.cos(y * 0.58)
            hw = max(0.0, (1.0 - t * 0.78) * 1.15)
            if abs(dx - sw) <= hw:
                d = abs(dx - sw) / max(0.15, hw)
                c = lerp((226, 255, 255), (24, 132, 176), min(1.0, d * 0.8 + t * 0.35))
                px[x, y] = c + (255,)
    # Forged dark-steel anvil with horn & brass collar
    for x in range(6, 26):
        if x < 10:
            y_lo = 17 + (10 - x) // 2
            for y in range(y_lo, 20):
                px[x, y] = (142, 158, 182, 255) if y == y_lo else (58, 66, 82, 255)
        else:
            for y in range(16, 21):
                px[x, y] = lerp((48, 56, 72), (168, 188, 212), 1.0 - (y - 16) / 5.0) + (255,)
    for y in range(21, 25):
        for x in range(12, 20):
            px[x, y] = (232, 186, 76, 255) if y == 21 else (58, 66, 82, 255)
    for y in range(25, 28):
        for x in range(9, 23):
            px[x, y] = lerp((36, 42, 54), (112, 128, 154), 1.0 - (y - 25) / 3.0) + (255,)
    # Glowing cyan rune on anvil face
    px_dot(px, 15, 18, (152, 255, 255, 255))
    px_dot(px, 16, 18, (152, 255, 255, 255))
    draw_sparkle(px, 16, 8, 2, (255, 255, 255, 255), (86, 238, 255, 240))
    return add_dark_outline(im, (10, 18, 28, 255))


def make_icon_furnace_return() -> Image.Image:
    im, _ = new_icon()
    px = im.load()
    # Sculpted obsidian-brass furnace heart cracking with white-gold magma veins
    for y in range(6, 27):
        for x in range(6, 26):
            dx, dy = (x - 15.5) / 8.8, (y - 16.5) / 9.8
            r = abs(dx) + abs(dy)
            if r <= 1.24 and math.hypot(dx, dy) <= 1.05:
                n = hash2(x, y, 55)
                if math.hypot(dx, dy) <= 0.42:
                    c = lerp((255, 168, 44), (255, 255, 212), 1.0 - math.hypot(dx, dy) / 0.42)
                elif (abs(x - y) <= 1 or abs(x + y - 31) <= 1) and math.hypot(dx, dy) <= 0.85:
                    c = lerp((255, 112, 24), (255, 238, 146), 1.0 - math.hypot(dx, dy))
                elif math.hypot(dx, dy) >= 0.86:
                    c = (232, 178, 66) if (x + y) % 2 == 0 else (138, 92, 24)
                else:
                    c = lerp((24, 18, 30), (72, 54, 72), 0.35 + n * 0.5)
                px[x, y] = c + (255,)
    # 4 orbiting mini blade-ember sparks
    for cx, cy in ((5, 9), (26, 9), (5, 24), (26, 24)):
        draw_sparkle(px, cx, cy, 1, (255, 252, 214, 255), (255, 118, 28, 245))
    return add_dark_outline(im, (20, 10, 14, 255))


def make_icon_queens_return() -> Image.Image:
    im, _ = new_icon()
    px = im.load()
    # Dark velvet bat wings framing Gothic blood-ruby heart crest & rose crown
    for s in (-1, 1):
        for y in range(9, 25):
            for x in range(2, 30):
                lx = (x - 15.5) * s
                if 4.0 <= lx <= 13.4:
                    top = 9.0 + (lx - 4.0) * 0.14
                    bot = 24.0 - (lx - 4.0) * 0.55 - 1.8 * abs(math.sin((lx - 4.0) * 0.82))
                    if top <= y <= bot:
                        t = (y - top) / max(1.0, bot - top)
                        if y - top < 1.3:
                            c = (236, 186, 76)
                        elif t > 0.78:
                            c = (34, 12, 26)
                        else:
                            c = lerp((132, 16, 40), (48, 8, 24), t)
                        px[x, y] = c + (255,)
    # Blood-ruby heart crest in center (bold twin-lobe Gothic silhouette)
    for y in range(10, 27):
        for x in range(8, 24):
            dx = (x - 15.5) / 6.2
            dy = (16.4 - y) / 5.9
            if (dx * dx + dy * dy - 1.0) ** 3 - dx * dx * (dy ** 3) <= 0.0:
                edge = (dx * dx + dy * dy - 1.0) ** 3 - dx * dx * (dy ** 3) > -0.28
                if edge and dy > -0.2:
                    c = (242, 196, 86)
                else:
                    light = max(0.0, 1.0 - math.hypot(dx + 0.35, dy - 0.35) / 1.55)
                    c = lerp((96, 8, 28), (255, 86, 118), light ** 0.85)
                px[x, y] = c + (255,)
    # Faceted specular cross on upper-left heart lobe
    px_dot(px, 12, 14, (255, 244, 246, 255))
    px_dot(px, 12, 15, (255, 206, 216, 255))
    px_dot(px, 11, 14, (255, 206, 216, 255))
    px_dot(px, 13, 14, (255, 206, 216, 255))
    # Tiny crimson rose & antique gold crown atop heart
    for x in range(13, 19):
        px[x, 9] = (252, 220, 112, 255) if x in (13, 15, 16, 18) else (168, 118, 28, 255)
    for y in range(5, 9):
        for x in range(13, 19):
            d = math.hypot(x - 15.5, y - 6.8)
            if d <= 2.3:
                px[x, y] = lerp((232, 28, 62), (104, 8, 26), d / 2.6) + (255,)
    px_dot(px, 15, 6, (255, 142, 166, 255))
    draw_sparkle(px, 24, 6, 1, (255, 255, 242, 255), (255, 92, 124, 240))
    return add_dark_outline(im, (22, 8, 18, 255))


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
        assert uniq >= 18, f"{item_id} too monochrome ({uniq} opaque colors)"
        h = im.tobytes()
        assert h not in seen_hashes, f"Duplicate icon bytes: {item_id} == {seen_hashes[h]}"
        seen_hashes[h] = item_id
        im.save(ITEM_DIR / f"{item_id}.png")
        out.append((item_id, jp, en, im))
        print(f"  icon {item_id:18s}: {uniq:3d} colors, opaque_px={len(opaque)}")
    return out


# ===========================================================================
# 1C. Studio 3D Preview Renderer for Evolution Parts on 1.8m Human Player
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


def collect_evolution_quads(geo: dict[str, Any], active_groups: list[str]):
    # Convert Mojang coords (-Y up, -Z front) to viewer coords (+Y up, -Z front): y_v = -y_mojang + 24 (head at y=24..32)
    quads = []
    for g in geo["groups"]:
        if g["name"] not in active_groups:
            continue
        attach_y = -24.0  # model.head & model.body pivot sits at y_v = 24 units = 1.5 blocks
        for b in g["boxes"]:
            ox, oy, oz = b["origin"]
            sx, sy, sz = b["size"]
            u, v = b["uv"]
            iw, ih, id_ = int(math.ceil(sx)), int(math.ceil(sy)), int(math.ceil(sz))
            # Transform box corners with Mojang rot_x/y/z
            if "rot" in b:
                rx, ry, rz = [math.radians(a) for a in b["rot"]]
                rp = np.array(b["rot_pivot"], dtype=np.float64)
                R = rz_m(rz) @ ry_m(ry) @ rx_m(rx)
            else:
                rp = np.zeros(3)
                R = np.eye(3)

            def tx_pt(p):
                q = R @ (np.array(p, dtype=np.float64) - rp) + rp
                return np.array([q[0] / 16.0, (-q[1] - attach_y) / 16.0, q[2] / 16.0])

            def tx_nrm(n):
                q = R @ np.array(n, dtype=np.float64)
                q = np.array([q[0], -q[1], q[2]])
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
                quads.append((np.array([tx_pt(p) for p in verts]), uvr, tx_nrm(nrm), True))
    return quads


def make_human_quads():
    boxes = [
        (-4, 24, -4, 8, 8, 8, (226, 186, 158)),    # head
        (-4, 12, -2, 8, 12, 4, (74, 114, 152)),    # tunic
        (-8, 12, -2, 4, 12, 4, (92, 134, 170)),    # arm
        (4, 12, -2, 4, 12, 4, (92, 134, 170)),     # arm
        (-4, 0, -2, 4, 12, 4, (56, 62, 98)),       # leg
        (0, 0, -2, 4, 12, 4, (56, 62, 98)),        # leg
        # Hair cap & simple eyes on front (-Z)
        (-4.1, 29.8, -4.1, 8.2, 2.4, 8.2, (62, 48, 42)),
        (-2.6, 27.0, -4.15, 1.4, 1.2, 0.2, (36, 48, 72)),
        (1.2, 27.0, -4.15, 1.4, 1.2, 0.2, (36, 48, 72)),
    ]
    quads = []
    for ox, oy, oz, sx, sy, sz, col in boxes:
        x0, x1 = ox / 16.0, (ox + sx) / 16.0
        y0, y1 = oy / 16.0, (oy + sy) / 16.0
        z0, z1 = oz / 16.0, (oz + sz) / 16.0
        rgb = np.array(col, dtype=np.float64)
        for verts, nrm in [
            ([(x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0)], (0, 1, 0)),
            ([(x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1)], (0, -1, 0)),
            ([(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)], (1, 0, 0)),
            ([(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)], (0, 0, -1)),
            ([(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)], (-1, 0, 0)),
            ([(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)], (0, 0, 1)),
        ]:
            quads.append((np.array(verts), rgb, np.array(nrm), False))
    return quads


def rasterize_scene(quads, tex_arr, glow_arr, w: int, h: int, yaw_deg: float, pitch_deg: float,
                    target=(0.0, 1.38, 0.0), ppb=130.0, aura_cols=None) -> Image.Image:
    img = np.zeros((h, w, 3), dtype=np.float64)
    gy = np.linspace(0.0, 1.0, h)[:, None]
    for c, (bt, bb) in enumerate(((24, 14), (20, 12), (38, 22))):
        img[:, :, c] = bt * (1.0 - gy) + bb * gy
    zbuf = np.full((h, w), -1e18, dtype=np.float64)
    ctr = np.array(target, dtype=np.float64)
    cam_R = rx_m(-math.radians(pitch_deg)) @ ry_m(math.radians(yaw_deg))
    ld = np.array([0.36, 0.56, -0.74]); ld /= np.linalg.norm(ld)
    rd = np.array([-0.48, 0.25, 0.84]); rd /= np.linalg.norm(rd)
    th, tw = tex_arr.shape[:2]

    for wv, uvc, wn, textured in quads:
        cv = (cam_R @ (wv - ctr).T).T
        cn = cam_R @ wn
        if cn[2] > 0:
            cn = -cn
        sx = -cv[:, 0] * ppb + w * 0.5
        sy = -cv[:, 1] * ppb + h * 0.5
        sz = -cv[:, 2]
        ndotl = max(0.0, float(np.dot(-cn, ld)))
        rim = max(0.0, float(np.dot(-cn, rd))) ** 2
        shade = 0.52 + 0.50 * ndotl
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
                col = tc[vis, :3].astype(np.float64) * shade + rim * np.array([28.0, 22.0, 36.0])
                gc = glow_arr[ty[vis], tx[vis]]
                ga = gc[:, 3:4].astype(np.float64) / 255.0
                col += gc[:, :3].astype(np.float64) * ga
                sub_i[vis] = np.clip(col, 0, 255)
            else:
                sub_z[vis] = zz[vis]
                sub_i[vis] = np.clip(uvc * shade + rim * np.array([14.0, 14.0, 22.0]), 0, 255)

    out = Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), "RGB")
    if aura_cols:
        draw = ImageDraw.Draw(out, "RGBA")
        for idx, col in enumerate(aura_cols):
            for k in range(5):
                ang = idx * 1.4 + k * 1.25
                r = 0.66 + 0.12 * math.sin(k * 2.1)
                pt = np.array([math.cos(ang) * r, 0.35 + k * 0.36, math.sin(ang) * r])
                cv = cam_R @ (pt - ctr)
                px_x = int(-cv[0] * ppb + w * 0.5)
                px_y = int(-cv[1] * ppb + h * 0.5)
                rad = 3 if k % 2 == 0 else 2
                draw.ellipse([px_x - rad - 2, px_y - rad - 2, px_x + rad + 2, px_y + rad + 2], fill=col + (75,))
                draw.ellipse([px_x - rad, px_y - rad, px_x + rad, px_y + rad], fill=col + (225,))
    return out


def get_font(size: int):
    for fp in ("C:/Windows/Fonts/meiryo.ttc", "C:/Windows/Fonts/arial.ttf"):
        if Path(fp).exists():
            return ImageFont.truetype(fp, size)
    return ImageFont.load_default()


def save_sheet(sheet: Image.Image, filename: str) -> None:
    for d in OUT_DIRS:
        p = d / filename
        sheet.save(p)
        print(f"Saved {p}")


def render_evolution_preview(geo: dict[str, Any]) -> None:
    tex = np.array(Image.open(TEX_OUT).convert("RGBA"))
    glow = np.array(Image.open(GLOW_OUT).convert("RGBA"))
    human = make_human_quads()

    pw, ph = 330, 380
    sheet = Image.new("RGB", (pw * 4 + 50, ph * 2 + 128), (12, 9, 18))
    draw = ImageDraw.Draw(sheet)
    tf, lf = get_font(21), get_font(13)
    draw.text((18, 14), "進化パーツ・オーラ・称号 プレビュー (自然/空間/秩序/混沌 — 4系統同時重ね装着)",
              font=tf, fill=(246, 224, 180))

    col_n = (104, 246, 155)
    col_s = (137, 162, 255)
    col_o = (255, 228, 151)
    col_c = (255, 80, 145)
    all_groups = ["NATURE", "NATURE_EXTRA", "SPACE", "ORDER", "CHAOS"]

    panels = [
        ("NATURE 芽吹き (頭側・新緑の枝角)", ["NATURE"], -26, 8, (0, 1.38, 0), 112, [col_n], "芽吹き"),
        ("SPACE 星渡り (背中・天体儀の星翼)", ["SPACE"], 148, 8, (0, 1.25, 0), 112, [col_s], "星渡り"),
        ("ORDER 白金の律 (頭後・白金金の光輪)", ["ORDER"], -28, 6, (0, 1.48, 0), 112, [col_o], "白金の律"),
        ("CHAOS 宵闇 (側頭・黒曜紅の角)", ["CHAOS"], -32, 6, (0, 1.44, 0), 112, [col_c], "宵闇"),
        ("4系統重ね FRONT (芽吹き×2 他)", all_groups, 0, 8, (0, 1.40, 0), 104, [col_n, col_s, col_o, col_c], "芽吹き ×2 · 星渡り · 白金の律 · 宵闇"),
        ("4系統重ね SIDE", all_groups, -90, 6, (0, 1.40, 0.08), 104, [col_n, col_s, col_o, col_c], ""),
        ("4系統重ね BACK", all_groups, 180, 8, (0, 1.40, 0), 104, [col_n, col_s, col_o, col_c], ""),
        ("4系統重ね 3/4", all_groups, -34, 10, (0, 1.40, 0), 104, [col_n, col_s, col_o, col_c], ""),
    ]

    for i, (label, grps, yaw, pitch, tgt, ppb, auras, ribbon) in enumerate(panels):
        scene = human + collect_evolution_quads(geo, grps)
        p = rasterize_scene(scene, tex, glow, pw, ph, yaw, pitch, tgt, ppb, aura_cols=auras)
        if ribbon:
            rd = ImageDraw.Draw(p, "RGBA")
            rw = min(pw - 18, max(78, len(ribbon) * 12 + 24))
            rx0, ry0 = (pw - rw) // 2, 18
            rd.rectangle([rx0, ry0, rx0 + rw, ry0 + 22], fill=(16, 12, 26, 200), outline=auras[0] + (230,))
            rd.text((rx0 + 10, ry0 + 3), ribbon, font=get_font(12 if len(ribbon) < 12 else 10), fill=auras[0] + (255,))
        gx = 10 + (i % 4) * (pw + 10)
        gy = 56 + (i // 4) * (ph + 28)
        sheet.paste(p, (gx, gy))
        draw.text((gx + 6, gy + ph + 4), label, font=lf, fill=(235, 198, 128))
    save_sheet(sheet, "progression_evolution_preview.png")


def render_icons_preview(icons) -> None:
    cw, ch = 228, 200
    cols = 5
    rows = 2
    sheet = Image.new("RGB", (cw * cols + 30, ch * rows + 84), (16, 14, 24))
    draw = ImageDraw.Draw(sheet)
    tf, jf, ef = get_font(20), get_font(14), get_font(11)
    draw.text((16, 14), "振り直し・ボス復活アイテム 10種アイコン (32×32 — 4倍拡大 + 1倍インベントリ表示)",
              font=tf, fill=(246, 224, 180))

    for i, (item_id, jp, en, im) in enumerate(icons):
        gx = 15 + (i % cols) * cw
        gy = 56 + (i // cols) * ch
        draw.rectangle([gx + 4, gy + 4, gx + cw - 6, gy + ch - 8], fill=(28, 24, 40), outline=(92, 76, 118))
        # 4x zoomed preview
        z4 = im.resize((128, 128), Image.Resampling.NEAREST)
        sheet.paste(z4, (gx + 16, gy + 14), z4)
        # 1x GUI slot preview
        sx, sy = gx + 162, gy + 64
        draw.rectangle([sx - 4, sy - 4, sx + 36, sy + 36], fill=(139, 139, 139), outline=(55, 55, 55))
        draw.rectangle([sx - 2, sy - 2, sx + 34, sy + 34], fill=(56, 56, 62))
        sheet.paste(im, (sx, sy), im)
        draw.text((gx + 12, gy + 144), jp, font=jf, fill=(248, 232, 186))
        draw.text((gx + 12, gy + 163), en, font=ef, fill=(196, 188, 224))
        draw.text((gx + 12, gy + 175), item_id, font=get_font(9), fill=(138, 130, 168))
    save_sheet(sheet, "progression_icons_preview.png")


def main() -> None:
    geo = build_evolution_parts()
    build_crest_png()
    icons = build_all_icons()
    render_evolution_preview(geo)
    render_icons_preview(icons)


if __name__ == "__main__":
    main()
