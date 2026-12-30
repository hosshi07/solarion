"""Generate all original textures, 3D JSON models, blockstates, item models,
flying grimoire entity atlas, and studio preview sheets for the World Library (世界の図書館).

Palette: Astral Ivory, Midnight Indigo-Slate, Aged Walnut, Antique Brass/Gold,
and Arcane Cyan/Amethyst accents — discrete 3-5 tone pixel art, zero blurry gradients.
"""
from __future__ import annotations

import json
import math
import os
import random
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "src" / "main" / "resources" / "assets" / "solarion"
TEX_BLOCK = RES / "textures" / "block"
TEX_ENTITY = RES / "textures" / "entity"
MODELS_BLOCK = RES / "models" / "block"
MODELS_ITEM = RES / "models" / "item"
BLOCKSTATES = RES / "blockstates"
SCRATCH = Path(r"C:\Users\tossh\.gemini\antigravity\brain\29beaf00-80b7-43be-a113-d901612868be\scratch")

for d in (TEX_BLOCK, TEX_ENTITY, MODELS_BLOCK, MODELS_ITEM, BLOCKSTATES, SCRATCH):
    d.mkdir(parents=True, exist_ok=True)

# ---------------------------------------------------------------------------
# Discrete Color Palette (RGBA)
# ---------------------------------------------------------------------------
def h(s: str, a: int = 255) -> tuple[int, int, int, int]:
    s = s.lstrip("#")
    return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), a)

# Astral Ivory
IV_HI = h("#F3EDE0")
IV_1  = h("#E4DCCB")
IV_2  = h("#CFC4AE")
IV_3  = h("#B4A78E")
IV_4  = h("#8D806A")

# Midnight Indigo-Slate
SL_HI = h("#536493")
SL_1  = h("#3A476E")
SL_2  = h("#27304E")
SL_3  = h("#1A2036")
SL_4  = h("#111525")

# Aged Walnut
WA_HI = h("#6C4834")
WA_1  = h("#533526")
WA_2  = h("#3D251A")
WA_3  = h("#2A1811")
WA_4  = h("#1C0F0A")

# Antique Brass / Gold
BR_HI = h("#F9E396")
BR_1  = h("#E2BE62")
BR_2  = h("#BC943E")
BR_3  = h("#896726")
BR_4  = h("#5C4217")

# Arcane Cyan
CY_HI = h("#E4FAFF")
CY_1  = h("#74E4FF")
CY_2  = h("#33B4E2")
CY_3  = h("#1B709E")

# Arcane Amethyst
AM_HI = h("#F1DCFF")
AM_1  = h("#C58BFF")
AM_2  = h("#8F4EDB")
AM_3  = h("#53288C")

# Parchment / Paper
PA_HI = h("#FBF3DC")
PA_1  = h("#E9DBB9")
PA_2  = h("#CBB78E")
PA_3  = h("#9C8862")

# Jewel Book Spines
BOOKS = [
    (h("#9E3042"), h("#731E2D"), h("#C94A5E"), BR_1),   # Crimson
    (h("#2B4F8C"), h("#1B3461"), h("#4775BA"), BR_HI),  # Sapphire
    (h("#286B56"), h("#194738"), h("#40967B"), BR_1),   # Emerald
    (h("#5E357D"), h("#3D2054"), h("#8552AD"), h("#D6DCE8")),  # Amethyst
    (h("#8F5A2B"), h("#633B1A"), h("#BD7B42"), BR_HI),  # Amber Leather
    (h("#2E3852"), h("#1C2336"), h("#47567A"), CY_1),   # Midnight Star
]

TRANSPARENT = (0, 0, 0, 0)

def new_img(w: int = 32, ht: int = 32, fill=TRANSPARENT) -> Image.Image:
    return Image.new("RGBA", (w, ht), fill)

def save_tex(name: str, img: Image.Image, folder: Path = TEX_BLOCK):
    img.save(folder / f"{name}.png")

def save_json(path: Path, data: dict):
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

def px(img: Image.Image, x: int, y: int, col):
    if 0 <= x < img.width and 0 <= y < img.height:
        img.putpixel((x, y), col)

def rect(img: Image.Image, x0: int, y0: int, x1: int, y1: int, col):
    d = ImageDraw.Draw(img)
    d.rectangle([x0, y0, x1, y1], fill=col)

def draw_outline_bevel(img: Image.Image, x0: int, y0: int, x1: int, y1: int, hi, mid, lo):
    d = ImageDraw.Draw(img)
    d.rectangle([x0, y0, x1, y1], fill=mid)
    d.line([x0, y0, x1, y0], fill=hi)
    d.line([x0, y0, x0, y1], fill=hi)
    d.line([x0, y1, x1, y1], fill=lo)
    d.line([x1, y0, x1, y1], fill=lo)

def add_stone_grain(img: Image.Image, rng: random.Random, palette: list, prob: float = 0.22):
    w, ht = img.size
    for y in range(ht):
        for x in range(w):
            if rng.random() < prob:
                c = rng.choice(palette)
                px(img, x, y, c)

# ---------------------------------------------------------------------------
# 1. Generate Block Textures (32x32 crisp pixel art)
# ---------------------------------------------------------------------------
def gen_ivory_stone():
    rng = random.Random(101)
    img = new_img(32, 32, IV_2)
    # Ashlar courses
    courses = [(0, 0, 15, 14), (16, 0, 31, 14), (-8, 16, 7, 30), (8, 16, 23, 30), (24, 16, 39, 30)]
    for x0, y0, x1, y1 in courses:
        base = rng.choice([IV_1, IV_2])
        for y in range(max(0, y0), min(32, y1 + 1)):
            for x in range(max(0, x0), min(32, x1 + 1)):
                if y == y0 or x == x0:
                    px(img, x, y, IV_HI)
                elif y == y1 or x == x1:
                    px(img, x, y, IV_3)
                else:
                    r = rng.random()
                    px(img, x, y, IV_HI if r < 0.08 else (IV_3 if r > 0.86 else base))
    # Mortar seams
    for x in range(32):
        px(img, x, 15, IV_4)
        px(img, x, 31, IV_4)
    for y in range(15):
        px(img, 15, y, IV_4)
        px(img, 31, y, IV_4)
    for y in range(16, 31):
        px(img, 7, y, IV_4)
        px(img, 23, y, IV_4)
    # Subtle astral brass pin dots at intersections
    for cx, cy in [(15, 15), (7, 31), (23, 31)]:
        px(img, cx, cy, BR_2)
    save_tex("library_ivory_stone", img)

def gen_ivory_brick():
    rng = random.Random(102)
    img = new_img(32, 32, IV_2)
    # Upper ivory masonry (y=0..18)
    for y in range(19):
        for x in range(32):
            r = rng.random()
            px(img, x, y, IV_HI if r < 0.1 else (IV_3 if r > 0.84 else IV_1))
    # Course joints
    for x in range(32):
        px(img, x, 9, IV_4)
    for y in range(9):
        px(img, 15, y, IV_4)
        px(img, 31, y, IV_4)
    for y in range(10, 19):
        px(img, 7, y, IV_4)
        px(img, 23, y, IV_4)
    # Brass dado molding (y=19..21)
    for x in range(32):
        px(img, x, 19, BR_HI)
        px(img, x, 20, BR_1 if x % 4 != 0 else BR_2)
        px(img, x, 21, BR_3)
    # Midnight indigo lower wainscot (y=22..31)
    for y in range(22, 32):
        for x in range(32):
            if y == 22:
                px(img, x, y, SL_HI)
            elif y == 31:
                px(img, x, y, SL_4)
            elif y in (23, 30):
                px(img, x, y, SL_1 if y == 23 else SL_3)
            else:
                panel = (x % 16) in (1, 14)
                inlay = (x % 16) in (7, 8) and y in (26, 27)
                px(img, x, y, BR_1 if inlay else (SL_3 if panel else SL_2))
    save_tex("library_ivory_brick", img)

def gen_slate_tile():
    rng = random.Random(103)
    img = new_img(32, 32, SL_2)
    # 2x2 diagonal/checkered polished slate tiles
    for ty in range(2):
        for tx in range(2):
            x0, y0 = tx * 16, ty * 16
            tone = SL_2 if (tx + ty) % 2 == 0 else SL_1
            alt = SL_3 if (tx + ty) % 2 == 0 else SL_2
            draw_outline_bevel(img, x0, y0, x0 + 15, y0 + 15, SL_HI, tone, SL_4)
            for y in range(y0 + 1, y0 + 15):
                for x in range(x0 + 1, x0 + 15):
                    r = rng.random()
                    if r < 0.08:
                        px(img, x, y, alt)
                    elif r > 0.94:
                        px(img, x, y, SL_HI)
            # Subtle inner diamond line
            d = ImageDraw.Draw(img)
            d.rectangle([x0 + 3, y0 + 3, x0 + 12, y0 + 12], outline=SL_3)
            # Gold compass corner rivets
            for cx, cy in [(x0 + 1, y0 + 1), (x0 + 14, y0 + 1), (x0 + 1, y0 + 14), (x0 + 14, y0 + 14)]:
                px(img, cx, cy, BR_2)
    # Central 4-point brass star inlay
    for d in range(-3, 4):
        px(img, 15 + d, 15, BR_1 if abs(d) <= 1 else BR_2)
        px(img, 16 + d, 16, BR_1 if abs(d) <= 1 else BR_2)
        px(img, 15, 15 + d, BR_1 if abs(d) <= 1 else BR_2)
        px(img, 16, 16 + d, BR_1 if abs(d) <= 1 else BR_2)
    for cx, cy in [(15, 15), (16, 15), (15, 16), (16, 16)]:
        px(img, cx, cy, BR_HI)
    save_tex("library_slate_tile", img)

