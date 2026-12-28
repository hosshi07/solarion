#!/usr/bin/env python3
"""High-detail asset, 3D model & preview generator for Solarion's Emerald Trade Town.

Generates:
  1. 16+ custom 32x32 architectural & shop blocks (textures, block/item models, blockstates)
  2. 4 distinct sculpted 3D merchant entity models (.geo.json + 512x512 UV + _glow.png)
  3. Recipe book default + 4 regional variants with item-property overrides
  4. 5 non-craftable utility item icons (+ animated .mcmeta & active magnet variant)
  5. 4 preview PNGs saved to solarion/build/trade_town_previews/ and artifact dir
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
TEX_BLK = ASSETS / "textures/block"
TEX_ITM = ASSETS / "textures/item"
TEX_ENT = ASSETS / "textures/entity"
MOD_BLK = ASSETS / "models/block"
MOD_ITM = ASSETS / "models/item"
MOD_ENT = ASSETS / "models/entity"
BLK_ST = ASSETS / "blockstates"

PREV_BUILD = ROOT / "build/trade_town_previews"
PREV_ART = Path(r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc\trade_town_previews")

for d in (TEX_BLK, TEX_ITM, TEX_ENT, MOD_BLK, MOD_ITM, MOD_ENT, BLK_ST, PREV_BUILD, PREV_ART):
    d.mkdir(parents=True, exist_ok=True)


def clamp(v: float, lo: float = 0.0, hi: float = 255.0) -> int:
    return int(max(lo, min(hi, round(v))))


def lerp(a: tuple[int, int, int], b: tuple[int, int, int], t: float) -> tuple[int, int, int]:
    t = max(0.0, min(1.0, t))
    return (
        clamp(a[0] + (b[0] - a[0]) * t),
        clamp(a[1] + (b[1] - a[1]) * t),
        clamp(a[2] + (b[2] - a[2]) * t),
    )


def rgba(c: tuple[int, int, int], a: int = 255) -> tuple[int, int, int, int]:
    return (clamp(c[0]), clamp(c[1]), clamp(c[2]), clamp(a))


def noise2d(x: float, y: float, seed: int = 0) -> float:
    return (
        math.sin(x * 0.71 + y * 0.43 + seed * 1.93) * 0.42
        + math.cos(x * 0.39 - y * 0.87 + seed * 2.17) * 0.34
        + math.sin((x + y) * 1.13 + seed * 0.67) * 0.24
    ) * 0.5 + 0.5


def load_font(sz: int) -> ImageFont.ImageFont:
    for fp in ("C:/Windows/Fonts/meiryo.ttc", "C:/Windows/Fonts/YuGothM.ttc", "C:/Windows/Fonts/arial.ttf"):
        if Path(fp).exists():
            try:
                return ImageFont.truetype(fp, sz)
            except OSError:
                pass
    return ImageFont.load_default()


def save_json(path: Path, data: Any) -> None:
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def save_preview(img: Image.Image, filename: str) -> None:
    img.save(PREV_BUILD / filename)
    img.save(PREV_ART / filename)


# =============================================================================
# PART 1: 32x32 TRADE TOWN ARCHITECTURAL & SHOP BLOCKS
# =============================================================================

def make_plaster_wall() -> Image.Image:
    im = Image.new("RGBA", (32, 32))
    px = im.load()
    # Warm lime plaster base with subtle trowel texture
    for y in range(32):
        for x in range(32):
            n = noise2d(x * 0.65, y * 0.65, 11)
            n2 = noise2d(x * 1.8, y * 1.8, 29)
            t = 0.5 + (n - 0.5) * 0.35 + (n2 - 0.5) * 0.14
            # Slight warm shadow near bottom & top edges
            if y < 5:
                t -= 0.10
            elif y > 26:
                t -= 0.12
            c = lerp((196, 180, 150), (242, 232, 208), t)
            px[x, y] = rgba(c)

    # Half-timber dark oak framing: outer border + horizontal mid-rail + diagonal braces
    def wood_col(x: int, y: int, horiz: bool = False) -> tuple[int, int, int, int]:
        g = noise2d(x * (0.28 if horiz else 1.7), y * (1.7 if horiz else 0.28), 7)
        c = lerp((52, 33, 20), (108, 72, 44), 0.3 + g * 0.55)
        return rgba(c)

    for y in range(32):
        for x in range(32):
            if x < 3 or x >= 29:
                px[x, y] = wood_col(x, y, False)
                if x == 3 or x == 28:
                    px[x, y] = rgba((42, 26, 15))
            elif y < 3 or y >= 29:
                px[x, y] = wood_col(x, y, True)
                if y == 3 or y == 28:
                    px[x, y] = rgba((42, 26, 15))
            elif 14 <= y <= 17:
                px[x, y] = wood_col(x, y, True)
                if y == 14:
                    px[x, y] = rgba((124, 86, 52))
                elif y == 17:
                    px[x, y] = rgba((42, 26, 15))
            # Lower diagonal half-timber braces
            elif y >= 18 and y <= 28:
                d1 = abs((x - 4) - (28 - y))
                d2 = abs((27 - x) - (28 - y))
                if d1 <= 1 or d2 <= 1:
                    px[x, y] = wood_col(x, y, False)
            # Subtle inner shadow under top beam & mid beam
            if y == 4 or y == 18:
                r, g, b, a = px[x, y]
                px[x, y] = (clamp(r * 0.80), clamp(g * 0.78), clamp(b * 0.75), a)
    # Corner oak pegs
    for cx, cy in ((1, 1), (30, 1), (1, 30), (30, 30), (1, 15), (30, 15)):
        px[cx, cy] = rgba((148, 108, 66))
    return im


def make_timber_beam() -> Image.Image:
    im = Image.new("RGBA", (32, 32))
    px = im.load()
    for y in range(32):
        for x in range(32):
            g = noise2d(x * 1.9, y * 0.25, 3)
            edge = x in (0, 31) or x in (15, 16)
            t = 0.35 + g * 0.55 - (0.20 if edge else 0.0)
            c = lerp((44, 28, 17), (104, 68, 40), t)
            if x in (1, 17):
                c = lerp(c, (132, 92, 54), 0.35)
            # Decorative brass collar bands
            if y in (4, 5, 26, 27):
                bt = 0.4 + 0.5 * math.sin(x * 0.7)
                c = lerp((132, 94, 28), (228, 184, 72), bt)
                if y in (4, 26):
                    c = lerp(c, (252, 226, 128), 0.35)
            elif y in (3, 6, 25, 28):
                c = lerp(c, (28, 18, 12), 0.45)
            px[x, y] = rgba(c)
    for rx in (3, 9, 15, 21, 27):
        px[rx, 4] = rgba((255, 240, 168))
        px[rx, 26] = rgba((255, 240, 168))
    return im


def make_timber_beam_top() -> Image.Image:
    im = Image.new("RGBA", (32, 32))
    px = im.load()
    for y in range(32):
        for x in range(32):
            d = math.hypot(x - 15.5, y - 15.5)
            ring = 0.5 + 0.5 * math.sin(d * 1.35 + noise2d(x, y, 5) * 1.4)
            c = lerp((48, 30, 18), (112, 74, 42), 0.25 + ring * 0.55)
            if x < 2 or x > 29 or y < 2 or y > 29:
                c = lerp((128, 90, 26), (224, 180, 68), 0.55)
            px[x, y] = rgba(c)
    return im


def make_stone_plinth() -> Image.Image:
    im = Image.new("RGBA", (32, 32))
    px = im.load()
    for y in range(32):
        row = y // 8
        ox = (row % 2) * 8
        for x in range(32):
            mortar = (y % 8 == 0) or ((x + ox) % 16 == 0)
            n = noise2d(x * 0.9, y * 0.9, 17)
            brick_id = row * 7 + ((x + ox) // 16) * 3
            shade = ((brick_id * 37) % 10 - 5) * 0.03
            if mortar:
                c = lerp((68, 64, 58), (94, 88, 80), n)
            else:
                t = 0.45 + (n - 0.5) * 0.35 + shade
                if y % 8 == 1 or (x + ox) % 16 == 1:
                    t += 0.16
                elif y % 8 == 7 or (x + ox) % 16 == 15:
                    t -= 0.14
                c = lerp((112, 106, 94), (176, 166, 148), t)
            # Subtle mossy bottom edge
            if y >= 27 and n > 0.52 and not mortar:
                c = lerp(c, (78, 108, 62), 0.42)
            px[x, y] = rgba(c)
    return im


def make_cobble() -> Image.Image:
    im = Image.new("RGBA", (32, 32))
    px = im.load()
    rng = random.Random(404)
    # Generate warm cobblestones via Voronoi centers (tiling torus distance)
    pts = []
    for gy in range(4):
        for gx in range(4):
            cx = gx * 8 + 4 + rng.uniform(-1.8, 1.8)
            cy = gy * 8 + 4 + rng.uniform(-1.8, 1.8)
            hue = rng.choice([
                ((108, 100, 88), (168, 156, 136)),  # warm sandstone
                ((98, 96, 94), (156, 152, 146)),    # limestone gray
                ((116, 100, 84), (178, 154, 126)),  # ochre pebble
                ((92, 92, 86), (144, 142, 128)),    # sage cobble
            ])
            pts.append((cx, cy, hue))
    for y in range(32):
        for x in range(32):
            d1, d2 = 999.0, 999.0
            best = pts[0]
            for cx, cy, hue in pts:
                dx = abs(x - cx); dx = min(dx, 32 - dx)
                dy = abs(y - cy); dy = min(dy, 32 - dy)
                d = math.hypot(dx, dy)
                if d < d1:
                    d2, d1, best = d1, d, (cx, cy, hue)
                elif d < d2:
                    d2 = d
            gap = d2 - d1
            n = noise2d(x * 1.1, y * 1.1, 21)
            if gap < 1.15:
                c = lerp((68, 64, 52), (96, 98, 68), n * 0.8)  # warm sandy-moss grout
            else:
                c0, c1 = best[2]
                dome = min(1.0, (gap - 1.15) / 2.2)
                c = lerp(c0, c1, 0.25 + dome * 0.55 + (n - 0.5) * 0.25)
            px[x, y] = rgba(c)
    return im


def make_cobble_mosaic() -> Image.Image:
    im = Image.new("RGBA", (32, 32))
    px = im.load()
    for y in range(32):
        for x in range(32):
            dx, dy = abs(x - 15.5), abs(y - 15.5)
            m = max(dx, dy)
            man = dx + dy
            n = noise2d(x * 0.9, y * 0.9, 77)
            if m >= 14.5:
                c = lerp((76, 70, 62), (124, 114, 100), n)
            elif m >= 12.2:
                # Brass frame border
                c = lerp((138, 102, 34), (232, 192, 82), 0.4 + 0.45 * math.sin((x + y) * 0.5))
            elif man <= 5.5:
                # Center emerald diamond
                c = lerp((22, 118, 76), (78, 224, 152), 0.35 + (1 - man / 6.0) * 0.65)
            elif man <= 7.5:
                c = lerp((152, 112, 38), (242, 204, 96), 0.6 + n * 0.3)
            elif abs(dx - dy) < 1.2 or dx < 1.1 or dy < 1.1:
                c = lerp((132, 126, 114), (186, 178, 160), n)
            else:
                c = lerp((168, 160, 142), (218, 210, 190), 0.35 + n * 0.45)
            # Corner emerald dots
            if (dx >= 9.5 and dy >= 9.5 and dx <= 11.5 and dy <= 11.5):
                c = lerp((24, 134, 86), (86, 232, 160), 0.5 + n * 0.4)
            px[x, y] = rgba(c)
    return im


def make_roof_tile() -> Image.Image:
    im = Image.new("RGBA", (32, 32))
    px = im.load()
    # Warm slate-terracotta scalloped shingles with deep overlap shadow
    for y in range(32):
        row = y // 8
        ox = (row % 2) * 4
        ry = y % 8
        for x in range(32):
            sx = (x + ox) % 8
            tile_id = row * 13 + ((x + ox) // 8) * 7
            tint = ((tile_id * 19) % 7 - 3) * 0.04
            n = noise2d(x * 1.1, y * 1.1, 31)
            # Scalloped curve at bottom edge of each shingle
            curve = int(round(math.sin(sx / 7.0 * math.pi) * 1.2))
            if ry == 7 or (ry == 6 and sx in (0, 7)):
                c = lerp((36, 22, 20), (62, 36, 30), n)  # deep overlap shadow
            else:
                grad = 1.0 - (ry / 7.0) * 0.35
                base_a = (98, 42, 36)   # deep clay terracotta
                base_b = (168, 76, 56)  # warm sunlit shingle
                if (tile_id % 5) == 0:
                    base_a = (76, 48, 46)
                    base_b = (132, 74, 62)
                c = lerp(base_a, base_b, 0.3 + grad * 0.5 + tint + (n - 0.5) * 0.22)
                if sx == 0:
                    c = lerp(c, (42, 24, 22), 0.45)
                elif sx == 3 and ry < 5:
                    c = lerp(c, (206, 114, 84), 0.32)
            # Tiny lichen speck on old roof tile
            if n > 0.80 and ry < 5:
                c = lerp(c, (108, 128, 78), 0.32)
            px[x, y] = rgba(c)
    return im


def make_awning(primary_dark, primary_light, stripe_dark, stripe_light, seed: int) -> Image.Image:
    im = Image.new("RGBA", (32, 32))
    px = im.load()
    for y in range(32):
        for x in range(32):
            stripe = (x // 4) % 2 == 0
            # Woven fabric micro-texture + soft pleat shading
            pleat = 0.5 + 0.5 * math.sin((x % 4) / 3.0 * math.pi)
            weave = ((x + y) % 2) * 0.06
            n = noise2d(x * 1.2, y * 1.2, seed)
            t = max(0.0, min(1.0, 0.28 + pleat * 0.48 + weave + (n - 0.5) * 0.16))
            if y < 3:
                t *= 0.82
            elif y >= 28:
                # Gold/brass decorative scallop trim hem
                if (x % 4) in (1, 2) or y == 28:
                    c = lerp((156, 114, 34), (242, 206, 98), 0.5 + n * 0.4)
                    px[x, y] = rgba(c)
                    continue
                else:
                    c = lerp((36, 28, 22), (56, 44, 34), n)
                    px[x, y] = rgba(c)
                    continue
            c = lerp(primary_dark, primary_light, t) if stripe else lerp(stripe_dark, stripe_light, t)
            px[x, y] = rgba(c)
    return im


def make_counter_textures() -> tuple[Image.Image, Image.Image]:
    top = Image.new("RGBA", (32, 32))
    tpx = top.load()
    for y in range(32):
        for x in range(32):
            g = noise2d(x * 0.35, y * 1.8, 55)
            plank = y % 8 == 0
            c = lerp((92, 56, 30), (168, 114, 64), 0.35 + g * 0.5)
            if plank:
                c = lerp(c, (42, 24, 14), 0.55)
            if x < 2 or x > 29 or y < 2 or y > 29:
                c = lerp((136, 98, 30), (222, 182, 74), 0.4 + g * 0.4)  # brass edge trim
            tpx[x, y] = rgba(c)
    side = Image.new("RGBA", (32, 32))
    spx = side.load()
    for y in range(32):
        for x in range(32):
            g = noise2d(x * 0.4, y * 1.6, 56)
            if y < 6:
                c = lerp((104, 64, 34), (176, 120, 68), 0.3 + g * 0.55)
                if y == 5:
                    c = lerp((48, 28, 14), (72, 42, 22), g)
            elif x < 4 or x > 27 or y > 27:
                c = lerp((58, 36, 20), (104, 68, 38), g)
            elif 6 <= x <= 25 and 9 <= y <= 24:
                # Recessed paneled front with emerald-brass emblem
                border = x in (6, 25) or y in (9, 24)
                if border:
                    c = lerp((138, 98, 30), (228, 184, 72), 0.55)
                elif abs(x - 15.5) + abs(y - 16.5) <= 4.0:
                    c = lerp((22, 114, 74), (84, 218, 148), 0.5 + g * 0.4)
                else:
                    c = lerp((76, 46, 24), (132, 84, 46), 0.35 + g * 0.45)
            else:
                c = lerp((64, 38, 22), (112, 72, 40), g)
            spx[x, y] = rgba(c)
    return top, side


def make_sign_texture(kind: str) -> Image.Image:
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    px = im.load()
    # Wooden framed signboard with brass corner rivets
    bg_map = {
        "consumables": ((22, 58, 42), (38, 92, 66)),
        "materials":   ((24, 38, 68), (42, 66, 112)),
        "books":       ((48, 26, 68), (82, 46, 112)),
        "utilities":   ((68, 48, 22), (116, 82, 36)),
    }
    b0, b1 = bg_map[kind]
    for y in range(2, 30):
        for x in range(1, 31):
            n = noise2d(x * 0.8, y * 0.8, 88)
            frame = x < 4 or x > 27 or y < 5 or y > 26
            if frame:
                c = lerp((56, 36, 20), (116, 76, 42), 0.35 + n * 0.5)
                if x in (4, 27) or y in (5, 26):
                    c = lerp((144, 104, 32), (236, 194, 82), 0.6)
            else:
                d = math.hypot(x - 15.5, y - 15.5) / 14.0
                c = lerp(b1, b0, min(1.0, d * 0.85))
                if (x + y) % 5 == 0:
                    c = lerp(c, (255, 255, 255), 0.04)
            px[x, y] = rgba(c)
    for rx, ry in ((2, 3), (29, 3), (2, 28), (29, 28)):
        px[rx, ry] = rgba((246, 208, 96))

    d = ImageDraw.Draw(im)
    if kind == "consumables":
        # Glowing ruby/emerald potion flask
        d.ellipse((10, 12, 21, 23), fill=(214, 48, 72, 255), outline=(248, 214, 112, 255))
        d.ellipse((12, 14, 19, 21), fill=(252, 92, 112, 255))
        d.rectangle((14, 8, 17, 13), fill=(224, 238, 246, 255), outline=(146, 172, 192, 255))
        d.rectangle((13, 6, 18, 8), fill=(168, 118, 64, 255))
        d.line([(12, 16), (14, 14)], fill=(255, 224, 228, 255), width=1)
        d.point((22, 10), fill=(120, 255, 196, 255))
        d.point((9, 12), fill=(120, 255, 196, 255))
    elif kind == "materials":
        # Silver ingot + glowing violet crystal
        d.polygon([(7, 20), (13, 14), (20, 16), (14, 22)], fill=(198, 214, 234, 255), outline=(78, 92, 118, 255))
        d.line([(10, 18), (15, 15)], fill=(250, 254, 255, 255))
        d.polygon([(19, 7), (24, 13), (22, 22), (16, 18), (15, 11)], fill=(182, 86, 244, 255), outline=(250, 218, 255, 255))
        d.polygon([(19, 9), (22, 13), (19, 18)], fill=(238, 174, 255, 255))
    elif kind == "books":
        # Open gilded tome & white feather quill
        d.polygon([(7, 11), (15, 13), (15, 23), (7, 21)], fill=(242, 232, 206, 255), outline=(218, 176, 72, 255))
        d.polygon([(24, 11), (16, 13), (16, 23), (24, 21)], fill=(228, 214, 184, 255), outline=(218, 176, 72, 255))
        d.line([(15, 13), (15, 23)], fill=(116, 72, 34, 255))
        d.line([(9, 15), (13, 16)], fill=(138, 72, 168, 255))
        d.line([(9, 18), (13, 19)], fill=(96, 68, 48, 255))
        d.line([(18, 18), (24, 7)], fill=(255, 246, 222, 255), width=2)
        d.point((24, 7), fill=(255, 212, 92, 255))
    elif kind == "utilities":
        # Warm brass lantern & leather strap
        d.rectangle((12, 9, 19, 22), fill=(255, 204, 88, 255), outline=(188, 138, 42, 255))
        d.rectangle((13, 11, 18, 20), fill=(255, 236, 148, 255))
        d.rectangle((11, 8, 20, 10), fill=(62, 54, 48, 255))
        d.rectangle((11, 21, 20, 23), fill=(62, 54, 48, 255))
        d.arc((12, 5, 19, 11), 180, 360, fill=(228, 184, 78, 255))
        d.point((15, 15), fill=(255, 255, 240, 255))
        d.point((16, 14), fill=(255, 255, 240, 255))
    return im


def make_streetlamp_textures() -> tuple[Image.Image, Image.Image]:
    iron = Image.new("RGBA", (16, 16))
    ipx = iron.load()
    for y in range(16):
        for x in range(16):
            n = noise2d(x, y, 61)
            c = lerp((28, 30, 38), (74, 78, 92), 0.35 + n * 0.45)
            if y in (0, 15) or x in (0, 15):
                c = lerp((132, 98, 34), (218, 174, 68), 0.55)
            ipx[x, y] = rgba(c)
    glass = Image.new("RGBA", (16, 16))
    gpx = glass.load()
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5) / 8.0
            c = lerp((255, 246, 196), (236, 146, 42), min(1.0, d))
            if x in (0, 15) or y in (0, 15):
                c = (54, 48, 42)
            gpx[x, y] = rgba(c, 235)
    return iron, glass


def make_spirit_light_tex() -> Image.Image:
    im = Image.new("RGBA", (16, 16))
    px = im.load()
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5) / 7.5
            c = lerp((255, 252, 224), (242, 182, 68), min(1.0, d))
            a = clamp(255 - d * 110, 80, 255)
            px[x, y] = rgba(c, a)
    return im


def generate_all_blocks() -> dict[str, Image.Image]:
    imgs: dict[str, Image.Image] = {}

    plaster = make_plaster_wall()
    beam = make_timber_beam()
    beam_top = make_timber_beam_top()
    plinth = make_stone_plinth()
    cobble = make_cobble()
    mosaic = make_cobble_mosaic()
    roof = make_roof_tile()
    awn_em = make_awning((16, 86, 56), (48, 168, 108), (196, 184, 154), (242, 234, 210), 101)
    awn_co = make_awning((22, 54, 118), (58, 114, 198), (196, 186, 162), (242, 234, 214), 102)
    awn_pl = make_awning((68, 28, 96), (132, 64, 174), (174, 134, 42), (242, 206, 98), 103)
    awn_oc = make_awning((148, 86, 22), (222, 148, 48), (24, 96, 98), (58, 164, 164), 104)
    cnt_top, cnt_side = make_counter_textures()
    s_con = make_sign_texture("consumables")
    s_mat = make_sign_texture("materials")
    s_bok = make_sign_texture("books")
    s_uti = make_sign_texture("utilities")
    lamp_iron, lamp_glass = make_streetlamp_textures()
    spirit = make_spirit_light_tex()

    to_save = {
        "trade_plaster_wall": plaster,
        "trade_timber_beam": beam,
        "trade_timber_beam_top": beam_top,
        "trade_stone_plinth": plinth,
        "trade_cobble": cobble,
        "trade_cobble_mosaic": mosaic,
        "trade_roof_tile": roof,
        "trade_awning_emerald": awn_em,
        "trade_awning_cobalt": awn_co,
        "trade_awning_plum": awn_pl,
        "trade_awning_ochre": awn_oc,
        "trade_counter_top": cnt_top,
        "trade_counter_side": cnt_side,
        "trade_sign_consumables": s_con,
        "trade_sign_materials": s_mat,
        "trade_sign_books": s_bok,
        "trade_sign_utilities": s_uti,
        "trade_streetlamp_iron": lamp_iron,
        "trade_streetlamp_glass": lamp_glass,
        "trade_spirit_light": spirit,
    }
    for name, im in to_save.items():
        im.save(TEX_BLK / f"{name}.png")
        imgs[name] = im

    # Cube-all blocks
    for b in ("trade_plaster_wall", "trade_stone_plinth", "trade_cobble", "trade_cobble_mosaic",
              "trade_roof_tile", "trade_awning_emerald", "trade_awning_cobalt",
              "trade_awning_plum", "trade_awning_ochre"):
        save_json(MOD_BLK / f"{b}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": f"solarion:block/{b}"}})
        save_json(MOD_ITM / f"{b}.json", {"parent": f"solarion:block/{b}"})
        save_json(BLK_ST / f"{b}.json", {"variants": {"": {"model": f"solarion:block/{b}"}}})

    # Timber beam (RotatedPillarBlock)
    save_json(MOD_BLK / "trade_timber_beam.json", {
        "parent": "minecraft:block/cube_column",
        "textures": {"end": "solarion:block/trade_timber_beam_top", "side": "solarion:block/trade_timber_beam"},
    })
    save_json(MOD_BLK / "trade_timber_beam_horizontal.json", {
        "parent": "minecraft:block/cube_column_horizontal",
        "textures": {"end": "solarion:block/trade_timber_beam_top", "side": "solarion:block/trade_timber_beam"},
    })
    save_json(MOD_ITM / "trade_timber_beam.json", {"parent": "solarion:block/trade_timber_beam"})
    save_json(BLK_ST / "trade_timber_beam.json", {
        "variants": {
            "axis=x": {"model": "solarion:block/trade_timber_beam_horizontal", "x": 90, "y": 90},
            "axis=y": {"model": "solarion:block/trade_timber_beam"},
            "axis=z": {"model": "solarion:block/trade_timber_beam_horizontal", "x": 90},
        }
    })

    # Roof stairs & slab
    rt = {"bottom": "solarion:block/trade_roof_tile", "top": "solarion:block/trade_roof_tile", "side": "solarion:block/trade_roof_tile"}
    save_json(MOD_BLK / "trade_roof_stairs.json", {"parent": "minecraft:block/stairs", "textures": rt})
    save_json(MOD_BLK / "trade_roof_stairs_inner.json", {"parent": "minecraft:block/inner_stairs", "textures": rt})
    save_json(MOD_BLK / "trade_roof_stairs_outer.json", {"parent": "minecraft:block/outer_stairs", "textures": rt})
    save_json(MOD_ITM / "trade_roof_stairs.json", {"parent": "solarion:block/trade_roof_stairs"})
    stair_vars = {}
    rot_map = {
        ("east", "bottom", "straight"): ("", 0, 0),
        ("west", "bottom", "straight"): ("", 0, 180),
        ("south", "bottom", "straight"): ("", 0, 90),
        ("north", "bottom", "straight"): ("", 0, 270),
        ("east", "bottom", "outer_right"): ("_outer", 0, 0),
        ("west", "bottom", "outer_right"): ("_outer", 0, 180),
        ("south", "bottom", "outer_right"): ("_outer", 0, 90),
        ("north", "bottom", "outer_right"): ("_outer", 0, 270),
        ("east", "bottom", "outer_left"): ("_outer", 0, 270),
        ("west", "bottom", "outer_left"): ("_outer", 0, 90),
        ("south", "bottom", "outer_left"): ("_outer", 0, 0),
        ("north", "bottom", "outer_left"): ("_outer", 0, 180),
        ("east", "bottom", "inner_right"): ("_inner", 0, 0),
        ("west", "bottom", "inner_right"): ("_inner", 0, 180),
        ("south", "bottom", "inner_right"): ("_inner", 0, 90),
        ("north", "bottom", "inner_right"): ("_inner", 0, 270),
        ("east", "bottom", "inner_left"): ("_inner", 0, 270),
        ("west", "bottom", "inner_left"): ("_inner", 0, 90),
        ("south", "bottom", "inner_left"): ("_inner", 0, 0),
        ("north", "bottom", "inner_left"): ("_inner", 0, 180),
        ("east", "top", "straight"): ("", 180, 0),
        ("west", "top", "straight"): ("", 180, 180),
        ("south", "top", "straight"): ("", 180, 90),
        ("north", "top", "straight"): ("", 180, 270),
        ("east", "top", "outer_right"): ("_outer", 180, 90),
        ("west", "top", "outer_right"): ("_outer", 180, 270),
        ("south", "top", "outer_right"): ("_outer", 180, 180),
        ("north", "top", "outer_right"): ("_outer", 180, 0),
        ("east", "top", "outer_left"): ("_outer", 180, 0),
        ("west", "top", "outer_left"): ("_outer", 180, 180),
        ("south", "top", "outer_left"): ("_outer", 180, 90),
        ("north", "top", "outer_left"): ("_outer", 180, 270),
        ("east", "top", "inner_right"): ("_inner", 180, 90),
        ("west", "top", "inner_right"): ("_inner", 180, 270),
        ("south", "top", "inner_right"): ("_inner", 180, 180),
        ("north", "top", "inner_right"): ("_inner", 180, 0),
        ("east", "top", "inner_left"): ("_inner", 180, 0),
        ("west", "top", "inner_left"): ("_inner", 180, 180),
        ("south", "top", "inner_left"): ("_inner", 180, 90),
        ("north", "top", "inner_left"): ("_inner", 180, 270),
    }
    for (facing, half, shape), (suf, rx, ry) in rot_map.items():
        d: dict[str, Any] = {"model": f"solarion:block/trade_roof_stairs{suf}"}
        if rx: d["x"] = rx
        if ry: d["y"] = ry
        if rx or ry: d["uvlock"] = True
        stair_vars[f"facing={facing},half={half},shape={shape}"] = d
    save_json(BLK_ST / "trade_roof_stairs.json", {"variants": stair_vars})

    save_json(MOD_BLK / "trade_roof_slab.json", {"parent": "minecraft:block/slab", "textures": rt})
    save_json(MOD_BLK / "trade_roof_slab_top.json", {"parent": "minecraft:block/slab_top", "textures": rt})
    save_json(MOD_ITM / "trade_roof_slab.json", {"parent": "solarion:block/trade_roof_slab"})
    save_json(BLK_ST / "trade_roof_slab.json", {
        "variants": {
            "type=bottom": {"model": "solarion:block/trade_roof_slab"},
            "type=top": {"model": "solarion:block/trade_roof_slab_top"},
            "type=double": {"model": "solarion:block/trade_roof_tile"},
        }
    })

    # Sculpted 3D Shop Counter (horizontal facing)
    save_json(MOD_BLK / "trade_counter.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": "solarion:block/trade_counter_side",
            "top": "solarion:block/trade_counter_top",
            "side": "solarion:block/trade_counter_side",
            "beam": "solarion:block/trade_timber_beam",
        },
        "elements": [
            # Base plinth
            {"from": [0, 0, 1], "to": [16, 2, 15], "faces": {f: {"texture": "#beam"} for f in ("north", "south", "east", "west", "up", "down")}},
            # Recessed front cabinet body
            {"from": [0, 2, 2], "to": [16, 13, 14], "faces": {
                "north": {"texture": "#side"}, "south": {"texture": "#side"},
                "east": {"texture": "#side"}, "west": {"texture": "#side"},
                "up": {"texture": "#top"}, "down": {"texture": "#beam"},
            }},
            # Overhanging carved oak countertop
            {"from": [0, 13, 0], "to": [16, 16, 16], "faces": {
                "north": {"texture": "#side", "uv": [0, 0, 16, 4]},
                "south": {"texture": "#side", "uv": [0, 0, 16, 4]},
                "east": {"texture": "#side", "uv": [0, 0, 16, 4]},
                "west": {"texture": "#side", "uv": [0, 0, 16, 4]},
                "up": {"texture": "#top"}, "down": {"texture": "#beam"},
            }},
        ],
    })
    save_json(MOD_ITM / "trade_counter.json", {"parent": "solarion:block/trade_counter"})
    save_json(BLK_ST / "trade_counter.json", {
        "variants": {
            "facing=north": {"model": "solarion:block/trade_counter"},
            "facing=south": {"model": "solarion:block/trade_counter", "y": 180},
            "facing=east": {"model": "solarion:block/trade_counter", "y": 90},
            "facing=west": {"model": "solarion:block/trade_counter", "y": 270},
        }
    })

    # 4 Sculpted 3D Hanging Shop Signs (horizontal facing, iron bracket + chains + double-sided signboard)
    for role in ("consumables", "materials", "books", "utilities"):
        bname = f"trade_sign_{role}"
        save_json(MOD_BLK / f"{bname}.json", {
            "parent": "minecraft:block/block",
            "textures": {
                "particle": f"solarion:block/{bname}",
                "face": f"solarion:block/{bname}",
                "iron": "solarion:block/trade_streetlamp_iron",
            },
            "elements": [
                # Top wrought-iron bracket bar
                {"from": [0, 14, 7], "to": [16, 15.5, 9], "faces": {f: {"texture": "#iron"} for f in ("north", "south", "east", "west", "up", "down")}},
                # Left & right iron hanging chains
                {"from": [3, 12, 7.5], "to": [4, 14, 8.5], "faces": {f: {"texture": "#iron"} for f in ("north", "south", "east", "west", "up", "down")}},
                {"from": [12, 12, 7.5], "to": [13, 14, 8.5], "faces": {f: {"texture": "#iron"} for f in ("north", "south", "east", "west", "up", "down")}},
                # Framed hanging double-sided signboard
                {"from": [1, 1, 7], "to": [15, 12, 9], "faces": {
                    "north": {"texture": "#face", "uv": [0, 0, 16, 16]},
                    "south": {"texture": "#face", "uv": [0, 0, 16, 16]},
                    "east": {"texture": "#iron"}, "west": {"texture": "#iron"},
                    "up": {"texture": "#iron"}, "down": {"texture": "#iron"},
                }},
            ],
        })
        save_json(MOD_ITM / f"{bname}.json", {"parent": f"solarion:block/{bname}"})
        save_json(BLK_ST / f"{bname}.json", {
            "variants": {
                "facing=north": {"model": f"solarion:block/{bname}"},
                "facing=south": {"model": f"solarion:block/{bname}", "y": 180},
                "facing=east": {"model": f"solarion:block/{bname}", "y": 90},
                "facing=west": {"model": f"solarion:block/{bname}", "y": 270},
            }
        })

    # Sculpted 3D Wrought-Iron Streetlamp
    save_json(MOD_BLK / "trade_streetlamp.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": "solarion:block/trade_streetlamp_iron",
            "iron": "solarion:block/trade_streetlamp_iron",
            "glass": "solarion:block/trade_streetlamp_glass",
        },
        "elements": [
            {"from": [5, 0, 5], "to": [11, 2, 11], "faces": {f: {"texture": "#iron"} for f in ("north", "south", "east", "west", "up", "down")}},
            {"from": [6.5, 2, 6.5], "to": [9.5, 6, 9.5], "faces": {f: {"texture": "#iron"} for f in ("north", "south", "east", "west", "up", "down")}},
            {"from": [4.5, 6, 4.5], "to": [11.5, 7.5, 11.5], "faces": {f: {"texture": "#iron"} for f in ("north", "south", "east", "west", "up", "down")}},
            {"from": [5, 7.5, 5], "to": [11, 13, 11], "faces": {f: {"texture": "#glass"} for f in ("north", "south", "east", "west", "up", "down")}},
            {"from": [4, 13, 4], "to": [12, 14.5, 12], "faces": {f: {"texture": "#iron"} for f in ("north", "south", "east", "west", "up", "down")}},
            {"from": [6.5, 14.5, 6.5], "to": [9.5, 16, 9.5], "faces": {f: {"texture": "#iron"} for f in ("north", "south", "east", "west", "up", "down")}},
        ],
    })
    save_json(MOD_ITM / "trade_streetlamp.json", {"parent": "solarion:block/trade_streetlamp"})
    save_json(BLK_ST / "trade_streetlamp.json", {"variants": {"": {"model": "solarion:block/trade_streetlamp"}}})

    # Floating Spirit Light orb (for Wayfarer's Lantern)
    save_json(MOD_BLK / "trade_spirit_light.json", {
        "parent": "minecraft:block/block",
        "textures": {"particle": "solarion:block/trade_spirit_light", "orb": "solarion:block/trade_spirit_light"},
        "elements": [
            {"from": [5.5, 5.5, 5.5], "to": [10.5, 10.5, 10.5], "faces": {f: {"texture": "#orb"} for f in ("north", "south", "east", "west", "up", "down")}},
        ],
    })
    save_json(BLK_ST / "trade_spirit_light.json", {"variants": {"": {"model": "solarion:block/trade_spirit_light"}}})

    return imgs


# =============================================================================
# PART 2: 4 DISTINCT SCULPTED 3D MERCHANT MODELS (512x512 UV + _glow.png)
# =============================================================================

ATLAS = 512

PAL: dict[str, tuple[tuple[int, int, int], tuple[int, int, int], tuple[int, int, int], tuple[int, int, int]]] = {
    "skin_warm":    ((162, 114, 82),  (214, 162, 124), (242, 198, 162), (255, 224, 194)),
    "skin_fair":    ((178, 134, 106), (226, 184, 154), (248, 214, 188), (255, 232, 212)),
    "skin_olive":   ((132, 92, 62),   (182, 134, 96),  (216, 168, 126), (242, 198, 158)),
    "hair_brown":   ((42, 26, 16),    (78, 48, 28),    (122, 80, 48),   (162, 112, 68)),
    "hair_auburn":  ((68, 26, 16),    (124, 48, 28),   (174, 76, 44),   (218, 116, 72)),
    "hair_silver":  ((118, 124, 138), (174, 182, 198), (222, 228, 240), (248, 250, 255)),
    "hair_dark":    ((18, 18, 26),    (36, 36, 48),    (62, 64, 82),    (98, 102, 128)),
    "emerald_coat": ((14, 58, 40),    (28, 108, 72),   (56, 158, 108),  (112, 222, 160)),
    "cream_linen":  ((162, 148, 122), (208, 194, 164), (238, 228, 204), (252, 246, 232)),
    "crimson_scarf":((96, 18, 26),    (168, 36, 44),   (218, 68, 68),   (248, 132, 114)),
    "leather_dark": ((38, 24, 16),    (74, 46, 28),    (114, 74, 46),   (156, 108, 68)),
    "leather_tan":  ((88, 54, 28),    (142, 92, 48),   (188, 132, 74),  (228, 178, 112)),
    "navy_tunic":   ((18, 28, 56),    (36, 56, 104),   (64, 92, 154),   (112, 148, 212)),
    "indigo_robe":  ((24, 18, 58),    (48, 36, 108),   (86, 66, 158),   (144, 116, 218)),
    "ochre_cloak":  ((104, 62, 18),   (168, 104, 32),  (218, 152, 56),  (250, 202, 108)),
    "teal_cloth":   ((16, 66, 72),    (32, 118, 124),  (62, 168, 174),  (124, 224, 226)),
    "gold":         ((128, 86, 18),   (204, 148, 40),  (244, 202, 86),  (255, 242, 168)),
    "brass":        ((106, 74, 24),   (174, 126, 44),  (224, 174, 72),  (252, 222, 132)),
    "silver":       ((118, 128, 144), (178, 190, 208), (224, 234, 246), (255, 255, 255)),
    "iron":         ((32, 34, 44),    (68, 74, 90),    (114, 124, 144), (168, 178, 198)),
    "potion_red":   ((148, 22, 42),   (228, 48, 74),   (255, 118, 138), (255, 222, 228)),
    "potion_cyan":  ((22, 116, 168),  (58, 198, 244),  (148, 238, 255), (236, 254, 255)),
    "potion_em":    ((20, 126, 76),   (56, 214, 132),  (148, 248, 192), (236, 255, 244)),
    "amethyst":     ((92, 34, 148),   (164, 72, 232),  (218, 146, 255), (250, 218, 255)),
    "lantern_glow": ((196, 114, 22),  (248, 188, 56),  (255, 236, 138), (255, 254, 228)),
    "book_plum":    ((68, 24, 44),    (122, 42, 76),   (174, 72, 112),  (228, 128, 162)),
    "rope":         ((92, 70, 38),    (152, 122, 68),  (198, 168, 108), (232, 208, 154)),
    "wood_dark":    ((34, 22, 14),    (68, 44, 26),    (108, 72, 42),   (144, 102, 64)),
    "bloom_gold":   ((174, 112, 28),  (244, 196, 62),  (255, 238, 142), (255, 254, 220)),
}

GLOW_TONES = {"potion_red", "potion_cyan", "potion_em", "amethyst", "lantern_glow"}


class UVPacker:
    def __init__(self) -> None:
        self.x, self.y, self.row_h = 1, 1, 0

    def alloc(self, bw: int, bh: int) -> tuple[int, int]:
        if self.x + bw + 1 > ATLAS:
            self.x = 1
            self.y += self.row_h + 1
            self.row_h = 0
        if self.y + bh + 1 > ATLAS:
            raise RuntimeError(f"UV overflow {bw}x{bh} at ({self.x},{self.y})")
        u, v = self.x, self.y
        self.x += bw + 1
        self.row_h = max(self.row_h, bh)
        return u, v


def paint_box(base: Image.Image, glow: Image.Image, u: int, v: int,
              sx: float, sy: float, sz: float, tone: str, seed: int, pattern: str = "") -> None:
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
    for fx, fy, fw, fh, fn in faces:
        bias = {"top": 0.24, "front": 0.14, "left": 0.05, "right": -0.02, "back": -0.06, "bot": -0.22}[fn]
        for py in range(fh):
            for px in range(fw):
                tx, ty = fx + px, fy + py
                if not (0 <= tx < ATLAS and 0 <= ty < ATLAS):
                    continue
                n = noise2d(px + u * 0.13, py + v * 0.11, seed)
                edge = (px == 0 or px == fw - 1 or py == 0 or py == fh - 1)
                t = max(0.0, min(1.0, 0.48 + bias + (n - 0.5) * 0.42))
                if edge and tone not in ("skin_warm", "skin_fair", "skin_olive", "cream_linen"):
                    t = min(1.0, t + 0.14) if fn == "top" else max(0.0, t - 0.14)
                col = lerp(c0, c1, t * 2.0) if t < 0.5 else lerp(c1, c2, (t - 0.5) * 2.0)
                gcol = (0, 0, 0, 0)
                if pattern == "trim" and fn in ("front", "back", "left", "right"):
                    if py >= fh - 2:
                        col = PAL["gold"][2] if (px % 2 == 0) else PAL["gold"][1]
                    elif px in (0, fw - 1) and fn == "front":
                        col = lerp(col, PAL["gold"][2], 0.45)
                elif pattern == "stitch":
                    if (px == 0 or px == fw - 1) and py % 2 == 0:
                        col = lerp(col, PAL["cream_linen"][0], 0.42)
                elif pattern == "rope":
                    col = c0 if (px + py) % 3 == 0 else (c2 if (px + py) % 3 == 2 else c1)
                elif pattern == "plaid":
                    if px % 3 == 0 or py % 3 == 0:
                        col = lerp(col, PAL["teal_cloth"][1], 0.42)
                if tone in GLOW_TONES:
                    col = lerp(col, c3, 0.42)
                    gcol = rgba(col, 225)
                bpx[tx, ty] = rgba(col)
                if gcol[3] > 0:
                    gpx[tx, ty] = gcol


def paint_merchant_face(base: Image.Image, glow: Image.Image, u: int, v: int,
                        sx: float, sy: float, sz: float, eye_col: tuple[int, int, int],
                        brow_col: tuple[int, int, int], role: str) -> None:
    dx, dy, dz = max(1, math.ceil(sx)), max(1, math.ceil(sy)), max(1, math.ceil(sz))
    fx, fy = u + dz, v + dz  # front face
    bpx = base.load()
    # Warm eyes with white sclera, pupil & specular dot
    for ex in (1, 5):
        if ex + 1 < dx and 4 < dy:
            bpx[fx + ex, fy + 3] = rgba((246, 246, 248))
            bpx[fx + ex + 1, fy + 3] = rgba(eye_col)
            bpx[fx + ex, fy + 4] = rgba((246, 246, 248))
            bpx[fx + ex + 1, fy + 4] = rgba(lerp(eye_col, (20, 16, 20), 0.55))
            if ex == 1:
                bpx[fx + ex, fy + 3] = rgba(eye_col)
                bpx[fx + ex + 1, fy + 3] = rgba((246, 246, 248))
                bpx[fx + ex, fy + 4] = rgba(lerp(eye_col, (20, 16, 20), 0.55))
                bpx[fx + ex + 1, fy + 4] = rgba((246, 246, 248))
            # Eyebrows
            bpx[fx + ex, fy + 2] = rgba(brow_col)
            bpx[fx + ex + 1, fy + 2] = rgba(brow_col)
    # Soft rosy cheeks & warm smile
    if dx >= 7 and dy >= 7:
        bpx[fx + 1, fy + 5] = rgba((224, 134, 122))
        bpx[fx + 6, fy + 5] = rgba((224, 134, 122))
        bpx[fx + 3, fy + 6] = rgba((164, 96, 78))
        bpx[fx + 4, fy + 6] = rgba((164, 96, 78))
    if role == "books" and dx >= 7 and dy >= 6:
        # Gilded spectacles frames
        for sx0 in (0, 1, 2, 5, 6, 7):
            if 0 <= sx0 < dx:
                bpx[fx + sx0, fy + 2] = rgba((244, 202, 86))
                bpx[fx + sx0, fy + 5] = rgba((244, 202, 86))
        bpx[fx + 3, fy + 3] = rgba((244, 202, 86))
        bpx[fx + 4, fy + 3] = rgba((244, 202, 86))


class GeoBuilder:
    def __init__(self, name: str) -> None:
        self.name = name
        self.packer = UVPacker()
        self.base = Image.new("RGBA", (ATLAS, ATLAS), (0, 0, 0, 0))
        self.glow = Image.new("RGBA", (ATLAS, ATLAS), (0, 0, 0, 0))
        self.parts: list[dict[str, Any]] = []
        self.pmap: dict[str, dict[str, Any]] = {}
        self.box_meta: list[tuple[str, dict[str, Any], str]] = []  # (part, box, tone)
        self.seed = 1

    def part(self, name: str, pivot: list[float], parent: str | None = None) -> None:
        p = {"name": name, "parent": parent, "pivot": pivot, "boxes": []}
        self.parts.append(p)
        self.pmap[name] = p

    def box(self, part: str, origin: list[float], size: list[float], tone: str,
            pattern: str = "", rot: tuple[list[float], str, float] | None = None,
            face: tuple[tuple[int, int, int], tuple[int, int, int], str] | None = None) -> None:
        sx, sy, sz = size
        bw = 2 * math.ceil(sz) + 2 * math.ceil(sx)
        bh = math.ceil(sz) + math.ceil(sy)
        u, v = self.packer.alloc(bw, bh)
        paint_box(self.base, self.glow, u, v, sx, sy, sz, tone, self.seed, pattern)
        if face is not None:
            paint_merchant_face(self.base, self.glow, u, v, sx, sy, sz, face[0], face[1], face[2])
        self.seed += 1
        entry: dict[str, Any] = {"origin": origin, "size": size, "uv": [u, v]}
        if rot is not None:
            entry["rotation"] = [rot[0], rot[1], rot[2]]
        self.pmap[part]["boxes"].append(entry)
        self.box_meta.append((part, entry, tone))

    def save(self) -> tuple[dict[str, Any], Image.Image, Image.Image]:
        geo = {"texture_size": [ATLAS, ATLAS], "parts": self.parts}
        save_json(MOD_ENT / f"{self.name}.geo.json", geo)
        self.base.save(TEX_ENT / f"{self.name}.png")
        self.glow.save(TEX_ENT / f"{self.name}_glow.png")
        return geo, self.base, self.glow


def add_common_body_legs(g: GeoBuilder, skin: str, tunic: str, trim: str, boot: str, belt: str) -> None:
    g.part("body", [0, 12, 0])
    g.part("head", [0, -12, 0], "body")
    g.part("left_arm", [-5.5, -10.5, 0], "body")
    g.part("right_arm", [5.5, -10.5, 0], "body")
    g.part("left_leg", [-2.2, 0, 0], "body")
    g.part("right_leg", [2.2, 0, 0], "body")

    # Core torso & layered waist skirt/coat hem
    g.box("body", [-4.4, -12, -2.5], [8.8, 12, 5.0], tunic, "trim")
    g.box("body", [-4.8, -3.2, -2.9], [9.6, 2.0, 5.8], belt, "stitch")
    g.box("body", [-1.2, -3.4, -3.25], [2.4, 2.4, 0.7], "gold")  # ornate belt buckle
    # Layered coat tails / apron skirt
    g.box("body", [-4.8, -1.2, -2.8], [9.6, 5.6, 5.6], trim, "trim")

    # Sturdy merchant boots & trousers
    g.box("left_leg", [-2.0, 0, -2.0], [4.0, 8.2, 4.0], tunic)
    g.box("left_leg", [-2.2, 7.6, -2.4], [4.4, 4.4, 4.8], boot, "stitch")
    g.box("left_leg", [-2.2, 10.6, -3.1], [4.4, 1.4, 1.2], boot)
    g.box("right_leg", [-2.0, 0, -2.0], [4.0, 8.2, 4.0], tunic)
    g.box("right_leg", [-2.2, 7.6, -2.4], [4.4, 4.4, 4.8], boot, "stitch")
    g.box("right_leg", [-2.2, 10.6, -3.1], [4.4, 1.4, 1.2], boot)

    # Arms with cuffed sleeves & warm hands
    g.box("left_arm", [-3.5, -1.5, -2.0], [4.0, 8.8, 4.0], tunic, "trim")
    g.box("left_arm", [-3.8, 5.8, -2.3], [4.6, 1.8, 4.6], trim, "stitch")
    g.box("left_arm", [-3.1, 7.5, -1.6], [3.2, 3.2, 3.2], skin)
    g.box("right_arm", [-0.5, -1.5, -2.0], [4.0, 8.8, 4.0], tunic, "trim")
    g.box("right_arm", [-0.8, 5.8, -2.3], [4.6, 1.8, 4.6], trim, "stitch")
    g.box("right_arm", [-0.1, 7.5, -1.6], [3.2, 3.2, 3.2], skin)


def build_merchant_consumables() -> tuple[dict, Image.Image, Image.Image]:
    g = GeoBuilder("merchant_consumables")
    add_common_body_legs(g, "skin_warm", "emerald_coat", "cream_linen", "leather_dark", "leather_tan")
    # Sculpted friendly apothecary head + hair + wide herbalist hat
    g.box("head", [-4, -8, -4], [8, 8, 8], "skin_warm",
          face=((34, 128, 72), (104, 52, 28), "consumables"))
    g.box("head", [-4.2, -8.3, -4.1], [8.4, 2.5, 8.4], "hair_auburn")
    g.box("head", [-4.3, -6.2, 2.2], [8.6, 5.2, 2.2], "hair_auburn")
    g.box("head", [-4.4, -6.0, -2.2], [1.1, 4.2, 5.0], "hair_auburn")
    g.box("head", [3.3, -6.0, -2.2], [1.1, 4.2, 5.0], "hair_auburn")
    # Wide-brimmed herbalist hat with crimson band & golden flower tuck
    g.box("head", [-7.2, -8.8, -7.2], [14.4, 1.1, 14.4], "emerald_coat", "trim")
    g.box("head", [-4.8, -11.4, -4.8], [9.6, 2.8, 9.6], "emerald_coat")
    g.box("head", [-5.0, -9.8, -5.0], [10.0, 1.2, 10.0], "crimson_scarf")
    g.box("head", [-3.2, -13.6, -2.8], [6.4, 2.6, 6.4], "emerald_coat", rot=([0, -12, 0], "x", -14))
    g.box("head", [3.6, -11.6, -4.2], [2.4, 2.4, 1.8], "bloom_gold")  # flower emblem on hat
    # Crimson neck scarf
    g.box("body", [-4.9, -12.4, -3.1], [9.8, 2.4, 6.2], "crimson_scarf", "stitch")
    g.box("body", [1.8, -10.8, -3.6], [2.2, 5.6, 1.1], "crimson_scarf", rot=([2.9, -10.8, -3.1], "z", -8))
    # Chest diagonal potion bandolier with 4 glowing flasks
    g.box("body", [-4.8, -10.2, -3.2], [10.0, 1.4, 0.9], "leather_dark", rot=([0, -7, -2.8], "z", 34))
    for i, (px, py, pt) in enumerate([(-2.8, -9.2, "potion_red"), (-0.8, -7.6, "potion_em"),
                                      (1.2, -6.2, "potion_cyan"), (2.8, -4.9, "potion_red")]):
        g.box("body", [px, py, -4.1], [1.4, 2.3, 1.2], pt)
        g.box("body", [px + 0.25, py - 0.6, -3.9], [0.9, 0.65, 0.8], "wood_dark")
    # Waist herb satchel & mortar pouch
    g.box("body", [-6.4, -2.2, -2.2], [2.4, 4.4, 4.4], "leather_tan", "stitch")
    g.box("body", [4.0, -2.0, -1.8], [2.2, 3.6, 3.6], "cream_linen")
    # Herbalist pack on back with bundled drying herbs & large emerald potion jar
    g.box("body", [-4.2, -10.8, 2.5], [8.4, 8.8, 3.6], "leather_tan", "stitch")
    g.box("body", [-3.4, -9.8, 6.1], [3.0, 4.2, 2.4], "potion_em")
    g.box("body", [-2.9, -10.6, 6.4], [2.0, 0.9, 1.8], "wood_dark")
    g.box("body", [0.6, -12.6, 3.4], [2.8, 4.0, 2.4], "emerald_coat")
    g.box("body", [1.0, -13.6, 3.7], [2.0, 1.4, 1.6], "bloom_gold")
    # Shoulder pads & lantern flask held in right hand
    g.box("left_arm", [-4.2, -2.0, -2.6], [4.8, 2.8, 5.2], "crimson_scarf")
    g.box("right_arm", [-0.6, -2.0, -2.6], [4.8, 2.8, 5.2], "crimson_scarf")
    g.box("right_arm", [0.2, 8.6, -4.2], [2.6, 3.0, 2.6], "potion_red")
    g.box("right_arm", [0.8, 7.6, -3.6], [1.4, 1.0, 1.4], "gold")
    return g.save()


def build_merchant_materials() -> tuple[dict, Image.Image, Image.Image]:
    g = GeoBuilder("merchant_materials")
    add_common_body_legs(g, "skin_olive", "navy_tunic", "leather_tan", "iron", "leather_dark")
    # Rugged guild quartermaster head + braided beard + brass monocular loupe
    g.box("head", [-4, -8, -4], [8, 8, 8], "skin_olive",
          face=((46, 98, 178), (64, 42, 26), "materials"))
    g.box("head", [-4.2, -8.3, -4.1], [8.4, 2.8, 8.4], "hair_brown")
    g.box("head", [-4.3, -6.2, 2.4], [8.6, 4.8, 2.0], "hair_brown")
    # Sculpted beard & mustache
    g.box("head", [-3.8, -1.6, -4.5], [7.6, 2.8, 1.6], "hair_brown")
    g.box("head", [-2.4, 0.8, -4.3], [4.8, 2.2, 1.4], "hair_brown")
    g.box("head", [-1.2, 2.2, -4.4], [2.4, 1.2, 1.5], "gold")  # beard ring!
    # Brass jeweler's cap & monocular loupe over right eye
    g.box("head", [-4.6, -10.2, -4.6], [9.2, 2.2, 9.2], "navy_tunic", "trim")
    g.box("head", [-4.6, -8.5, -5.6], [9.2, 0.9, 1.8], "leather_dark")
    g.box("head", [1.0, -5.2, -5.1], [2.6, 2.6, 1.2], "brass")
    g.box("head", [1.5, -4.7, -5.3], [1.6, 1.6, 0.6], "potion_cyan")
    # Heavy smith leather apron + shoulder straps
    g.box("body", [-4.6, -9.8, -3.1], [9.2, 12.6, 0.9], "leather_tan", "stitch")
    g.box("body", [-4.5, -12.2, -2.9], [1.6, 10.0, 5.8], "leather_dark")
    g.box("body", [2.9, -12.2, -2.9], [1.6, 10.0, 5.8], "leather_dark")
    # Heavy brass belt pouches
    g.box("body", [-6.5, -2.4, -2.2], [2.4, 4.2, 4.0], "leather_dark", "stitch")
    g.box("body", [-6.0, -2.4, -2.4], [1.4, 1.2, 0.6], "brass")
    g.box("body", [4.1, -2.4, -2.2], [2.4, 4.2, 4.0], "leather_dark", "stitch")
    g.box("body", [4.6, -2.4, -2.4], [1.4, 1.2, 0.6], "brass")
    # Reinforced iron pauldrons
    g.box("left_arm", [-4.4, -2.2, -2.6], [5.0, 3.0, 5.2], "iron")
    g.box("left_arm", [-4.6, -1.0, -2.8], [5.4, 0.8, 5.6], "brass")
    g.box("right_arm", [-0.6, -2.2, -2.6], [5.0, 3.0, 5.2], "iron")
    g.box("right_arm", [-0.8, -1.0, -2.8], [5.4, 0.8, 5.6], "brass")
    # Oversized guild crate/backpack bristling with silver ingots & glowing amethyst crystals!
    g.box("body", [-5.0, -11.4, 2.5], [10.0, 9.6, 4.8], "wood_dark", "stitch")
    g.box("body", [-5.3, -11.6, 2.4], [10.6, 1.1, 5.1], "brass")
    g.box("body", [-5.3, -2.9, 2.4], [10.6, 1.1, 5.1], "brass")
    # Silver ingots protruding from left top of pack
    g.box("body", [-4.2, -13.8, 3.2], [2.4, 3.0, 1.4], "silver", rot=([-3, -11.4, 3.9], "z", -14))
    g.box("body", [-1.6, -13.4, 4.2], [2.4, 2.8, 1.4], "gold", rot=([-0.4, -11.4, 4.9], "z", 6))
    # Glowing amethyst crystal cluster protruding from right top
    g.box("body", [1.4, -15.4, 3.6], [2.4, 5.2, 2.4], "amethyst", rot=([2.6, -11.4, 4.8], "z", 18))
    g.box("body", [2.6, -13.8, 4.8], [1.6, 3.6, 1.6], "potion_cyan", rot=([3.4, -11.4, 5.6], "x", 22))
    # Right hand holding a gleaming silver ingot / gem
    g.box("right_arm", [0.0, 8.6, -3.6], [3.0, 1.6, 2.2], "silver")
    return g.save()


def build_merchant_books() -> tuple[dict, Image.Image, Image.Image]:
    g = GeoBuilder("merchant_books")
    add_common_body_legs(g, "skin_fair", "indigo_robe", "gold", "leather_dark", "book_plum")
    # Scholar head with silver hair, gilded spectacles & academic cap with gold tassel
    g.box("head", [-4, -8, -4], [8, 8, 8], "skin_fair",
          face=((96, 56, 158), (118, 124, 138), "books"))
    g.box("head", [-4.3, -8.3, -4.1], [8.6, 2.6, 8.6], "hair_silver")
    g.box("head", [-4.4, -6.2, 2.0], [8.8, 6.2, 2.6], "hair_silver")
    g.box("head", [-4.5, -6.0, -2.0], [1.2, 4.6, 4.8], "hair_silver")
    g.box("head", [3.3, -6.0, -2.0], [1.2, 4.6, 4.8], "hair_silver")
    # Mortarboard / Archivist scholar beret with gilded tassel
    g.box("head", [-4.8, -10.8, -4.8], [9.6, 2.6, 9.6], "indigo_robe", "trim")
    g.box("head", [-6.2, -11.6, -6.2], [12.4, 1.0, 12.4], "indigo_robe", "trim", rot=([0, -11.2, 0], "y", 45))
    g.box("head", [-0.8, -12.1, -0.8], [1.6, 0.8, 1.6], "gold")
    g.box("head", [4.8, -11.0, -2.0], [1.1, 4.2, 1.1], "gold")  # dangling gold tassel
    # High embroidered archivist collar & stole
    g.box("body", [-5.0, -14.2, 0.8], [10.0, 4.0, 2.4], "indigo_robe", "trim")
    g.box("body", [-4.8, -12.6, -3.1], [2.4, 14.0, 0.9], "gold")
    g.box("body", [2.4, -12.6, -3.1], [2.4, 14.0, 0.9], "gold")
    # Longer flowing scholar robe hem
    g.box("body", [-5.0, 3.0, -3.0], [10.0, 5.2, 6.0], "indigo_robe", "trim")
    # Strapped antique leather grimoire hanging at left hip
    g.box("body", [-6.8, -2.6, -2.2], [2.4, 5.6, 4.4], "book_plum", "trim")
    g.box("body", [-7.1, -1.6, -2.4], [0.6, 3.6, 4.8], "gold")
    # Scroll tubes & gilded astrolabe disc on back
    g.box("body", [-4.2, -11.2, 2.5], [8.4, 8.2, 3.0], "book_plum", "trim")
    for sx0, rot_z in ((-3.4, -12), (-0.8, 0), (1.8, 12)):
        g.box("body", [sx0, -14.6, 3.6], [1.8, 7.6, 1.8], "cream_linen", rot=([sx0 + 0.9, -10.8, 4.5], "z", rot_z))
        g.box("body", [sx0 - 0.1, -14.8, 3.5], [2.0, 1.0, 2.0], "gold", rot=([sx0 + 0.9, -10.8, 4.5], "z", rot_z))
    # Floating glowing open recipe tome above left hand!
    g.box("left_arm", [-4.6, 7.6, -6.2], [4.8, 1.2, 3.6], "book_plum", "trim", rot=([-2.2, 8.2, -4.4], "x", -26))
    g.box("left_arm", [-4.2, 7.2, -5.9], [4.0, 0.6, 3.0], "cream_linen", rot=([-2.2, 8.2, -4.4], "x", -26))
    g.box("left_arm", [-2.4, 7.0, -5.6], [0.5, 0.8, 2.4], "amethyst", rot=([-2.2, 8.2, -4.4], "x", -26))
    # Feathered quill in right hand
    g.box("right_arm", [0.9, 6.2, -4.6], [0.8, 5.4, 0.8], "cream_linen", rot=([1.3, 8.8, -4.2], "x", -34))
    g.box("right_arm", [0.7, 4.6, -5.4], [1.2, 2.6, 0.6], "gold", rot=([1.3, 8.8, -4.2], "x", -34))
    return g.save()


def build_merchant_utilities() -> tuple[dict, Image.Image, Image.Image]:
    g = GeoBuilder("merchant_utilities")
    add_common_body_legs(g, "skin_warm", "ochre_cloak", "teal_cloth", "leather_dark", "leather_tan")
    # Cheerful wayfarer outfitter head + dark tousled hair + explorer bandana & brass goggles
    g.box("head", [-4, -8, -4], [8, 8, 8], "skin_warm",
          face=((34, 118, 128), (58, 38, 24), "utilities"))
    g.box("head", [-4.2, -8.3, -4.1], [8.4, 2.6, 8.4], "hair_dark")
    g.box("head", [-4.3, -6.2, 2.4], [8.6, 4.6, 2.0], "hair_dark")
    # Teal bandana headband & brass explorer goggles on forehead!
    g.box("head", [-4.5, -8.0, -4.5], [9.0, 1.8, 9.0], "teal_cloth", "plaid")
    g.box("head", [-3.8, -8.8, -5.2], [3.0, 2.6, 1.6], "brass")
    g.box("head", [-3.3, -8.3, -5.4], [2.0, 1.6, 0.6], "potion_cyan")
    g.box("head", [0.8, -8.8, -5.2], [3.0, 2.6, 1.6], "brass")
    g.box("head", [1.3, -8.3, -5.4], [2.0, 1.6, 0.6], "potion_cyan")
    g.box("head", [-0.9, -7.8, -5.1], [1.8, 0.9, 1.0], "leather_dark")
    # Patchwork traveler shoulder cloak
    g.box("body", [-5.4, -12.6, -3.2], [10.8, 3.0, 6.4], "teal_cloth", "plaid")
    g.box("body", [-5.2, -9.8, -3.0], [10.4, 1.4, 0.8], "leather_dark")
    # Giant overflowing tinker backpack (iconic peddler silhouette!)
    g.box("body", [-5.6, -12.4, 2.5], [11.2, 11.4, 5.8], "leather_tan", "stitch")
    g.box("body", [-6.0, -14.8, 3.2], [12.0, 3.2, 4.4], "ochre_cloak", "plaid")  # bedroll on top
    g.box("body", [-4.6, -15.0, 3.0], [1.2, 3.6, 4.8], "rope", "rope")
    g.box("body", [3.4, -15.0, 3.0], [1.2, 3.6, 4.8], "rope", "rope")
    # Side coiled rope & hanging glowing brass lantern on pack!
    g.box("body", [-7.2, -9.8, 3.4], [2.0, 4.4, 4.4], "rope", "rope")
    g.box("body", [5.2, -8.6, 4.0], [2.6, 3.4, 2.6], "lantern_glow")
    g.box("body", [4.9, -9.4, 3.7], [3.2, 0.9, 3.2], "brass")
    g.box("body", [4.9, -5.2, 3.7], [3.2, 0.9, 3.2], "brass")
    # Front compass & satchel dangling at waist
    g.box("body", [-6.4, -2.0, -2.4], [2.6, 4.4, 4.4], "leather_tan", "stitch")
    g.box("body", [-5.8, -1.6, -2.6], [1.4, 1.4, 0.6], "gold")
    g.box("body", [4.2, -1.4, -2.2], [2.2, 2.2, 1.2], "brass")
    g.box("body", [4.7, -0.9, -2.4], [1.2, 1.2, 0.6], "potion_em")
    # Brass lantern held forward in right hand
    g.box("right_arm", [0.1, 8.2, -4.6], [2.6, 3.2, 2.6], "lantern_glow")
    g.box("right_arm", [-0.2, 7.4, -4.9], [3.2, 0.9, 3.2], "iron")
    g.box("right_arm", [-0.2, 11.4, -4.9], [3.2, 0.9, 3.2], "iron")
    return g.save()


# =============================================================================
# PART 3: RECIPE BOOK (DEFAULT + 4 REGIONS) & 5 NON-CRAFTABLE UTILITY ITEMS
# =============================================================================

def draw_recipe_book(cover_dark, cover_mid, cover_light, ribbon_col, emblem: str) -> Image.Image:
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    # Book angled slightly for rich 3D silhouette
    # Shadowed lower page block
    d.polygon([(7, 23), (23, 28), (27, 23), (11, 18)], fill=(196, 182, 148, 255), outline=(88, 66, 38, 255))
    d.line([(9, 22), (24, 26)], fill=(238, 228, 198, 255), width=1)
    d.line([(10, 20), (25, 24)], fill=(216, 202, 168, 255), width=1)
    # Spine
    d.polygon([(5, 9), (11, 18), (7, 23), (4, 15)], fill=cover_dark + (255,))
    # Rich leather cover
    d.polygon([(5, 9), (19, 4), (27, 15), (12, 21)], fill=cover_mid + (255,), outline=cover_dark + (255,))
    d.polygon([(8, 10), (19, 6), (25, 14), (13, 19)], fill=cover_light + (255,))
    # Ornate gold corner filigree & border
    gold = (242, 202, 86, 255)
    d.line([(5, 9), (19, 4), (27, 15), (12, 21), (5, 9)], fill=gold, width=1)
    # Gold clasp on right edge
    d.polygon([(20, 17), (24, 16), (25, 19), (21, 20)], fill=(255, 228, 128, 255), outline=(128, 86, 22, 255))
    # Bookmark ribbon trailing down
    d.polygon([(17, 24), (20, 25), (21, 30), (18, 28), (15, 30)], fill=ribbon_col + (255,), outline=cover_dark + (255,))
    # Central region emblem
    if emblem == "meadow":
        d.ellipse((13, 9, 19, 15), fill=(255, 244, 164, 255), outline=(64, 196, 118, 255))
        d.ellipse((15, 11, 17, 13), fill=(86, 246, 158, 255))
    elif emblem == "heretic":
        d.line([(16, 8), (16, 16)], fill=(224, 232, 244, 255), width=2)
        d.line([(13, 11), (19, 11)], fill=(224, 232, 244, 255), width=2)
        d.point((16, 11), fill=(242, 58, 72, 255))
    elif emblem == "cave":
        d.polygon([(16, 7), (20, 12), (16, 17), (12, 12)], fill=(214, 132, 255, 255), outline=(252, 228, 255, 255))
    elif emblem == "temple":
        d.ellipse((12, 8, 20, 16), outline=(255, 238, 148, 255), width=2)
        d.ellipse((15, 11, 17, 13), fill=(255, 255, 240, 255))
    else:
        d.polygon([(16, 8), (19, 12), (16, 16), (13, 12)], fill=(68, 232, 146, 255), outline=(255, 242, 168, 255))
    return im


def draw_merchant_satchel() -> Image.Image:
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    # Curved shoulder strap behind
    d.arc((7, 2, 25, 20), 175, 365, fill=(78, 48, 24, 255), width=3)
    d.arc((8, 3, 24, 19), 180, 360, fill=(146, 94, 48, 255), width=1)
    # Main leather satchel body
    d.rounded_rectangle((5, 10, 27, 27), radius=4, fill=(118, 68, 32, 255), outline=(44, 24, 12, 255))
    d.rounded_rectangle((7, 12, 25, 25), radius=3, fill=(154, 92, 44, 255))
    # Overlapping flap
    d.polygon([(5, 11), (27, 11), (25, 19), (16, 21), (7, 19)], fill=(138, 80, 38, 255), outline=(48, 26, 12, 255))
    # Side gold straps & stitched hem
    d.rectangle((9, 11, 11, 25), fill=(78, 44, 20, 255))
    d.rectangle((21, 11, 23, 25), fill=(78, 44, 20, 255))
    d.rectangle((9, 18, 11, 21), fill=(242, 198, 78, 255))
    d.rectangle((21, 18, 23, 21), fill=(242, 198, 78, 255))
    # Central ornate emerald clasp
    d.rounded_rectangle((13, 17, 19, 23), radius=1, fill=(242, 202, 86, 255), outline=(108, 74, 20, 255))
    d.rectangle((15, 19, 17, 21), fill=(52, 224, 138, 255))
    return im


def draw_wayfarer_lantern_frames() -> Image.Image:
    sheet = Image.new("RGBA", (32, 32 * 4), (0, 0, 0, 0))
    for f in range(4):
        im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        d = ImageDraw.Draw(im)
        sway = (-1, 0, 1, 0)[f]
        pulse = (0, 1, 0, -1)[f]
        # Top ring & brass cap
        d.arc((12, 2, 20, 9), 180, 360, fill=(228, 182, 72, 255), width=2)
        d.polygon([(9, 9), (23, 9), (20, 6), (12, 6)], fill=(68, 56, 48, 255), outline=(228, 182, 72, 255))
        # Soft outer aura glow inside lantern frame
        d.rectangle((9, 10, 23, 25), fill=(255, 194, 68, 180 + pulse * 30), outline=(56, 46, 40, 255))
        d.rectangle((11, 12, 21, 23), fill=(255, 228, 122, 240))
        # Animated warm spirit flame core
        d.polygon([(16 + sway, 13), (19, 19), (16, 22), (13, 19)], fill=(255, 254, 224, 255))
        d.ellipse((14, 18, 18, 22), fill=(255, 255, 248, 255))
        # Wrought-iron bars
        d.line([(9, 10), (9, 25)], fill=(42, 38, 36, 255), width=2)
        d.line([(23, 10), (23, 25)], fill=(42, 38, 36, 255), width=2)
        d.line([(16, 10), (16, 25)], fill=(78, 62, 42, 160), width=1)
        # Base plate
        d.rectangle((8, 25, 24, 28), fill=(58, 48, 42, 255), outline=(228, 182, 72, 255))
        sheet.paste(im, (0, f * 32))
    return sheet


def draw_town_compass_frames() -> Image.Image:
    sheet = Image.new("RGBA", (32, 32 * 4), (0, 0, 0, 0))
    angles = (-0.55, -0.15, 0.35, -0.15)
    for f, ang in enumerate(angles):
        im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        d = ImageDraw.Draw(im)
        # Hanging ring at top
        d.ellipse((13, 2, 19, 8), outline=(238, 196, 82, 255), width=2)
        # Ornate gilded brass bezel
        d.ellipse((5, 7, 27, 29), fill=(198, 148, 42, 255), outline=(92, 62, 18, 255))
        d.ellipse((7, 9, 25, 27), fill=(242, 206, 98, 255))
        # Aged ivory dial face
        d.ellipse((9, 11, 23, 25), fill=(238, 232, 206, 255), outline=(112, 82, 36, 255))
        # Cardinal ticks
        for tx, ty in ((16, 11), (16, 25), (9, 18), (23, 18)):
            d.point((tx, ty), fill=(72, 54, 34, 255))
        # Animated emerald town needle
        cx, cy = 16, 18
        nx = cx + math.sin(ang) * 5.8
        ny = cy - math.cos(ang) * 5.8
        sx = cx - math.sin(ang) * 4.5
        sy = cy + math.cos(ang) * 4.5
        d.line([(cx, cy), (nx, ny)], fill=(28, 196, 114, 255), width=2)
        d.line([(cx, cy), (sx, sy)], fill=(182, 46, 54, 255), width=2)
        d.ellipse((15, 17, 17, 19), fill=(255, 240, 168, 255))
        sheet.paste(im, (0, f * 32))
    return sheet


def draw_miner_charm() -> Image.Image:
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    # Braided hanging cord
    d.arc((10, 2, 22, 14), 160, 380, fill=(174, 134, 62, 255), width=2)
    # Gold octagonal talisman ring
    d.polygon([(16, 6), (25, 11), (25, 21), (16, 27), (7, 21), (7, 11)],
              fill=(232, 188, 68, 255), outline=(112, 74, 18, 255))
    d.polygon([(16, 9), (22, 13), (22, 20), (16, 24), (10, 20), (10, 13)],
              fill=(22, 92, 68, 255))
    # Tiny glowing pickaxe emblem inside emerald inlay
    d.line([(12, 21), (19, 13)], fill=(196, 142, 72, 255), width=2)
    d.arc((13, 10, 22, 19), 210, 345, fill=(168, 248, 255, 255), width=2)
    d.point((16, 16), fill=(255, 252, 204, 255))
    # Bottom emerald tassel bead
    d.ellipse((14, 26, 18, 30), fill=(62, 228, 146, 255), outline=(22, 98, 62, 255))
    return im


def draw_collector_magnet(active: bool) -> Image.Image:
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    body_c = (158, 56, 228, 255) if active else (112, 54, 138, 255)
    hi_c = (224, 146, 255, 255) if active else (168, 108, 192, 255)
    tip_c = (118, 246, 255, 255) if active else (188, 202, 218, 255)
    # Ornate horseshoe lodestone
    d.arc((5, 5, 27, 29), 180, 360, fill=body_c, width=6)
    d.arc((6, 6, 26, 28), 195, 345, fill=hi_c, width=2)
    d.rectangle((5, 16, 11, 24), fill=body_c, outline=(48, 22, 62, 255))
    d.rectangle((21, 16, 27, 24), fill=body_c, outline=(48, 22, 62, 255))
    # Brass collar bands
    d.rectangle((5, 21, 11, 23), fill=(242, 198, 78, 255))
    d.rectangle((21, 21, 27, 23), fill=(242, 198, 78, 255))
    # Silver / glowing cyan magnetic tips
    d.rectangle((5, 23, 11, 27), fill=tip_c, outline=(42, 72, 92, 255))
    d.rectangle((21, 23, 27, 27), fill=tip_c, outline=(42, 72, 92, 255))
    # Top emerald clasp jewel
    d.polygon([(16, 4), (19, 8), (16, 12), (13, 8)], fill=(68, 242, 158, 255), outline=(255, 242, 168, 255))
    if active:
        # Energy arcs between poles
        d.line([(12, 26), (16, 28), (20, 26)], fill=(128, 250, 255, 220), width=1)
        d.point((16, 25), fill=(255, 255, 255, 255))
        d.point((11, 13), fill=(238, 178, 255, 255))
        d.point((21, 13), fill=(238, 178, 255, 255))
    return im


def generate_books_and_utilities() -> tuple[dict[str, Image.Image], dict[str, Image.Image]]:
    books = {
        "trade_recipe_book": draw_recipe_book((58, 34, 18), (118, 72, 36), (168, 112, 58), (38, 176, 98), "default"),
        "trade_recipe_book_meadow": draw_recipe_book((18, 68, 42), (34, 118, 72), (62, 168, 108), (242, 208, 86), "meadow"),
        "trade_recipe_book_heretic": draw_recipe_book((68, 16, 26), (128, 28, 42), (178, 48, 62), (206, 214, 228), "heretic"),
        "trade_recipe_book_cave": draw_recipe_book((46, 22, 78), (88, 42, 146), (138, 72, 206), (124, 232, 255), "cave"),
        "trade_recipe_book_temple": draw_recipe_book((128, 96, 36), (196, 162, 82), (242, 224, 168), (255, 248, 212), "temple"),
    }
    for name, im in books.items():
        im.save(TEX_ITM / f"{name}.png")
        if name != "trade_recipe_book":
            save_json(MOD_ITM / f"{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"solarion:item/{name}"}})

    save_json(MOD_ITM / "trade_recipe_book.json", {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "solarion:item/trade_recipe_book"},
        "overrides": [
            {"predicate": {"solarion:book_variant": 0.25}, "model": "solarion:item/trade_recipe_book_meadow"},
            {"predicate": {"solarion:book_variant": 0.50}, "model": "solarion:item/trade_recipe_book_heretic"},
            {"predicate": {"solarion:book_variant": 0.75}, "model": "solarion:item/trade_recipe_book_cave"},
            {"predicate": {"solarion:book_variant": 1.00}, "model": "solarion:item/trade_recipe_book_temple"},
        ],
    })

    utils: dict[str, Image.Image] = {}
    satchel = draw_merchant_satchel()
    satchel.save(TEX_ITM / "merchant_satchel.png")
    save_json(MOD_ITM / "merchant_satchel.json", {"parent": "minecraft:item/generated", "textures": {"layer0": "solarion:item/merchant_satchel"}})
    utils["merchant_satchel"] = satchel

    lantern_sheet = draw_wayfarer_lantern_frames()
    lantern_sheet.save(TEX_ITM / "wayfarer_lantern.png")
    save_json(TEX_ITM / "wayfarer_lantern.png.mcmeta", {"animation": {"frametime": 5, "interpolate": True}})
    save_json(MOD_ITM / "wayfarer_lantern.json", {"parent": "minecraft:item/generated", "textures": {"layer0": "solarion:item/wayfarer_lantern"}})
    utils["wayfarer_lantern"] = lantern_sheet.crop((0, 0, 32, 32))

    compass_sheet = draw_town_compass_frames()
    compass_sheet.save(TEX_ITM / "town_compass.png")
    save_json(TEX_ITM / "town_compass.png.mcmeta", {"animation": {"frametime": 6, "interpolate": True}})
    save_json(MOD_ITM / "town_compass.json", {"parent": "minecraft:item/generated", "textures": {"layer0": "solarion:item/town_compass"}})
    utils["town_compass"] = compass_sheet.crop((0, 0, 32, 32))

    charm = draw_miner_charm()
    charm.save(TEX_ITM / "miner_charm.png")
    save_json(MOD_ITM / "miner_charm.json", {"parent": "minecraft:item/generated", "textures": {"layer0": "solarion:item/miner_charm"}})
    utils["miner_charm"] = charm

    mag_off = draw_collector_magnet(False)
    mag_on = draw_collector_magnet(True)
    mag_off.save(TEX_ITM / "collector_magnet.png")
    mag_on.save(TEX_ITM / "collector_magnet_active.png")
    save_json(MOD_ITM / "collector_magnet_active.json", {"parent": "minecraft:item/generated", "textures": {"layer0": "solarion:item/collector_magnet_active"}})
    save_json(MOD_ITM / "collector_magnet.json", {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "solarion:item/collector_magnet"},
        "overrides": [{"predicate": {"solarion:active": 1.0}, "model": "solarion:item/collector_magnet_active"}],
    })
    utils["collector_magnet"] = mag_off
    utils["collector_magnet_active"] = mag_on

    return books, utils


# =============================================================================
# PART 4: SOFTWARE 3D PREVIEW RENDERER & 4 COMPREHENSIVE PREVIEW SHEETS
# =============================================================================

def rot_vec(v: tuple[float, float, float], axis: str, deg: float) -> tuple[float, float, float]:
    r = math.radians(deg)
    c, s = math.cos(r), math.sin(r)
    x, y, z = v
    if axis == "x":
        return (x, y * c - z * s, y * s + z * c)
    if axis == "y":
        return (x * c + z * s, y, -x * s + z * c)
    return (x * c - y * s, x * s + y * c, z)


def build_world_quads(geo: dict[str, Any], tex: Image.Image) -> list[tuple[list[tuple[float, float, float]], tuple[float, float, float], Image.Image]]:
    """Convert .geo.json into exact UV-cropped textured quads in world-ish Y-up coordinates."""
    parts_by_name = {p["name"]: p for p in geo["parts"]}

    def world_pivots(name: str) -> list[tuple[float, float, float]]:
        chain = []
        cur = parts_by_name.get(name)
        while cur is not None:
            chain.append(tuple(cur["pivot"]))
            pn = cur.get("parent")
            cur = parts_by_name.get(pn) if pn else None
        chain.reverse()
        return chain

    quads = []
    for p in geo["parts"]:
        piv_chain = world_pivots(p["name"])
        px0 = sum(c[0] for c in piv_chain)
        py0 = sum(c[1] for c in piv_chain)
        pz0 = sum(c[2] for c in piv_chain)

        for bx in p["boxes"]:
            ox, oy, oz = bx["origin"]
            sx, sy, sz = bx["size"]
            u, v = bx["uv"]
            dx, dy, dz = max(1, math.ceil(sx)), max(1, math.ceil(sy)), max(1, math.ceil(sz))
            # 8 local corners
            corners = [
                (ox,      oy,      oz),
                (ox + sx, oy,      oz),
                (ox + sx, oy + sy, oz),
                (ox,      oy + sy, oz),
                (ox,      oy,      oz + sz),
                (ox + sx, oy,      oz + sz),
                (ox + sx, oy + sy, oz + sz),
                (ox,      oy + sy, oz + sz),
            ]
            if "rotation" in bx and bx["rotation"]:
                rp, ax, deg = bx["rotation"]
                new_c = []
                for c in corners:
                    rv = rot_vec((c[0] - rp[0], c[1] - rp[1], c[2] - rp[2]), ax, deg)
                    new_c.append((rv[0] + rp[0], rv[1] + rp[1], rv[2] + rp[2]))
                corners = new_c
            # Convert to world Y-up (model Y increases downward; front is -Z)
            wc = [(c[0] + px0, -(c[1] + py0), c[2] + pz0) for c in corners]
            face_defs = [
                ([0, 1, 2, 3], (u + dz, v + dz, dx, dy)),          # front (-Z)
                ([5, 4, 7, 6], (u + dz * 2 + dx, v + dz, dx, dy)), # back (+Z)
                ([4, 0, 3, 7], (u, v + dz, dz, dy)),               # right (-X)
                ([1, 5, 6, 2], (u + dz + dx, v + dz, dz, dy)),     # left (+X)
                ([4, 5, 1, 0], (u + dz, v, dx, dz)),               # top (-Y model = +Y world)
                ([3, 2, 6, 7], (u + dz + dx, v, dx, dz)),          # bottom
            ]
            for idxs, (fu, fv, fw, fh) in face_defs:
                pts = [wc[i] for i in idxs]
                e1 = (pts[1][0] - pts[0][0], pts[1][1] - pts[0][1], pts[1][2] - pts[0][2])
                e2 = (pts[3][0] - pts[0][0], pts[3][1] - pts[0][1], pts[3][2] - pts[0][2])
                nx = e1[1] * e2[2] - e1[2] * e2[1]
                ny = e1[2] * e2[0] - e1[0] * e2[2]
                nz = e1[0] * e2[1] - e1[1] * e2[0]
                nl = math.sqrt(nx * nx + ny * ny + nz * nz) or 1.0
                crop = tex.crop((fu, fv, min(ATLAS, fu + fw), min(ATLAS, fv + fh)))
                quads.append((pts, (nx / nl, ny / nl, nz / nl), crop))
    return quads


def render_model_view(geo: dict[str, Any], tex: Image.Image, yaw_deg: float, pitch_deg: float,
                      w: int = 230, h: int = 290, scale: float = 6.2) -> Image.Image:
    im = Image.new("RGBA", (w, h), (26, 30, 42, 255))
    d = ImageDraw.Draw(im)
    # Soft studio floor pedestal line
    d.ellipse((w // 2 - 58, h - 42, w // 2 + 58, h - 16), fill=(36, 42, 58, 255), outline=(66, 74, 98, 255))

    quads = build_world_quads(geo, tex)
    draw_list = []
    # Base model center Y is around -11..-12 world units (since hip is at -12, feet at -24, head top at 0..+4)
    cy_off = -10.5
    light = (0.38, 0.72, -0.58)
    for pts, nrm, crop in quads:
        tp = []
        for p in pts:
            v = (p[0], p[1] - cy_off, p[2])
            v = rot_vec(v, "y", yaw_deg)
            v = rot_vec(v, "x", pitch_deg)
            tp.append(v)
        # Depth sort by mean Z (front is negative Z facing camera)
        z_avg = sum(p[2] for p in tp) / 4.0
        rn = rot_vec(rot_vec(nrm, "y", yaw_deg), "x", pitch_deg)
        # Simple back-face culling (camera looks toward +Z from -Z)
        if rn[2] > 0.15:
            continue
        # Directional light shading
        dot = max(0.0, -(rn[0] * light[0] + rn[1] * light[1] - rn[2] * light[2]))
        shade = 0.62 + 0.48 * dot
        # Average/sample color strip for crisp low-res preview with texture variation
        cw, ch = crop.size
        cpx = crop.load()
        # Subdivide quad into 2x2 or direct flat fill? Use exact average + inner accent pixel for super crisp block look!
        r_s = g_s = b_s = cnt = 0
        for yy in range(ch):
            for xx in range(cw):
                r, g, b, a = cpx[xx, yy]
                if a > 30:
                    r_s += r; g_s += g; b_s += b; cnt += 1
        if cnt == 0:
            continue
        avg = (clamp(r_s / cnt * shade), clamp(g_s / cnt * shade), clamp(b_s / cnt * shade), 255)
        proj = [(w * 0.5 + p[0] * scale, h * 0.52 - p[1] * scale) for p in tp]
        draw_list.append((z_avg, proj, avg, crop, shade))

    draw_list.sort(key=lambda t: -t[0])  # draw back to front (larger Z first)
    for _, proj, avg, crop, shade in draw_list:
        d.polygon(proj, fill=avg)
        # Subtle texel overlay for front/top faces so eyes/emblems show crisply!
        cw, ch = crop.size
        if cw >= 2 and ch >= 2 and cw <= 12 and ch <= 12:
            cpx = crop.load()
            for yy in range(ch):
                v0, v1 = yy / ch, (yy + 1) / ch
                for xx in range(cw):
                    u0, u1 = xx / cw, (xx + 1) / cw
                    r, g, b, a = cpx[xx, yy]
                    if a < 120:
                        continue
                    def bl(uu: float, vv: float) -> tuple[float, float]:
                        topx = proj[0][0] * (1 - uu) + proj[1][0] * uu
                        topy = proj[0][1] * (1 - uu) + proj[1][1] * uu
                        botx = proj[3][0] * (1 - uu) + proj[2][0] * uu
                        boty = proj[3][1] * (1 - uu) + proj[2][1] * uu
                        return (topx * (1 - vv) + botx * vv, topy * (1 - vv) + boty * vv)
                    sub = [bl(u0, v0), bl(u1, v0), bl(u1, v1), bl(u0, v1)]
                    d.polygon(sub, fill=(clamp(r * shade), clamp(g * shade), clamp(b * shade), 255))
        d.line(proj + [proj[0]], fill=(18, 20, 28, 120), width=1)
    return im


def make_merchants_preview(merchants: list[tuple[str, str, tuple[dict, Image.Image, Image.Image]]]) -> None:
    cw, ch = 230, 290
    pad = 16
    hdr = 52
    W = pad + 4 * (cw + pad)
    H = hdr + len(merchants) * (ch + 36) + pad
    canvas = Image.new("RGBA", (W, H), (18, 21, 30, 255))
    d = ImageDraw.Draw(canvas)
    ft, fs = load_font(20), load_font(14)
    d.text((pad, 14), "Emerald Trade Town — 4 Distinct Sculpted Merchants (Front / 3/4 / Side / Back)", fill=(246, 224, 152), font=ft)

    angles = [("FRONT", 0, 10), ("3/4 VIEW", 38, 12), ("SIDE", 90, 8), ("BACK", 180, 10)]
    for ri, (role, label, (geo, tex, _glow)) in enumerate(merchants):
        y0 = hdr + ri * (ch + 36)
        d.text((pad, y0 + 2), f"{label}  ({role})  —  {sum(len(p['boxes']) for p in geo['parts'])} boxes, 512x512 UV", fill=(214, 232, 248), font=fs)
        for ci, (aname, yaw, pitch) in enumerate(angles):
            x0 = pad + ci * (cw + pad)
            view = render_model_view(geo, tex, yaw, pitch, cw, ch, scale=6.2)
            canvas.paste(view, (x0, y0 + 24))
            d.rectangle((x0, y0 + 24, x0 + cw - 1, y0 + 24 + ch - 1), outline=(72, 84, 110))
            d.text((x0 + 8, y0 + 30), aname, fill=(238, 212, 138), font=fs)
    save_preview(canvas, "trade_town_merchants_preview.png")


def make_interiors_and_blocks_preview(blk_imgs: dict[str, Image.Image]) -> None:
    W, H = 1280, 760
    canvas = Image.new("RGBA", (W, H), (20, 23, 33, 255))
    d = ImageDraw.Draw(canvas)
    ft, fs, fx = load_font(20), load_font(14), load_font(12)
    d.text((20, 14), "Emerald Trade Town — 32x32 Custom Blocks, Hanging Shop Signs & 4 Shop Interiors", fill=(246, 224, 152), font=ft)

    # Top grid: 18 block textures scaled up cleanly to 64x64
    order = [
        ("trade_plaster_wall", "Plaster Wall"), ("trade_timber_beam", "Timber Beam"), ("trade_stone_plinth", "Stone Plinth"),
        ("trade_cobble", "Cobble"), ("trade_cobble_mosaic", "Plaza Mosaic"), ("trade_roof_tile", "Roof Tile"),
        ("trade_awning_emerald", "Awning: Cons."), ("trade_awning_cobalt", "Awning: Mat."), ("trade_awning_plum", "Awning: Book"),
        ("trade_awning_ochre", "Awning: Util."), ("trade_counter_side", "Counter Side"), ("trade_counter_top", "Counter Top"),
        ("trade_sign_consumables", "Sign: Apoth."), ("trade_sign_materials", "Sign: Guild"), ("trade_sign_books", "Sign: Script."),
        ("trade_sign_utilities", "Sign: Outfit."), ("trade_streetlamp_glass", "Lamp Glass"), ("trade_spirit_light", "Spirit Light"),
    ]
    for idx, (key, label) in enumerate(order):
        col = idx % 9
        row = idx // 9
        x0 = 24 + col * 136
        y0 = 58 + row * 102
        tile = blk_imgs[key].resize((68, 68), Image.NEAREST)
        d.rectangle((x0 - 2, y0 - 2, x0 + 70, y0 + 70), fill=(36, 40, 56), outline=(88, 98, 126))
        canvas.paste(tile, (x0, y0), tile)
        d.text((x0 - 4, y0 + 74), label, fill=(214, 224, 240), font=fx)

    # Bottom row: 4 stylized shop interior cross-sections using actual block textures
    shops = [
        ("NW: Consumables (Apothecary)", "trade_awning_emerald", "trade_sign_consumables", "Brewing Stand + Cauldron\nHerb Pots + Potion Barrels", (42, 168, 108)),
        ("NE: Materials (Guild Exchange)", "trade_awning_cobalt", "trade_sign_materials", "Anvil + Smithing Table\nOre Crates + Amethyst", (76, 134, 224)),
        ("SW: Books (Scriptorium)", "trade_awning_plum", "trade_sign_books", "Bookshelves + Lectern\nCandles + Plum Carpet", (164, 92, 214)),
        ("SE: Utilities (Outfitter)", "trade_awning_ochre", "trade_sign_utilities", "Chests + Barrels + Map Table\nHanging Lanterns + Rope", (232, 162, 58)),
    ]
    for i, (title, awn_k, sign_k, desc, acc) in enumerate(shops):
        x0 = 22 + i * 314
        y0 = 282
        sw, sh = 294, 444
        d.rectangle((x0, y0, x0 + sw, y0 + sh), fill=(28, 32, 46), outline=acc, width=2)
        d.text((x0 + 12, y0 + 10), title, fill=(252, 238, 188), font=fs)
        # Draw miniature cross-section interior using real 32x32 tiles!
        plaster = blk_imgs["trade_plaster_wall"].resize((48, 48), Image.NEAREST)
        plinth = blk_imgs["trade_stone_plinth"].resize((48, 48), Image.NEAREST)
        cobble = blk_imgs["trade_cobble"].resize((48, 48), Image.NEAREST)
        roof = blk_imgs["trade_roof_tile"].resize((48, 48), Image.NEAREST)
        awn = blk_imgs[awn_k].resize((48, 48), Image.NEAREST)
        cnt = blk_imgs["trade_counter_side"].resize((48, 48), Image.NEAREST)
        sgn = blk_imgs[sign_k].resize((68, 68), Image.NEAREST)
        beam = blk_imgs["trade_timber_beam"].resize((20, 48), Image.NEAREST)

        gx, gy = x0 + 27, y0 + 52
        # Pitched tiled roof
        for c in range(5):
            canvas.paste(roof, (gx + c * 48, gy))
        for c in range(5):
            canvas.paste(awn, (gx + c * 48, gy + 48))
        # Plaster back wall + timber posts
        for r in range(3):
            for c in range(5):
                canvas.paste(plaster, (gx + c * 48, gy + 96 + r * 48))
            canvas.paste(beam, (gx, gy + 96 + r * 48))
            canvas.paste(beam, (gx + 5 * 48 - 20, gy + 96 + r * 48))
        # Counter row inside shop
        for c in (1, 2, 3):
            canvas.paste(cnt, (gx + c * 48, gy + 96 + 2 * 48))
        # Plinth & cobblestone floor
        for c in range(5):
            canvas.paste(plinth, (gx + c * 48, gy + 96 + 3 * 48))
            canvas.paste(cobble, (gx + c * 48, gy + 96 + 4 * 48))
        # Hanging sign above front
        canvas.paste(sgn, (x0 + sw // 2 - 34, gy + 98), sgn)
        d.text((x0 + 16, y0 + 394), desc, fill=(214, 226, 244), font=fx)
    save_preview(canvas, "trade_town_interiors_and_blocks_preview.png")


def make_front_and_layout_preview(blk_imgs: dict[str, Image.Image]) -> None:
    W, H = 1280, 680
    canvas = Image.new("RGBA", (W, H), (22, 26, 38, 255))
    d = ImageDraw.Draw(canvas)
    ft, fs, fx = load_font(20), load_font(14), load_font(12)
    d.text((20, 14), "Emerald Trade Town — Front Elevation & 39x35 Overhead Layout", fill=(246, 224, 152), font=ft)

    # Left panel: Overhead architectural blueprint (39 x 35 blocks)
    ox, oy, cell = 36, 76, 15
    tw, td = 39, 35
    d.rectangle((ox - 6, oy - 6, ox + tw * cell + 6, oy + td * cell + 6), fill=(36, 48, 36), outline=(146, 168, 128), width=2)
    # Grass / Cobble main walkways
    d.rectangle((ox, oy, ox + tw * cell, oy + td * cell), fill=(62, 88, 54))
    # Main North-South & East-West cobblestone avenues
    d.rectangle((ox + 16 * cell, oy + 2 * cell, ox + 23 * cell, oy + 34 * cell), fill=(154, 144, 126))
    d.rectangle((ox + 2 * cell, oy + 14 * cell, ox + 37 * cell, oy + 21 * cell), fill=(154, 144, 126))
    # Central mosaic plaza & fountain
    d.ellipse((ox + 14 * cell, oy + 12 * cell, ox + 25 * cell, oy + 23 * cell), fill=(182, 174, 156), outline=(228, 192, 86), width=2)
    d.ellipse((ox + 17 * cell, oy + 15 * cell, ox + 22 * cell, oy + 20 * cell), fill=(64, 158, 212), outline=(168, 160, 142), width=2)
    d.ellipse((ox + 19 * cell, oy + 17 * cell, ox + 20 * cell, oy + 18 * cell), fill=(255, 224, 112))
    # 4 corner streetlamps
    for lx, ly in ((14, 12), (24, 12), (14, 22), (24, 22)):
        d.ellipse((ox + lx * cell + 2, oy + ly * cell + 2, ox + (lx + 1) * cell - 2, oy + (ly + 1) * cell - 2), fill=(255, 214, 92))
    # South Entrance Arch
    d.rectangle((ox + 16 * cell, oy + 32 * cell, ox + 23 * cell, oy + 34 * cell), fill=(104, 68, 40), outline=(228, 188, 82), width=2)
    d.text((ox + 15 * cell + 6, oy + 34 * cell + 2), "SOUTH ENTRANCE ARCH", fill=(246, 226, 158), font=fx)
    # 4 Themed Shops around the exact merchant anchors (-9,-8), (+9,-8), (-9,+8), (+9,+8)
    cx, cz = 19, 17
    shop_rects = [
        ("consumables", cx - 9, cz - 8, (42, 162, 104), "Consumables\n(-9, -8)"),
        ("materials",   cx + 9, cz - 8, (64, 118, 206), "Materials\n(+9, -8)"),
        ("books",       cx - 9, cz + 8, (148, 78, 198), "Books\n(-9, +8)"),
        ("utilities",   cx + 9, cz + 8, (224, 148, 48), "Utilities\n(+9, +8)"),
    ]
    for role, mx, mz, col, lbl in shop_rects:
        x1, y1 = ox + (mx - 5) * cell, oy + (mz - 4) * cell
        x2, y2 = ox + (mx + 6) * cell, oy + (mz + 5) * cell
        d.rectangle((x1, y1, x2, y2), fill=col, outline=(242, 232, 208), width=2)
        d.rectangle((x1 + 8, y1 + 8, x2 - 8, y2 - 8), fill=(198, 184, 156))
        # Exact merchant marker
        d.ellipse((ox + mx * cell - 4, oy + mz * cell - 4, ox + (mx + 1) * cell + 4, oy + (mz + 1) * cell + 4),
                  fill=(255, 240, 128), outline=(42, 28, 18), width=2)
        d.text((x1 + 14, y1 + 16), lbl, fill=(32, 26, 20), font=fx)
    d.text((ox + 8, oy - 26), "OVERHEAD LAYOUT (39 x 35, center=spawn+64..112)", fill=(214, 228, 246), font=fs)

    # Right panel: Stylized front facade view showing sky, Entrance Arch, Central Fountain & flanking shops
    fx0, fy0, fw, fh = 656, 76, 594, 525
    d.rectangle((fx0, fy0, fx0 + fw, fy0 + fh), fill=(116, 168, 224), outline=(146, 168, 198), width=2)
    # Warm sunlit gradient sky & rolling grass horizon
    for sy in range(fh):
        t = sy / fh
        if sy < 350:
            col = lerp((96, 152, 218), (196, 224, 244), sy / 350.0)
            d.line([(fx0 + 2, fy0 + sy), (fx0 + fw - 2, fy0 + sy)], fill=col)
        else:
            col = lerp((92, 134, 68), (58, 92, 46), (sy - 350) / 175.0)
            d.line([(fx0 + 2, fy0 + sy), (fx0 + fw - 2, fy0 + sy)], fill=col)
    # Draw flanking shop silhouettes with actual awnings & roof tiles
    def mini_shop(px: int, py: int, awn_k: str, sign_k: str, title: str) -> None:
        roof = blk_imgs["trade_roof_tile"].resize((36, 36), Image.NEAREST)
        wall = blk_imgs["trade_plaster_wall"].resize((36, 36), Image.NEAREST)
        awn = blk_imgs[awn_k].resize((36, 36), Image.NEAREST)
        plinth = blk_imgs["trade_stone_plinth"].resize((36, 36), Image.NEAREST)
        sgn = blk_imgs[sign_k].resize((42, 42), Image.NEAREST)
        for c in range(5):
            canvas.paste(roof, (px + c * 36, py))
        for c in range(1, 4):
            canvas.paste(roof, (px + c * 36, py - 24))
        for c in range(5):
            canvas.paste(awn, (px + c * 36, py + 36))
        for r in range(2):
            for c in range(5):
                canvas.paste(wall, (px + c * 36, py + 72 + r * 36))
        for c in range(5):
            canvas.paste(plinth, (px + c * 36, py + 144))
        canvas.paste(sgn, (px + 69, py + 76), sgn)
        d.text((px + 34, py + 188), title, fill=(246, 236, 198), font=fx)

    mini_shop(fx0 + 22, fy0 + 206, "trade_awning_plum", "trade_sign_books", "Books (SW)")
    mini_shop(fx0 + 392, fy0 + 206, "trade_awning_ochre", "trade_sign_utilities", "Utilities (SE)")
    # Central South Entrance Arch
    beam = blk_imgs["trade_timber_beam"].resize((32, 32), Image.NEAREST)
    roof = blk_imgs["trade_roof_tile"].resize((32, 32), Image.NEAREST)
    for r in range(4):
        canvas.paste(beam, (fx0 + 216, fy0 + 266 + r * 32))
        canvas.paste(beam, (fx0 + 344, fy0 + 266 + r * 32))
    for c in range(5):
        canvas.paste(roof, (fx0 + 216 + c * 32, fy0 + 234))
    # Glowing lanterns hanging from arch
    d.ellipse((fx0 + 240, fy0 + 276, fx0 + 258, fy0 + 298), fill=(255, 224, 108), outline=(56, 44, 34), width=2)
    d.ellipse((fx0 + 334, fy0 + 276, fx0 + 352, fy0 + 298), fill=(255, 224, 108), outline=(56, 44, 34), width=2)
    # Visible central fountain inside arch
    d.rectangle((fx0 + 264, fy0 + 362, fx0 + 328, fy0 + 394), fill=(154, 146, 132), outline=(88, 82, 74))
    d.rectangle((fx0 + 274, fy0 + 356, fx0 + 318, fy0 + 368), fill=(76, 178, 228))
    d.ellipse((fx0 + 288, fy0 + 332, fx0 + 304, fy0 + 348), fill=(255, 232, 128))
    # Cobblestone foreground road
    cob = blk_imgs["trade_cobble"].resize((48, 48), Image.NEAREST)
    for c in range(12):
        canvas.paste(cob, (fx0 + 9 + c * 48, fy0 + 422))
        canvas.paste(cob, (fx0 + 9 + c * 48, fy0 + 470))
    d.text((fx0 + 8, fy0 - 26), "TOWN FRONT VIEW (South Entrance Arch & Flanking Shops)", fill=(214, 228, 246), font=fs)
    save_preview(canvas, "trade_town_front_and_layout_preview.png")


def make_books_and_utilities_preview(books: dict[str, Image.Image], utils: dict[str, Image.Image]) -> None:
    W, H = 1120, 600
    canvas = Image.new("RGBA", (W, H), (20, 23, 33, 255))
    d = ImageDraw.Draw(canvas)
    ft, fs, fx = load_font(20), load_font(14), load_font(12)
    d.text((20, 14), "Emerald Trade Town — Recipe Books (5 Variants) & Non-Craftable Utility Items", fill=(246, 224, 152), font=ft)

    d.text((24, 58), "Regional Recipe Books (trade_recipe_book — solarion:book_variant overrides)", fill=(196, 224, 248), font=fs)
    b_labels = [
        ("trade_recipe_book", "Default\n(trade_recipe_book)"),
        ("trade_recipe_book_meadow", "Light Meadow\n(0.25)"),
        ("trade_recipe_book_heretic", "Heretic Forest\n(0.50)"),
        ("trade_recipe_book_cave", "Magic Stone Cave\n(0.75)"),
        ("trade_recipe_book_temple", "Law Temple\n(1.00)"),
    ]
    for i, (key, lbl) in enumerate(b_labels):
        x0 = 28 + i * 212
        y0 = 92
        d.rectangle((x0, y0, x0 + 188, y0 + 190), fill=(32, 36, 52), outline=(92, 104, 134))
        big = books[key].resize((112, 112), Image.NEAREST)
        canvas.paste(big, (x0 + 38, y0 + 12), big)
        # 16px inventory scale reference
        small = books[key].resize((24, 24), Image.NEAREST)
        d.rectangle((x0 + 148, y0 + 132, x0 + 178, y0 + 162), fill=(68, 72, 82), outline=(146, 152, 168))
        canvas.paste(small, (x0 + 151, y0 + 135), small)
        d.text((x0 + 12, y0 + 142), lbl, fill=(224, 232, 244), font=fx)

    d.text((24, 314), "Non-Craftable Utility Items (Exclusively sold by Utilities Merchant)", fill=(196, 224, 248), font=fs)
    u_labels = [
        ("merchant_satchel", "Merchant Satchel\n1x9 Portable Pouch"),
        ("wayfarer_lantern", "Wayfarer Lantern\nPlaces Spirit Light"),
        ("town_compass", "Town Compass\nPoints to Trade Town"),
        ("miner_charm", "Miner Charm\nHaste II + NightVis"),
        ("collector_magnet", "Collector Magnet\nOff / Inactive"),
        ("collector_magnet_active", "Collector Magnet\nOn / Active Pull"),
    ]
    for i, (key, lbl) in enumerate(u_labels):
        x0 = 24 + i * 180
        y0 = 348
        d.rectangle((x0, y0, x0 + 164, y0 + 210), fill=(32, 36, 52), outline=(104, 128, 114) if "magnet_active" in key else (92, 104, 134))
        big = utils[key].resize((104, 104), Image.NEAREST)
        canvas.paste(big, (x0 + 30, y0 + 16), big)
        small = utils[key].resize((24, 24), Image.NEAREST)
        d.rectangle((x0 + 126, y0 + 140, x0 + 156, y0 + 170), fill=(68, 72, 82), outline=(146, 152, 168))
        canvas.paste(small, (x0 + 129, y0 + 143), small)
        d.text((x0 + 10, y0 + 144), lbl, fill=(224, 232, 244), font=fx)
    save_preview(canvas, "trade_town_books_and_utilities_preview.png")


def main() -> None:
    print("Generating Trade Town 32x32 architectural blocks & props...")
    blk_imgs = generate_all_blocks()
    print("Generating 4 distinct sculpted 3D merchant models (512x512 UV + _glow.png)...")
    merchants = [
        ("consumables", "Apothecary / Consumables", build_merchant_consumables()),
        ("materials",   "Guild Quartermaster / Materials", build_merchant_materials()),
        ("books",       "Archivist / Recipe Books", build_merchant_books()),
        ("utilities",   "Wayfarer Outfitter / Utilities", build_merchant_utilities()),
    ]
    print("Generating Recipe Book (5 variants) & 5 non-craftable utility items...")
    books, utils = generate_books_and_utilities()
    print("Rendering 4 preview sheets...")
    make_merchants_preview(merchants)
    make_interiors_and_blocks_preview(blk_imgs)
    make_front_and_layout_preview(blk_imgs)
    make_books_and_utilities_preview(books, utils)
    print("DONE! Previews saved to:", PREV_BUILD, "and", PREV_ART)


if __name__ == "__main__":
    main()