def gen_gilded_pillar():
    # Side: fluted ivory column with antique brass caps & gold center flute
    side = new_img(32, 32, IV_1)
    for y in range(32):
        for x in range(32):
            flute = x % 4
            if flute == 0:
                c = IV_3
            elif flute == 1:
                c = IV_HI
            elif flute == 2:
                c = IV_1
            else:
                c = IV_2
            # Two gilded vertical inlay strips
            if x in (14, 17):
                c = BR_2
            elif x in (15, 16):
                c = BR_1 if (y % 8 != 0) else BR_HI
            px(side, x, y, c)
    # Top & bottom ornate capitals
    for band_y, col in [
        (0, BR_HI), (1, BR_1), (2, BR_3), (3, SL_2), (4, BR_2), (5, IV_4),
        (26, IV_4), (27, BR_2), (28, SL_2), (29, BR_3), (30, BR_1), (31, BR_HI),
    ]:
        for x in range(32):
            c = col
            if band_y in (3, 28) and x % 4 in (1, 2):
                c = BR_1
            px(side, x, band_y, c)
    save_tex("library_gilded_pillar_side", side)

    # Top: radial ivory & gold seal cap
    top = new_img(32, 32, IV_2)
    draw_outline_bevel(top, 0, 0, 31, 31, BR_HI, BR_1, BR_3)
    draw_outline_bevel(top, 3, 3, 28, 28, IV_HI, IV_1, IV_3)
    draw_outline_bevel(top, 6, 6, 25, 25, SL_HI, SL_2, SL_4)
    draw_outline_bevel(top, 9, 9, 22, 22, BR_HI, BR_2, BR_4)
    rect(top, 12, 12, 19, 19, SL_3)
    for d in (-2, -1, 0, 1, 2):
        px(top, 15 + d, 15, BR_HI)
        px(top, 16, 15 + d, BR_HI)
    rect(top, 15, 15, 16, 16, CY_1)
    save_tex("library_gilded_pillar_top", top)

def gen_carved_cornice():
    img = new_img(32, 32, IV_2)
    # Upper overhanging molding
    for x in range(32):
        px(img, x, 0, IV_HI)
        px(img, x, 1, IV_HI)
        px(img, x, 2, BR_HI)
        px(img, x, 3, BR_1)
        px(img, x, 4, BR_3)
        px(img, x, 5, SL_3)
    # Repeating miniature Gothic arches frieze (y=6..23)
    rect(img, 0, 6, 31, 23, SL_2)
    for ax in (0, 8, 16, 24):
        # Arch pillars
        rect(img, ax, 6, ax + 1, 23, IV_1)
        rect(img, ax + 7, 6, ax + 7, 23, IV_3)
        # Arch curve
        rect(img, ax + 2, 7, ax + 6, 7, BR_1)
        px(img, ax + 2, 8, BR_1)
        px(img, ax + 6, 8, BR_1)
        px(img, ax + 2, 9, BR_2)
        px(img, ax + 6, 9, BR_2)
        # Glowing cyan/gold rune inside arch
        px(img, ax + 4, 12, CY_1)
        px(img, ax + 3, 13, BR_HI)
        px(img, ax + 5, 13, BR_HI)
        px(img, ax + 4, 14, BR_1)
        px(img, ax + 4, 16, CY_2)
        px(img, ax + 4, 18, BR_1)
    # Lower dentil band (y=24..31)
    rect(img, 0, 24, 31, 25, BR_1)
    for x in range(32):
        px(img, x, 24, BR_HI)
        px(img, x, 26, IV_3)
        if x % 4 < 2:
            rect(img, x, 27, x, 30, IV_1)
        else:
            rect(img, x, 27, x, 30, IV_4)
        px(img, x, 31, SL_4)
    save_tex("library_carved_cornice", img)

def gen_carpet_indigo():
    rng = random.Random(105)
    img = new_img(32, 32, SL_2)
    for y in range(32):
        for x in range(32):
            weave = (x + y) % 2 == 0
            c = h("#232C52") if weave else h("#1B2344")
            if rng.random() < 0.08:
                c = h("#2D3866")
            px(img, x, y, c)
    # Gold embroidered outer border
    d = ImageDraw.Draw(img)
    d.rectangle([0, 0, 31, 31], outline=BR_3)
    d.rectangle([2, 2, 29, 29], outline=BR_1)
    d.rectangle([3, 3, 28, 28], outline=BR_HI)
    d.rectangle([5, 5, 26, 26], outline=h("#3C2763"))
    # Central celestial diamond & 8-point gold star
    for k in range(0, 9):
        px(img, 15 - k, 7 + k, BR_1)
        px(img, 16 + k, 7 + k, BR_1)
        px(img, 15 - k, 24 - k, BR_1)
        px(img, 16 + k, 24 - k, BR_1)
    for k in range(-5, 6):
        px(img, 15 + k, 15, BR_HI if abs(k) <= 2 else BR_2)
        px(img, 16, 15 + k, BR_HI if abs(k) <= 2 else BR_2)
    for k in (-3, -2, 2, 3):
        px(img, 15 + k, 15 + k, BR_1)
        px(img, 15 + k, 16 - k, BR_1)
    rect(img, 14, 14, 17, 17, AM_1)
    rect(img, 15, 15, 16, 16, CY_HI)
    # Corner rosettes
    for cx, cy in [(7, 7), (24, 7), (7, 24), (24, 24)]:
        px(img, cx, cy, BR_HI)
        px(img, cx + 1, cy, BR_1)
        px(img, cx - 1, cy, BR_1)
        px(img, cx, cy + 1, BR_1)
        px(img, cx, cy - 1, BR_1)
    save_tex("library_carpet_indigo", img)

def gen_stained_glass():
    img = new_img(32, 32, h("#141F4A", 190))
    # Translucent mosaic diamond panes
    for y in range(32):
        for x in range(32):
            dx, dy = abs(x - 15.5), abs(y - 15.5)
            dist = math.hypot(dx, dy)
            diag = (x + y) % 8 == 0 or (x - y) % 8 == 0
            if x in (0, 1, 30, 31) or y in (0, 1, 30, 31):
                c = BR_3 if (x in (0, 31) or y in (0, 31)) else BR_1
            elif abs(dist - 10.5) < 0.9:
                c = BR_1
            elif dist < 5.0:
                c = CY_HI if dist < 2.2 else CY_1
                c = (c[0], c[1], c[2], 225)
            elif dist < 9.8:
                c = AM_1 if ((int(math.atan2(dy, dx) * 4) + int(dist)) % 2 == 0) else h("#3D6FE0", 200)
                c = (c[0], c[1], c[2], 195)
            elif diag:
                c = h("#0F1528", 230)
            else:
                c = h("#22418A", 175) if ((x // 4 + y // 4) % 2 == 0) else h("#3B2D7A", 175)
            px(img, x, y, c)
    # Lancet vertical lead & gold corner filigree
    for y in range(32):
        px(img, 15, y, h("#0D1222", 230) if y < 6 or y > 25 else img.getpixel((15, y)))
        px(img, 16, y, h("#0D1222", 230) if y < 6 or y > 25 else img.getpixel((16, y)))
    for cx, cy in [(4, 4), (27, 4), (4, 27), (27, 27)]:
        px(img, cx, cy, CY_HI)
        px(img, cx + 1, cy, BR_HI)
        px(img, cx - 1, cy, BR_HI)
        px(img, cx, cy + 1, BR_HI)
        px(img, cx, cy - 1, BR_HI)
    save_tex("library_stained_glass", img)

def gen_dome_glass():
    rng = random.Random(107)
    img = new_img(32, 32, h("#0E1533", 205))
    # Deep night sky with gold astrolabe arcs and crisp pixel stars
    for y in range(32):
        for x in range(32):
            dist = math.hypot(x - 15.5, y - 15.5)
            if x in (0, 31) or y in (0, 31):
                px(img, x, y, BR_2)
            elif x in (1, 30) or y in (1, 30):
                px(img, x, y, BR_1)
            elif abs(dist - 12.0) < 0.7 or abs(dist - 6.5) < 0.65:
                px(img, x, y, BR_HI)
            elif rng.random() < 0.045:
                px(img, x, y, rng.choice([CY_HI, BR_HI, AM_HI]))
            else:
                band = int((x + y) / 10) % 2
                px(img, x, y, h("#141F48", 195) if band == 0 else h("#1B1942", 195))
    # Crisp 4-point constellation star
    for k in (-3, -2, -1, 0, 1, 2, 3):
        c = CY_HI if abs(k) <= 1 else (CY_1 if abs(k) == 2 else BR_HI)
        px(img, 15 + k, 15, c)
        px(img, 15, 15 + k, c)
    # Diagonal gold meridian cross
    for k in range(32):
        if k % 3 == 0:
            px(img, k, k, BR_2)
            px(img, 31 - k, k, BR_2)
    save_tex("library_dome_glass", img)

def gen_walnut_planks():
    rng = random.Random(108)
    img = new_img(32, 32, WA_2)
    # 4 horizontal plank courses with subtle grain and brass rivets
    for band in range(4):
        y0 = band * 8
        tone = WA_1 if band % 2 == 0 else WA_2
        for y in range(y0, y0 + 8):
            for x in range(32):
                if y == y0:
                    px(img, x, y, WA_HI)
                elif y == y0 + 7:
                    px(img, x, y, WA_4)
                else:
                    r = rng.random()
                    px(img, x, y, WA_HI if r < 0.05 else (WA_3 if r > 0.80 else tone))
        # Vertical joint offset
        jx = (band * 11 + 7) % 28 + 2
        for y in range(y0, y0 + 8):
            px(img, jx, y, WA_4)
        px(img, jx - 2, y0 + 2, BR_2)
        px(img, jx + 2, y0 + 5, BR_2)
    save_tex("library_walnut_planks", img)

def gen_brass_tex():
    img = new_img(32, 32, BR_2)
    for y in range(32):
        for x in range(32):
            if (x + y) % 8 == 0:
                px(img, x, y, BR_HI)
            elif (x - y) % 8 == 0:
                px(img, x, y, BR_1)
            elif x % 4 == 0 or y % 8 == 0:
                px(img, x, y, BR_3)
            else:
                px(img, x, y, BR_2)
    save_tex("library_brass_metal", img)

def gen_bookshelf_front(arcane: bool = False):
    rng = random.Random(202 if arcane else 201)
    img = new_img(32, 32, WA_3 if not arcane else SL_4)
    # Recessed dark backing behind books
    rect(img, 0, 0, 31, 31, WA_4 if not arcane else h("#0A0D1B"))
    # Outer ornate walnut frame
    rect(img, 0, 0, 31, 1, WA_HI if not arcane else SL_1)
    rect(img, 0, 30, 31, 31, WA_3 if not arcane else SL_3)
    rect(img, 0, 0, 1, 31, WA_1 if not arcane else SL_2)
    rect(img, 30, 0, 31, 31, WA_3 if not arcane else SL_3)
    # Gold corner brackets
    for cx, cy in [(0, 0), (29, 0), (0, 29), (29, 29)]:
        rect(img, cx, cy, cx + 2, cy + 2, BR_1)
        px(img, cx + 1, cy + 1, BR_HI if not arcane else CY_HI)
    # 3 shelves of varied jewel-toned grimoires
    shelf_ys = [(2, 9), (12, 19), (22, 29)]
    for si, (sy0, sy1) in enumerate(shelf_ys):
        # Shelf plank + brass lip
        if si > 0:
            rect(img, 1, sy0 - 2, 30, sy0 - 1, WA_1 if not arcane else SL_2)
            rect(img, 2, sy0 - 1, 29, sy0 - 1, BR_1 if not arcane else BR_2)
        x = 2
        while x < 29:
            bw = rng.choice([2, 3, 3, 4])
            if x + bw > 30:
                bw = 30 - x
            if bw <= 1:
                break
            bh_drop = rng.choice([0, 0, 1, 2])
            if arcane:
                col_choice = rng.choice([
                    (h("#1C2F5E"), h("#101D3D"), h("#325096"), CY_1),
                    (h("#4A2269"), h("#2D1242"), h("#7338A1"), AM_1),
                    (h("#1C4F59"), h("#10323B"), h("#2E7887"), CY_HI),
                    (h("#6E243B"), h("#471324"), h("#9E3858"), BR_HI),
                ])
            else:
                col_choice = rng.choice(BOOKS)
            mid, dark, hi, trim = col_choice
            by0 = sy0 + bh_drop
            rect(img, x, by0, x + bw - 1, sy1, mid)
            for y in range(by0, sy1 + 1):
                px(img, x, y, hi)
                px(img, x + bw - 1, y, dark)
            # Spine gold bands & glowing runes
            if sy1 - by0 >= 4:
                rect(img, x, by0 + 1, x + bw - 1, by0 + 1, trim)
                rect(img, x, sy1 - 1, x + bw - 1, sy1 - 1, trim)
            if arcane and bw >= 2 and sy1 - by0 >= 5:
                px(img, x + bw // 2, (by0 + sy1) // 2, rng.choice([CY_HI, AM_HI, BR_HI]))
                px(img, x + bw // 2, (by0 + sy1) // 2 - 1, rng.choice([CY_1, AM_1]))
            x += bw + (1 if rng.random() < 0.16 else 0)
    save_tex("library_arcane_bookshelf_front" if arcane else "library_bookshelf_front", img)

def gen_rune_floor_lamp():
    img = new_img(32, 32, SL_2)
    draw_outline_bevel(img, 0, 0, 31, 31, BR_HI, BR_2, BR_4)
    draw_outline_bevel(img, 2, 2, 29, 29, SL_HI, SL_3, SL_4)
    # Glowing arcane crystal lattice inside
    rect(img, 4, 4, 27, 27, CY_3)
    rect(img, 6, 6, 25, 25, CY_2)
    rect(img, 9, 9, 22, 22, CY_1)
    rect(img, 12, 12, 19, 19, CY_HI)
    # Crisp brass filigree cross-grille
    d = ImageDraw.Draw(img)
    d.line([0, 15, 31, 15], fill=BR_1, width=2)
    d.line([15, 0, 15, 31], fill=BR_1, width=2)
    d.polygon([(15, 4), (27, 15), (15, 27), (4, 15)], outline=BR_HI)
    rect(img, 13, 13, 18, 18, BR_HI)
    rect(img, 14, 14, 17, 17, CY_HI)
    save_tex("library_rune_floor_lamp", img)

def gen_sigil_floor():
    img = new_img(32, 32, SL_3)
    draw_outline_bevel(img, 0, 0, 31, 31, BR_HI, BR_2, BR_4)
    d = ImageDraw.Draw(img)
    # Outer inscribed ring
    d.ellipse([2, 2, 29, 29], outline=BR_1, width=2)
    d.ellipse([5, 5, 26, 26], outline=CY_1, width=1)
    # Inscribed square + rotated diamond = 8-point arcane seal
    d.rectangle([7, 7, 24, 24], outline=BR_HI)
    d.polygon([(15.5, 4), (27, 15.5), (15.5, 27), (4, 15.5)], outline=AM_1)
    # Glowing rune ticks around rim
    for ang_deg in range(0, 360, 30):
        a = math.radians(ang_deg)
        rx = int(round(15.5 + 11.5 * math.cos(a)))
        ry = int(round(15.5 + 11.5 * math.sin(a)))
        px(img, rx, ry, CY_HI if ang_deg % 60 == 0 else BR_HI)
    # Center radiant star
    d.ellipse([11, 11, 20, 20], fill=SL_4, outline=BR_1)
    for k in (-3, -2, -1, 0, 1, 2, 3):
        px(img, 15 + k, 15, CY_1 if abs(k) <= 2 else BR_HI)
        px(img, 15, 15 + k, CY_1 if abs(k) <= 2 else BR_HI)
    rect(img, 14, 14, 17, 17, CY_HI)
    save_tex("library_sigil_floor", img)

def gen_decor_atlas():
    """Shared crisp pixel-art textures for 3D sculpted objects (lantern, candelabra, lectern, orrery, books)."""
    # Star crystal glowing core texture
    crys = new_img(16, 16, CY_2)
    draw_outline_bevel(crys, 0, 0, 15, 15, CY_HI, CY_1, CY_3)
    rect(crys, 3, 3, 12, 12, CY_1)
    rect(crys, 5, 5, 10, 10, CY_HI)
    for k in range(16):
        px(crys, k, 0, BR_HI)
        px(crys, k, 15, BR_2)
    save_tex("library_star_core", crys)

    # Arcane flame texture (gold-cyan crisp pixel flame)
    fl = new_img(16, 16, CY_2)
    rect(fl, 0, 0, 15, 15, CY_2)
    rect(fl, 2, 2, 13, 13, CY_1)
    rect(fl, 4, 4, 11, 12, CY_HI)
    rect(fl, 6, 7, 9, 13, BR_HI)
    save_tex("library_arcane_flame", fl)

    # Open grimoire parchment page texture with gold/cyan runes
    pg = new_img(16, 16, PA_1)
    draw_outline_bevel(pg, 0, 0, 15, 15, PA_HI, PA_1, PA_2)
    for y in (3, 5, 7, 9, 11, 13):
        rect(pg, 2, y, 13, y, PA_3 if y % 4 != 3 else CY_2)
    # Illuminated gold drop-cap
    rect(pg, 2, 2, 5, 5, BR_1)
    rect(pg, 3, 3, 4, 4, AM_1)
    save_tex("library_grimoire_page", pg)

    # Jewel book cover texture (sapphire & antique gold filigree)
    cov = new_img(16, 16, h("#233E7A"))
    draw_outline_bevel(cov, 0, 0, 15, 15, BR_HI, h("#233E7A"), h("#14254F"))
    d = ImageDraw.Draw(cov)
    d.rectangle([2, 2, 13, 13], outline=BR_1)
    d.polygon([(7.5, 4), (11, 7.5), (7.5, 11), (4, 7.5)], fill=BR_1, outline=BR_HI)
    rect(cov, 7, 7, 8, 8, CY_HI)
    save_tex("library_grimoire_cover", cov)

    # Crimson & amethyst alternate book cover for book stacks
    cov2 = new_img(16, 16, h("#6E233A"))
    draw_outline_bevel(cov2, 0, 0, 15, 15, BR_HI, h("#6E233A"), h("#421221"))
    d = ImageDraw.Draw(cov2)
    d.rectangle([2, 2, 13, 13], outline=BR_1)
    rect(cov2, 6, 5, 9, 10, AM_1)
    rect(cov2, 7, 6, 8, 9, AM_HI)
    save_tex("library_book_cover_crimson", cov2)

def gen_flying_grimoire_atlas():
    """64x32 pixel-art atlas for client-rendered 3D flying open grimoires (4 colorways + glow)."""
    img = new_img(64, 32, TRANSPARENT)
    glow = new_img(64, 32, TRANSPARENT)
    colorways = [
        (h("#223F7D"), h("#142752"), h("#3A66B8"), CY_1, CY_HI),    # Sapphire-Cyan
        (h("#4E2575"), h("#30134D"), h("#7B42B0"), AM_1, AM_HI),    # Amethyst
        (h("#205C4B"), h("#12382D"), h("#348C72"), BR_1, BR_HI),    # Emerald-Gold
        (h("#78253B"), h("#4A1422"), h("#AD3B59"), BR_1, CY_HI),    # Crimson-Star
    ]
    for i, (mid, dark, hi, rune, gem) in enumerate(colorways):
        ox = i * 16
        # Top half (y=0..15): leather cover with gold filigree & central gem
        rect(img, ox, 0, ox + 15, 15, mid)
        d = ImageDraw.Draw(img)
        d.rectangle([ox, 0, ox + 15, 15], outline=BR_2)
        d.rectangle([ox + 1, 1, ox + 14, 14], outline=BR_1)
        d.line([ox + 2, 2, ox + 13, 2], fill=hi)
        # Gold corner clasps
        for cx, cy in [(ox + 1, 1), (ox + 13, 1), (ox + 1, 13), (ox + 13, 13)]:
            rect(img, cx, cy, cx + 1, cy + 1, BR_HI)
        # Center arcane diamond emblem
        d.polygon([(ox + 7.5, 4), (ox + 11, 7.5), (ox + 7.5, 11), (ox + 4, 7.5)], fill=dark, outline=BR_HI)
        rect(img, ox + 7, 7, ox + 8, 8, gem)
        # Emissive glow on gem + diamond ticks
        rect(glow, ox + 7, 7, ox + 8, 8, gem)
        px(glow, ox + 7, 4, rune)
        px(glow, ox + 7, 11, rune)
        px(glow, ox + 4, 7, rune)
        px(glow, ox + 11, 7, rune)

        # Bottom half (y=16..31): open parchment page with glowing rune lines
        rect(img, ox, 16, ox + 15, 31, PA_1)
        d.rectangle([ox, 16, ox + 15, 31], outline=PA_2)
        for ry in (19, 21, 23, 25, 27, 29):
            rect(img, ox + 2, ry, ox + 13, ry, PA_3)
        # Glowing rune circle diagram on page
        d.ellipse([ox + 4, 19, ox + 11, 26], outline=rune)
        rect(img, ox + 7, 22, ox + 8, 23, gem)
        d_g = ImageDraw.Draw(glow)
        d_g.ellipse([ox + 4, 19, ox + 11, 26], outline=(rune[0], rune[1], rune[2], 220))
        rect(glow, ox + 7, 22, ox + 8, 23, gem)

    save_tex("library_flying_grimoire", img, TEX_ENTITY)
    save_tex("library_flying_grimoire_glow", glow, TEX_ENTITY)

# ---------------------------------------------------------------------------
# 2. 3D Block Model Helper
# ---------------------------------------------------------------------------
def el(frm, to, tex_map, rot=None, shade=True):
    d = {"from": frm, "to": to, "faces": {}}
    for f, uv in tex_map.items():
        if isinstance(uv, str):
            d["faces"][f] = {"texture": f"#{uv}"}
        else:
            d["faces"][f] = {"uv": uv[1], "texture": f"#{uv[0]}"}
    if rot is not None:
        d["rotation"] = rot
    if not shade:
        d["shade"] = False
    return d

def box_all(frm, to, tex: str, rot=None, shade=True):
    return el(frm, to, {f: tex for f in ("north", "south", "east", "west", "up", "down")}, rot=rot, shade=shade)

def write_item_parent(name: str, parent_model: str):
    save_json(MODELS_ITEM / f"{name}.json", {"parent": f"solarion:block/{parent_model}"})

def write_simple_cube(name: str, tex: str | None = None):
    t = tex or name
    save_json(MODELS_BLOCK / f"{name}.json", {
        "parent": "minecraft:block/cube_all",
        "textures": {"all": f"solarion:block/{t}"},
    })
    save_json(BLOCKSTATES / f"{name}.json", {"variants": {"": {"model": f"solarion:block/{name}"}}})
    write_item_parent(name, name)

def write_cube_bottom_top(name: str, top_tex: str, bottom_tex: str, side_tex: str):
    save_json(MODELS_BLOCK / f"{name}.json", {
        "parent": "minecraft:block/cube_bottom_top",
        "textures": {
            "top": f"solarion:block/{top_tex}",
            "bottom": f"solarion:block/{bottom_tex}",
            "side": f"solarion:block/{side_tex}",
        },
    })
    save_json(BLOCKSTATES / f"{name}.json", {"variants": {"": {"model": f"solarion:block/{name}"}}})
    write_item_parent(name, name)

def write_pillar(name: str):
    save_json(MODELS_BLOCK / f"{name}.json", {
        "parent": "minecraft:block/cube_column",
        "textures": {"end": f"solarion:block/{name}_top", "side": f"solarion:block/{name}_side"},
    })
    save_json(MODELS_BLOCK / f"{name}_horizontal.json", {
        "parent": "minecraft:block/cube_column_horizontal",
        "textures": {"end": f"solarion:block/{name}_top", "side": f"solarion:block/{name}_side"},
    })
    save_json(BLOCKSTATES / f"{name}.json", {
        "variants": {
            "axis=x": {"model": f"solarion:block/{name}_horizontal", "x": 90, "y": 90},
            "axis=y": {"model": f"solarion:block/{name}"},
            "axis=z": {"model": f"solarion:block/{name}_horizontal", "x": 90},
        }
    })
    write_item_parent(name, name)

def write_stairs(name: str, tex: str):
    for suffix, parent in [("", "stairs"), ("_inner", "inner_stairs"), ("_outer", "outer_stairs")]:
        save_json(MODELS_BLOCK / f"{name}{suffix}.json", {
            "parent": f"minecraft:block/{parent}",
            "textures": {
                "bottom": f"solarion:block/{tex}",
                "top": f"solarion:block/{tex}",
                "side": f"solarion:block/{tex}",
            },
        })
    variants = {}
    facing_y = {"east": 0, "south": 90, "west": 180, "north": 270}
    for facing, y_base in facing_y.items():
        for half in ("bottom", "top"):
            x_rot = 180 if half == "top" else 0
            for shape in ("straight", "inner_left", "inner_right", "outer_left", "outer_right"):
                if shape == "straight":
                    model = name
                    y = y_base
                elif shape == "inner_left":
                    model = f"{name}_inner"
                    y = (y_base + (0 if half == "top" else 270)) % 360
                elif shape == "inner_right":
                    model = f"{name}_inner"
                    y = (y_base + (90 if half == "top" else 0)) % 360
                elif shape == "outer_left":
                    model = f"{name}_outer"
                    y = (y_base + (0 if half == "top" else 270)) % 360
                else:
                    model = f"{name}_outer"
                    y = (y_base + (90 if half == "top" else 0)) % 360
                v = {"model": f"solarion:block/{model}"}
                if x_rot:
                    v["x"] = x_rot
                if y:
                    v["y"] = y
                if x_rot or y:
                    v["uvlock"] = True
                variants[f"facing={facing},half={half},shape={shape}"] = v
    save_json(BLOCKSTATES / f"{name}.json", {"variants": variants})
    write_item_parent(name, name)

def write_slab(name: str, tex: str):
    save_json(MODELS_BLOCK / f"{name}.json", {
        "parent": "minecraft:block/slab",
        "textures": {"bottom": f"solarion:block/{tex}", "top": f"solarion:block/{tex}", "side": f"solarion:block/{tex}"},
    })
    save_json(MODELS_BLOCK / f"{name}_top.json", {
        "parent": "minecraft:block/slab_top",
        "textures": {"bottom": f"solarion:block/{tex}", "top": f"solarion:block/{tex}", "side": f"solarion:block/{tex}"},
    })
    save_json(BLOCKSTATES / f"{name}.json", {
        "variants": {
            "type=bottom": {"model": f"solarion:block/{name}"},
            "type=top": {"model": f"solarion:block/{name}_top"},
            "type=double": {"model": f"solarion:block/{tex}"},
        }
    })
    write_item_parent(name, name)

def write_carpet(name: str):
    save_json(MODELS_BLOCK / f"{name}.json", {
        "parent": "minecraft:block/carpet",
        "textures": {"wool": f"solarion:block/{name}"},
    })
    save_json(BLOCKSTATES / f"{name}.json", {"variants": {"": {"model": f"solarion:block/{name}"}}})
    write_item_parent(name, name)

def write_bookshelf_3d(name: str, arcane: bool):
    case_tex = "solarion:block/library_slate_tile" if arcane else "solarion:block/library_walnut_planks"
    front_tex = f"solarion:block/{name}_front"
    brass_tex = "solarion:block/library_brass_metal"
    elements = [
        # Recessed inner core holding the books
        el([1, 1, 1], [15, 15, 15], {
            "north": front_tex if False else "front",
            "south": "front",
            "east": "front",
            "west": "front",
            "up": "case",
            "down": "case",
        }, shade=not arcane),
        # Outer cornice top & plinth bottom projecting 1 px for genuine 3D silhouette
        box_all([0, 14.5, 0], [16, 16, 16], "case"),
        box_all([0, 0, 0], [16, 1.5, 16], "case"),
        # 4 sculpted corner pilasters
        box_all([0, 1.5, 0], [1.5, 14.5, 1.5], "case"),
        box_all([14.5, 1.5, 0], [16, 14.5, 1.5], "case"),
        box_all([0, 1.5, 14.5], [1.5, 14.5, 16], "case"),
        box_all([14.5, 1.5, 14.5], [16, 14.5, 16], "case"),
        # Gilded brass shelf lips on all 4 sides
        box_all([1, 5.2, 0.3], [15, 5.9, 15.7], "brass"),
        box_all([0.3, 5.2, 1], [15.7, 5.9, 15], "brass"),
        box_all([1, 10.2, 0.3], [15, 10.9, 15.7], "brass"),
        box_all([0.3, 10.2, 1], [15.7, 10.9, 15], "brass"),
    ]
    # Top/bottom brass molding rim
    elements.append(box_all([0.2, 14.0, 0.2], [15.8, 14.5, 15.8], "brass"))
    model = {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": case_tex,
            "case": case_tex,
            "front": front_tex,
            "brass": brass_tex,
        },
        "elements": elements,
    }
    save_json(MODELS_BLOCK / f"{name}.json", model)
    save_json(BLOCKSTATES / f"{name}.json", {"variants": {"": {"model": f"solarion:block/{name}"}}})
    write_item_parent(name, name)

def write_brass_railing():
    name = "library_brass_railing"
    post_els = [
        # Turned antique-brass newel post with finial
        box_all([6.5, 0, 6.5], [9.5, 2.5, 9.5], "slate"),
        box_all([7, 2.5, 7], [9, 13, 9], "brass"),
        box_all([6.5, 13, 6.5], [9.5, 14.5, 9.5], "brass"),
        box_all([7.25, 14.5, 7.25], [8.75, 16, 8.75], "gold"),
    ]
    side_els = [
        # Lower & upper molded rails extending toward north (z=0..8)
        box_all([7.2, 1.5, 0], [8.8, 2.8, 8], "brass"),
        box_all([7, 12.8, 0], [9, 14.4, 8], "gold"),
        # 2 slender balusters with midpoint collar
        box_all([7.4, 2.8, 1.8], [8.6, 12.8, 3.0], "brass"),
        box_all([7.2, 7.0, 1.6], [8.8, 8.0, 3.2], "gold"),
        box_all([7.4, 2.8, 4.8], [8.6, 12.8, 6.0], "brass"),
        box_all([7.2, 7.0, 4.6], [8.8, 8.0, 6.2], "gold"),
    ]
    tex = {
        "particle": "solarion:block/library_brass_metal",
        "brass": "solarion:block/library_brass_metal",
        "gold": "solarion:block/library_brass_metal",
        "slate": "solarion:block/library_slate_tile",
    }
    save_json(MODELS_BLOCK / f"{name}_post.json", {"parent": "minecraft:block/block", "textures": tex, "elements": post_els})
    save_json(MODELS_BLOCK / f"{name}_side.json", {"parent": "minecraft:block/block", "textures": tex, "elements": side_els})
    save_json(BLOCKSTATES / f"{name}.json", {
        "multipart": [
            {"apply": {"model": f"solarion:block/{name}_post"}},
            {"when": {"north": "true"}, "apply": {"model": f"solarion:block/{name}_side"}},
            {"when": {"east": "true"}, "apply": {"model": f"solarion:block/{name}_side", "y": 90}},
            {"when": {"south": "true"}, "apply": {"model": f"solarion:block/{name}_side", "y": 180}},
            {"when": {"west": "true"}, "apply": {"model": f"solarion:block/{name}_side", "y": 270}},
        ]
    })
    save_json(MODELS_ITEM / f"{name}.json", {
        "parent": "minecraft:block/block",
        "textures": tex,
        "elements": post_els + side_els + [
            box_all([7.2, 1.5, 8], [8.8, 2.8, 16], "brass"),
            box_all([7, 12.8, 8], [9, 14.4, 16], "gold"),
            box_all([7.4, 2.8, 10], [8.6, 12.8, 11.2], "brass"),
            box_all([7.4, 2.8, 13], [8.6, 12.8, 14.2], "brass"),
        ],
    })

def write_star_lantern():
    name = "library_star_lantern"
    def base_cage(y_off: float):
        return [
            # Base plinth & cap
            box_all([4.5, y_off, 4.5], [11.5, y_off + 1.4, 11.5], "brass"),
            box_all([5.2, y_off + 1.4, 5.2], [10.8, y_off + 2.2, 10.8], "slate"),
            # Luminous star crystal core
            box_all([6.0, y_off + 2.2, 6.0], [10.0, y_off + 7.6, 10.0], "core", shade=False),
            # 4 slender brass corner struts
            box_all([4.8, y_off + 1.4, 4.8], [5.8, y_off + 8.2, 5.8], "brass"),
            box_all([10.2, y_off + 1.4, 4.8], [11.2, y_off + 8.2, 5.8], "brass"),
            box_all([4.8, y_off + 1.4, 10.2], [5.8, y_off + 8.2, 11.2], "brass"),
            box_all([10.2, y_off + 1.4, 10.2], [11.2, y_off + 8.2, 11.2], "brass"),
            # Tiered spire crown
            box_all([4.2, y_off + 7.6, 4.2], [11.8, y_off + 8.8, 11.8], "brass"),
            box_all([5.5, y_off + 8.8, 5.5], [10.5, y_off + 10.0, 10.5], "slate"),
            box_all([6.8, y_off + 10.0, 6.8], [9.2, y_off + 11.0, 9.2], "brass"),
        ]
    tex = {
        "particle": "solarion:block/library_brass_metal",
        "brass": "solarion:block/library_brass_metal",
        "slate": "solarion:block/library_slate_tile",
        "core": "solarion:block/library_star_core",
    }
    save_json(MODELS_BLOCK / f"{name}.json", {
        "parent": "minecraft:block/block",
        "textures": tex,
        "elements": base_cage(0.0) + [
            box_all([7.4, 11.0, 7.4], [8.6, 12.6, 8.6], "brass"),
        ],
    })
    save_json(MODELS_BLOCK / f"{name}_hanging.json", {
        "parent": "minecraft:block/block",
        "textures": tex,
        "elements": base_cage(1.0) + [
            # Hanging chain links to ceiling
            box_all([7.5, 12.0, 7.5], [8.5, 16.0, 8.5], "brass"),
            box_all([6.8, 13.8, 7.6], [9.2, 14.8, 8.4], "brass"),
        ],
    })
    save_json(BLOCKSTATES / f"{name}.json", {
        "variants": {
            "hanging=false": {"model": f"solarion:block/{name}"},
            "hanging=true": {"model": f"solarion:block/{name}_hanging"},
        }
    })
    write_item_parent(name, name)

def write_candelabra():
    name = "library_candelabra"
    els = [
        # Stepped octagonal base
        box_all([4.0, 0, 4.0], [12.0, 1.5, 12.0], "slate"),
        box_all([5.5, 1.5, 5.5], [10.5, 3.0, 10.5], "brass"),
        # Tall fluted stem
        box_all([7.0, 3.0, 7.0], [9.0, 11.5, 9.0], "brass"),
        box_all([6.3, 6.5, 6.3], [9.7, 7.7, 9.7], "brass"),
        # Crossed candle arms
        box_all([2.5, 9.0, 7.3], [13.5, 10.0, 8.7], "brass"),
        box_all([7.3, 9.0, 2.5], [8.7, 10.0, 13.5], "brass"),
    ]
    # 5 candles (center tall + 4 cardinal)
    candles = [
        (8, 11.5, 14.0),
        (3.0, 10.0, 12.0),
        (13.0, 10.0, 12.0),
        (8, 10.0, 12.0),
    ]
    for cx, cz, y0, y1 in [
        (8.0, 8.0, 11.5, 14.0),
        (3.0, 8.0, 10.0, 12.4),
        (13.0, 8.0, 10.0, 12.4),
        (8.0, 3.0, 10.0, 12.4),
        (8.0, 13.0, 10.0, 12.4),
    ]:
        els.append(box_all([cx - 1.1, y0 - 0.5, cz - 1.1], [cx + 1.1, y0 + 0.2, cz + 1.1], "brass"))
        els.append(box_all([cx - 0.65, y0, cz - 0.65], [cx + 0.65, y1, cz + 0.65], "ivory"))
        els.append(box_all([cx - 0.55, y1, cz - 0.55], [cx + 0.55, y1 + 1.7, cz + 0.55], "flame", shade=False))
    tex = {
        "particle": "solarion:block/library_brass_metal",
        "brass": "solarion:block/library_brass_metal",
        "slate": "solarion:block/library_slate_tile",
        "ivory": "solarion:block/library_ivory_stone",
        "flame": "solarion:block/library_arcane_flame",
    }
    save_json(MODELS_BLOCK / f"{name}.json", {"parent": "minecraft:block/block", "textures": tex, "elements": els})
    save_json(BLOCKSTATES / f"{name}.json", {"variants": {"": {"model": f"solarion:block/{name}"}}})
    write_item_parent(name, name)

def write_grimoire_lectern():
    name = "library_grimoire_lectern"
    els = [
        # Ornate plinth base
        box_all([3.0, 0, 3.0], [13.0, 1.5, 13.0], "slate"),
        box_all([4.5, 1.5, 4.5], [11.5, 3.0, 11.5], "walnut"),
        box_all([4.2, 2.6, 4.2], [11.8, 3.2, 11.8], "brass"),
        # Tapered pedestal column
        box_all([5.5, 3.0, 5.5], [10.5, 10.5, 10.5], "walnut"),
        box_all([6.0, 5.5, 5.0], [10.0, 8.5, 11.0], "brass"),
        # Slanted walnut desk surface
        box_all([1.5, 10.6, 2.2], [14.5, 11.8, 13.8], "walnut",
                rot={"origin": [8, 11.2, 8], "axis": "x", "angle": -22.5}),
        box_all([1.2, 10.3, 13.2], [14.8, 12.1, 14.0], "brass",
                rot={"origin": [8, 11.2, 8], "axis": "x", "angle": -22.5}),
        # Hovering open illuminated grimoire above the lectern!
        box_all([7.4, 13.5, 4.2], [8.6, 14.3, 11.8], "brass", shade=False),
        box_all([2.4, 14.1, 4.4], [7.6, 14.7, 11.6], "cover",
                rot={"origin": [7.6, 14.1, 8.0], "axis": "z", "angle": 22.5}, shade=False),
        box_all([8.4, 14.1, 4.4], [13.6, 14.7, 11.6], "cover",
                rot={"origin": [8.4, 14.1, 8.0], "axis": "z", "angle": -22.5}, shade=False),
        box_all([2.9, 14.7, 4.9], [7.6, 15.2, 11.1], "page",
                rot={"origin": [7.6, 14.1, 8.0], "axis": "z", "angle": 22.5}, shade=False),
        box_all([8.4, 14.7, 4.9], [13.1, 15.2, 11.1], "page",
                rot={"origin": [8.4, 14.1, 8.0], "axis": "z", "angle": -22.5}, shade=False),
    ]
    tex = {
        "particle": "solarion:block/library_walnut_planks",
        "walnut": "solarion:block/library_walnut_planks",
        "slate": "solarion:block/library_slate_tile",
        "brass": "solarion:block/library_brass_metal",
        "cover": "solarion:block/library_grimoire_cover",
        "page": "solarion:block/library_grimoire_page",
    }
    save_json(MODELS_BLOCK / f"{name}.json", {"parent": "minecraft:block/block", "textures": tex, "elements": els})
    save_json(BLOCKSTATES / f"{name}.json", {
        "variants": {
            "facing=north": {"model": f"solarion:block/{name}"},
            "facing=east": {"model": f"solarion:block/{name}", "y": 90},
            "facing=south": {"model": f"solarion:block/{name}", "y": 180},
            "facing=west": {"model": f"solarion:block/{name}", "y": 270},
        }
    })
    write_item_parent(name, name)

def write_book_stack():
    name = "library_book_stack"
    els = [
        # Book 1 (large sapphire folio)
        box_all([2.2, 0.0, 3.0], [11.2, 2.0, 12.2], "cov1"),
        box_all([2.5, 0.35, 3.4], [11.1, 1.65, 11.8], "page"),
        # Book 2 (crimson, rotated 22.5 deg)
        box_all([3.0, 2.0, 3.6], [10.6, 3.8, 11.4], "cov2",
                rot={"origin": [6.8, 2.9, 7.5], "axis": "y", "angle": 22.5}),
        box_all([3.3, 2.3, 3.9], [10.5, 3.5, 11.1], "page",
                rot={"origin": [6.8, 2.9, 7.5], "axis": "y", "angle": 22.5}),
        # Book 3 (small sapphire tome)
        box_all([3.6, 3.8, 4.4], [9.8, 5.2, 10.6], "cov1",
                rot={"origin": [6.7, 4.5, 7.5], "axis": "y", "angle": -22.5}),
        # Tied parchment scroll leaning beside stack
        box_all([11.4, 0.0, 3.4], [13.6, 2.2, 12.6], "page"),
        box_all([11.2, 0.0, 2.8], [13.8, 2.4, 3.6], "brass"),
        box_all([11.2, 0.0, 12.4], [13.8, 2.4, 13.2], "brass"),
        box_all([11.3, 0.2, 7.5], [13.7, 2.3, 8.5], "cov2"),
    ]
    tex = {
        "particle": "solarion:block/library_grimoire_cover",
        "cov1": "solarion:block/library_grimoire_cover",
        "cov2": "solarion:block/library_book_cover_crimson",
        "page": "solarion:block/library_grimoire_page",
        "brass": "solarion:block/library_brass_metal",
    }
    save_json(MODELS_BLOCK / f"{name}.json", {"parent": "minecraft:block/block", "textures": tex, "elements": els})
    save_json(BLOCKSTATES / f"{name}.json", {
        "variants": {
            "facing=north": {"model": f"solarion:block/{name}"},
            "facing=east": {"model": f"solarion:block/{name}", "y": 90},
            "facing=south": {"model": f"solarion:block/{name}", "y": 180},
            "facing=west": {"model": f"solarion:block/{name}", "y": 270},
        }
    })
    write_item_parent(name, name)

def write_celestial_orrery():
    name = "library_celestial_orrery"
    def ring(cx, cy, cz, r, th, axis, rot_axis, angle):
        # Octagonal/square crisp armillary ring frame made of 4 brass bars
        rot = {"origin": [cx, cy, cz], "axis": rot_axis, "angle": angle} if angle else None
        if axis == "xy":
            return [
                box_all([cx - r, cy + r - th, cz - th/2], [cx + r, cy + r, cz + th/2], "brass", rot=rot),
                box_all([cx - r, cy - r, cz - th/2], [cx + r, cy - r + th, cz + th/2], "brass", rot=rot),
                box_all([cx - r, cy - r, cz - th/2], [cx - r + th, cy + r, cz + th/2], "brass", rot=rot),
                box_all([cx + r - th, cy - r, cz - th/2], [cx + r, cy + r, cz + th/2], "brass", rot=rot),
            ]
        elif axis == "xz":
            return [
                box_all([cx - r, cy - th/2, cz + r - th], [cx + r, cy + th/2, cz + r], "brass", rot=rot),
                box_all([cx - r, cy - th/2, cz - r], [cx + r, cy + th/2, cz - r + th], "brass", rot=rot),
                box_all([cx - r, cy - th/2, cz - r], [cx - r + th, cy + th/2, cz + r], "brass", rot=rot),
                box_all([cx + r - th, cy - th/2, cz - r], [cx + r, cy + th/2, cz + r], "brass", rot=rot),
            ]
        return []

    els = [
        # Heavy indigo-slate & brass pedestal
        box_all([3.0, 0, 3.0], [13.0, 1.8, 13.0], "slate"),
        box_all([4.5, 1.8, 4.5], [11.5, 3.2, 11.5], "brass"),
        box_all([6.5, 3.2, 6.5], [9.5, 5.2, 9.5], "slate"),
        # Cradle fork
        box_all([3.5, 4.2, 7.4], [12.5, 5.2, 8.6], "brass"),
        # Central luminous celestial star core
        box_all([6.5, 8.6, 6.5], [9.5, 11.6, 9.5], "core", shade=False),
    ]
    # 3 nested tilted armillary rings
    els.extend(ring(8, 10.1, 8, 5.6, 0.85, "xy", "y", 0))
    els.extend(ring(8, 10.1, 8, 4.9, 0.75, "xy", "y", 45))
    els.extend(ring(8, 10.1, 8, 5.9, 0.75, "xz", "x", 22.5))
    # Tilted brass spindle axis
    els.append(box_all([7.65, 5.0, 7.65], [8.35, 15.6, 8.35], "brass",
                       rot={"origin": [8, 10.1, 8], "axis": "z", "angle": 22.5}))
    # Small brass moonlet bead on outer ring
    els.append(box_all([12.6, 10.6, 7.3], [14.0, 12.0, 8.7], "core", shade=False))

    tex = {
        "particle": "solarion:block/library_brass_metal",
        "brass": "solarion:block/library_brass_metal",
        "slate": "solarion:block/library_slate_tile",
        "core": "solarion:block/library_star_core",
    }
    save_json(MODELS_BLOCK / f"{name}.json", {"parent": "minecraft:block/block", "textures": tex, "elements": els})
    save_json(BLOCKSTATES / f"{name}.json", {"variants": {"": {"model": f"solarion:block/{name}"}}})
    write_item_parent(name, name)

def build_all_models():
    write_simple_cube("library_ivory_stone")
    write_cube_bottom_top("library_ivory_brick", "library_ivory_stone", "library_slate_tile", "library_ivory_brick")
    write_stairs("library_ivory_stairs", "library_ivory_stone")
    write_slab("library_ivory_slab", "library_ivory_stone")
    write_simple_cube("library_slate_tile")
    write_pillar("library_gilded_pillar")
    write_cube_bottom_top("library_carved_cornice", "library_ivory_stone", "library_ivory_stone", "library_carved_cornice")
    write_carpet("library_carpet_indigo")
    write_simple_cube("library_stained_glass")
    write_simple_cube("library_dome_glass")
    write_brass_railing()
    write_simple_cube("library_walnut_planks")
    write_bookshelf_3d("library_bookshelf", arcane=False)
    write_bookshelf_3d("library_arcane_bookshelf", arcane=True)
    write_star_lantern()
    write_candelabra()
    write_simple_cube("library_rune_floor_lamp")
    write_cube_bottom_top("library_sigil_floor", "library_sigil_floor", "library_slate_tile", "library_slate_tile")
    write_grimoire_lectern()
    write_book_stack()
    write_celestial_orrery()

# ---------------------------------------------------------------------------
# 3. Studio Preview Sheet (Isometric showcase of all 21 blocks + flying grimoire)
# ---------------------------------------------------------------------------
def iso_project(x, y, z, scale, ox, oy):
    sx = ox + (x - z) * 0.866 * scale
    sy = oy + (x + z) * 0.5 * scale - y * scale
    return (sx, sy)

def sample_face_color(img: Image.Image, shade: float) -> tuple[int, int, int, int]:
    arr = img.convert("RGBA")
    r_s = g_s = b_s = n = 0
    for py in range(arr.height):
        for px_ in range(arr.width):
            r, g, b, a = arr.getpixel((px_, py))
            if a > 100:
                r_s += r; g_s += g; b_s += b; n += 1
    if n == 0:
        return (128, 128, 128, 255)
    return (min(255, int(r_s / n * shade)), min(255, int(g_s / n * shade)), min(255, int(b_s / n * shade)), 255)

def draw_iso_box(draw: ImageDraw.ImageDraw, img_cache: dict, ox, oy, scale, frm, to, tex_map):
    x0, y0, z0 = [v / 16.0 for v in frm]
    x1, y1, z1 = [v / 16.0 for v in to]
    # Draw visible faces (+Y top, +Z left/south, +X right/east)
    faces = [
        ("up",    [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], 1.00),
        ("south", [(x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)], 0.86),
        ("east",  [(x1, y0, z0), (x1, y0, z1), (x1, y1, z1), (x1, y1, z0)], 0.72),
    ]
    for fname, pts, sh in faces:
        tname = tex_map.get(fname)
        if not tname:
            continue
        col = sample_face_color(img_cache[tname], sh)
        proj = [iso_project(x, y, z, scale, ox, oy) for x, y, z in pts]
        draw.polygon(proj, fill=col, outline=(22, 26, 40, 120))

def paste_iso_quad(canvas: Image.Image, tex: Image.Image, pts, shade=1.0):
    """Draw a crisp nearest-neighbor isometric textured quad onto canvas."""
    arr = tex.convert("RGBA")
    if shade != 1.0:
        r, g, b, a = arr.split()
        r = r.point(lambda v: min(255, int(v * shade)))
        g = g.point(lambda v: min(255, int(v * shade)))
        b = b.point(lambda v: min(255, int(v * shade)))
        arr = Image.merge("RGBA", (r, g, b, a))
    # Bounding box scan using bilinear inverse of affine parallelogram
    p0, p1, p2, p3 = pts
    xs = [p[0] for p in pts]; ys = [p[1] for p in pts]
    ix0, ix1 = max(0, int(math.floor(min(xs)))), min(canvas.width - 1, int(math.ceil(max(xs))))
    iy0, iy1 = max(0, int(math.floor(min(ys)))), min(canvas.height - 1, int(math.ceil(max(ys))))
    ux, uy = p1[0] - p0[0], p1[1] - p0[1]
    vx, vy = p3[0] - p0[0], p3[1] - p0[1]
    det = ux * vy - uy * vx
    if abs(det) < 1e-4:
        return
    inv = 1.0 / det
    tw, th = arr.width, arr.height
    for py in range(iy0, iy1 + 1):
        dy = py - p0[1]
        for px_ in range(ix0, ix1 + 1):
            dx = px_ - p0[0]
            u = (dx * vy - dy * vx) * inv
            v = (ux * dy - uy * dx) * inv
            if 0.0 <= u < 1.0 and 0.0 <= v < 1.0:
                tc = arr.getpixel((int(u * tw), int(v * th)))
                if tc[3] > 20:
                    bg = canvas.getpixel((px_, py))
                    a = tc[3] / 255.0
                    nr = int(tc[0] * a + bg[0] * (1 - a))
                    ng = int(tc[1] * a + bg[1] * (1 - a))
                    nb = int(tc[2] * a + bg[2] * (1 - a))
                    canvas.putpixel((px_, py), (nr, ng, nb, 255))

def render_model_tile(name: str, tile_w=176, tile_h=176) -> Image.Image:
    canvas = Image.new("RGBA", (tile_w, tile_h), (24, 28, 44, 255))
    d = ImageDraw.Draw(canvas)
    d.rectangle([2, 2, tile_w - 3, tile_h - 3], outline=(72, 82, 118, 255))
    model = json.loads((MODELS_BLOCK / f"{name}.json").read_text(encoding="utf-8"))
    textures = {}
    for k, v in model.get("textures", {}).items():
        if v.startswith("solarion:block/"):
            p = TEX_BLOCK / (v.split("/")[-1] + ".png")
            if p.exists():
                textures[k] = Image.open(p).convert("RGBA")
    parent = model.get("parent", "")
    ox, oy, sc = tile_w * 0.5, tile_h * 0.62, 54

    def draw_cube(x0, y0, z0, x1, y1, z1, t_top, t_south, t_east):
        pts_top = [iso_project(x0, y1, z0, sc, ox, oy), iso_project(x1, y1, z0, sc, ox, oy),
                   iso_project(x1, y1, z1, sc, ox, oy), iso_project(x0, y1, z1, sc, ox, oy)]
        pts_s   = [iso_project(x0, y1, z1, sc, ox, oy), iso_project(x1, y1, z1, sc, ox, oy),
                   iso_project(x1, y0, z1, sc, ox, oy), iso_project(x0, y0, z1, sc, ox, oy)]
        pts_e   = [iso_project(x1, y1, z1, sc, ox, oy), iso_project(x1, y1, z0, sc, ox, oy),
                   iso_project(x1, y0, z0, sc, ox, oy), iso_project(x1, y0, z1, sc, ox, oy)]
        paste_iso_quad(canvas, t_south, pts_s, 0.88)
        paste_iso_quad(canvas, t_east, pts_e, 0.72)
        paste_iso_quad(canvas, t_top, pts_top, 1.0)

    if parent == "minecraft:block/cube_all":
        t = textures["all"]
        draw_cube(-0.5, -0.5, -0.5, 0.5, 0.5, 0.5, t, t, t)
    elif parent == "minecraft:block/cube_column":
        draw_cube(-0.5, -0.5, -0.5, 0.5, 0.5, 0.5, textures["end"], textures["side"], textures["side"])
    elif parent == "minecraft:block/cube_bottom_top":
        draw_cube(-0.5, -0.5, -0.5, 0.5, 0.5, 0.5, textures["top"], textures["side"], textures["side"])
    elif parent == "minecraft:block/carpet":
        t = textures["wool"]
        draw_cube(-0.5, -0.5, -0.5, 0.5, -0.375, 0.5, t, t, t)
    elif parent == "minecraft:block/slab":
        t = textures["top"]
        draw_cube(-0.5, -0.5, -0.5, 0.5, 0.0, 0.5, t, t, t)
    elif parent == "minecraft:block/stairs":
        t = textures["top"]
        draw_cube(-0.5, -0.5, -0.5, 0.5, 0.0, 0.5, t, t, t)
        draw_cube(-0.5, 0.0, -0.5, 0.5, 0.5, 0.0, t, t, t)
    else:
        # Custom element model: depth-sort elements back-to-front by center (x + y + z)
        els = model.get("elements", [])
        def center_key(e):
            return sum((e["from"][i] + e["to"][i]) * 0.5 for i in range(3))
        for e in sorted(els, key=center_key):
            f = [v / 16.0 - 0.5 for v in e["from"]]
            t = [v / 16.0 - 0.5 for v in e["to"]]
            faces = e.get("faces", {})
            def get_tex(fn):
                ref = faces.get(fn, {}).get("texture", "").lstrip("#")
                return textures.get(ref) or next(iter(textures.values()))
            shade = 1.0 if e.get("shade", True) else 1.15
            # Draw south (+z), east (+x), up (+y)
            pts_s = [iso_project(f[0], t[1], t[2], sc, ox, oy), iso_project(t[0], t[1], t[2], sc, ox, oy),
                     iso_project(t[0], f[1], t[2], sc, ox, oy), iso_project(f[0], f[1], t[2], sc, ox, oy)]
            pts_e = [iso_project(t[0], t[1], t[2], sc, ox, oy), iso_project(t[0], t[1], f[2], sc, ox, oy),
                     iso_project(t[0], f[1], f[2], sc, ox, oy), iso_project(t[0], f[1], t[2], sc, ox, oy)]
            pts_u = [iso_project(f[0], t[1], f[2], sc, ox, oy), iso_project(t[0], t[1], f[2], sc, ox, oy),
                     iso_project(t[0], t[1], t[2], sc, ox, oy), iso_project(f[0], t[1], t[2], sc, ox, oy)]
            paste_iso_quad(canvas, get_tex("south"), pts_s, 0.88 * shade)
            paste_iso_quad(canvas, get_tex("east"), pts_e, 0.72 * shade)
            paste_iso_quad(canvas, get_tex("up"), pts_u, 1.00 * shade)

    label = name.replace("library_", "")
    d.text((8, tile_h - 18), label, fill=(235, 224, 195, 255))
    return canvas

def build_preview_sheet():
    names = [
        "library_ivory_stone", "library_ivory_brick", "library_ivory_stairs", "library_ivory_slab",
        "library_slate_tile", "library_gilded_pillar", "library_carved_cornice", "library_carpet_indigo",
        "library_stained_glass", "library_dome_glass", "library_brass_railing", "library_walnut_planks",
        "library_bookshelf", "library_arcane_bookshelf", "library_star_lantern", "library_candelabra",
        "library_rune_floor_lamp", "library_sigil_floor", "library_grimoire_lectern", "library_book_stack",
        "library_celestial_orrery",
    ]
    cols, rows = 7, 3
    tw, th = 176, 176
    pad = 12
    W = cols * tw + (cols + 1) * pad
    H = 68 + rows * th + (rows + 1) * pad + 148
    sheet = Image.new("RGBA", (W, H), (16, 19, 32, 255))
    d = ImageDraw.Draw(sheet)
    d.text((18, 22), "WORLD LIBRARY — 21 Original Custom Blocks, Lighting, Bookshelves & 3D Objects + Flying Grimoire Atlas", fill=(242, 213, 126, 255))
    for i, nm in enumerate(names):
        c, r = i % cols, i // cols
        model_nm = "library_brass_railing_post" if nm == "library_brass_railing" else nm
        if nm == "library_brass_railing":
            # Render item model so side balusters appear in preview
            old_p = MODELS_BLOCK / f"{nm}.json"
            item_p = MODELS_ITEM / f"{nm}.json"
            old_p.write_text(item_p.read_text(encoding="utf-8"), encoding="utf-8")
            tile = render_model_tile(nm, tw, th)
            old_p.unlink()
        else:
            tile = render_model_tile(model_nm, tw, th)
        sheet.alpha_composite(tile, (pad + c * (tw + pad), 60 + pad + r * (th + pad)))

    # Bottom strip: Flying Grimoire entity atlas (base + glow) zoomed 3x
    atlas = Image.open(TEX_ENTITY / "library_flying_grimoire.png").resize((64 * 3, 32 * 3), Image.NEAREST)
    glow = Image.open(TEX_ENTITY / "library_flying_grimoire_glow.png").resize((64 * 3, 32 * 3), Image.NEAREST)
    by = 60 + rows * (th + pad) + pad + 4
    d.text((18, by - 4), "Flying Grimoire Atlas (4 colorways) + Emissive Rune Glow:", fill=(116, 228, 255, 255))
    sheet.alpha_composite(atlas, (18, by + 12))
    sheet.alpha_composite(glow, (236, by + 12))

    # Also show 4x zoomed stained glass & dome glass swatches
    sg = Image.open(TEX_BLOCK / "library_stained_glass.png").resize((96, 96), Image.NEAREST)
    dg = Image.open(TEX_BLOCK / "library_dome_glass.png").resize((96, 96), Image.NEAREST)
    bf = Image.open(TEX_BLOCK / "library_bookshelf_front.png").resize((96, 96), Image.NEAREST)
    af = Image.open(TEX_BLOCK / "library_arcane_bookshelf_front.png").resize((96, 96), Image.NEAREST)
    sf = Image.open(TEX_BLOCK / "library_sigil_floor.png").resize((96, 96), Image.NEAREST)
    rl = Image.open(TEX_BLOCK / "library_rune_floor_lamp.png").resize((96, 96), Image.NEAREST)
    for j, (lbl, sw) in enumerate([
        ("stained_glass", sg), ("dome_glass", dg), ("bookshelf_front", bf),
        ("arcane_front", af), ("sigil_floor", sf), ("rune_lamp", rl),
    ]):
        sx = 470 + j * 130
        sheet.alpha_composite(sw, (sx, by + 12))
        d.text((sx, by + 110 if by + 110 < H else H - 14), lbl, fill=(215, 205, 180, 255))

    out = SCRATCH / "world_library_blocks_preview.png"
    sheet.save(out)
    print(f"Saved preview: {out} ({sheet.width}x{sheet.height})")

def main():
    gen_ivory_stone()
    gen_ivory_brick()
    gen_slate_tile()
    gen_gilded_pillar()
    gen_carved_cornice()
    gen_carpet_indigo()
    gen_stained_glass()
    gen_dome_glass()
    gen_walnut_planks()
    gen_brass_tex()
    gen_bookshelf_front(arcane=False)
    gen_bookshelf_front(arcane=True)
    gen_rune_floor_lamp()
    gen_sigil_floor()
    gen_decor_atlas()
    gen_flying_grimoire_atlas()
    build_all_models()
    build_preview_sheet()
    print("Generated all 21 World Library blocks, models, textures, and flying grimoire atlas.")

if __name__ == "__main__":
    main()
