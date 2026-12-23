"""Generate Heretic Forest Hunter armor (icons, models, 64x32 worn layers)
plus Fang Claws, Voltaic Censer, and Crimson Elixir pixel-art icons and item models.
Run from Solarion root with Pillow: python tools/heretic_gear_art.py
"""
from PIL import Image, ImageDraw
from pathlib import Path
import json

ASSETS = Path("src/main/resources/assets/solarion")
TEX_ITEM = ASSETS / "textures/item"
TEX_ARMOR = ASSETS / "textures/models/armor"
MODELS_ITEM = ASSETS / "models/item"

for p in (TEX_ITEM, TEX_ARMOR, MODELS_ITEM):
    p.mkdir(parents=True, exist_ok=True)


def write_json(path: Path, data: dict):
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def make_item_icon(name: str, draw_fn, parent: str = "minecraft:item/generated"):
    img = Image.new("RGBA", (24, 24), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    draw_fn(d)
    img.resize((48, 48), Image.Resampling.NEAREST).save(TEX_ITEM / f"{name}.png")
    write_json(MODELS_ITEM / f"{name}.json", {
        "parent": parent,
        "textures": {"layer0": f"solarion:item/{name}"}
    })


# Palette: Gothic obsidian slate, cool bright silver trim, deep crimson cloth, pale cyan voltaic accents
OUTLINE = "#14131c"
SLATE_DK = "#242230"
SLATE_MD = "#383548"
SLATE_LT = "#504d66"
SILVER_DK = "#6f8da8"
SILVER_MD = "#a9c9e6"
SILVER_LT = "#e4f4ff"
CRIMSON_DK = "#5e0819"
CRIMSON_MD = "#a81430"
CRIMSON_LT = "#ec3858"
VOLT_DK = "#2b8ea8"
VOLT_LT = "#8cebff"
LEATHER_DK = "#3a2923"
LEATHER_MD = "#5c4136"


def draw_heretic_helmet(d: ImageDraw.ImageDraw):
    # Gothic tricorn-visored silver & ash hunter mask-helm
    d.polygon([(5, 9), (12, 3), (19, 9), (20, 16), (17, 20), (12, 21), (7, 20), (4, 16)],
              fill=SLATE_MD, outline=OUTLINE)
    # Silver crest ridge
    d.polygon([(11, 3), (13, 3), (13, 12), (11, 12)], fill=SILVER_LT, outline=SILVER_DK)
    # Brim & pointed temples
    d.polygon([(3, 10), (12, 7), (21, 10), (19, 12), (12, 10), (5, 12)], fill=SILVER_MD, outline=OUTLINE)
    # Dark eye visor slit & glowing pale crimson eye-slits
    d.rectangle([6, 12, 17, 15], fill=SLATE_DK)
    d.rectangle([7, 13, 10, 14], fill=CRIMSON_LT)
    d.rectangle([13, 13, 16, 14], fill=CRIMSON_LT)
    d.point((8, 13), fill="#ffc2ce")
    d.point((14, 13), fill="#ffc2ce")
    # Silver chin-guard / grave-ash mask
    d.polygon([(7, 16), (17, 16), (15, 20), (9, 20)], fill=SILVER_MD, outline=SILVER_DK)
    d.line([(9, 17), (9, 19)], fill=SLATE_DK)
    d.line([(12, 17), (12, 19)], fill=SLATE_DK)
    d.line([(15, 17), (15, 19)], fill=SLATE_DK)


def draw_heretic_chestplate(d: ImageDraw.ImageDraw):
    # Aristocratic Gothic coat armor with crimson lining, silver pauldrons, and chest gem
    d.polygon([(3, 5), (8, 3), (16, 3), (21, 5), (21, 11), (17, 12), (18, 21), (6, 21), (7, 12), (3, 11)],
              fill=SLATE_MD, outline=OUTLINE)
    # Crimson inner vest
    d.polygon([(9, 5), (15, 5), (16, 19), (8, 19)], fill=CRIMSON_MD, outline=CRIMSON_DK)
    d.polygon([(10, 6), (14, 6), (14, 17), (10, 17)], fill=CRIMSON_DK)
    # Silver layered pauldrons
    d.polygon([(3, 5), (8, 4), (9, 9), (4, 11)], fill=SILVER_MD, outline=OUTLINE)
    d.line([(4, 6), (8, 5)], fill=SILVER_LT)
    d.polygon([(21, 5), (16, 4), (15, 9), (20, 11)], fill=SILVER_MD, outline=OUTLINE)
    d.line([(20, 6), (16, 5)], fill=SILVER_LT)
    # Silver belt & trim
    d.rectangle([7, 15, 17, 17], fill=SILVER_DK, outline=OUTLINE)
    d.rectangle([10, 15, 14, 17], fill=SILVER_LT)
    # Glowing crimson gem centerpiece
    d.polygon([(12, 6), (15, 9), (12, 13), (9, 9)], fill=CRIMSON_LT, outline=SILVER_LT)
    d.point((11, 8), fill="#ffffff")
    # Silver lapels
    d.line([(8, 5), (9, 13)], fill=SILVER_LT)
    d.line([(16, 5), (15, 13)], fill=SILVER_LT)


def draw_heretic_leggings(d: ImageDraw.ImageDraw):
    # Silver-plated greaves with glowing voltaic coils
    d.polygon([(5, 3), (19, 3), (20, 21), (14, 21), (12, 11), (10, 21), (4, 21)],
              fill=SLATE_MD, outline=OUTLINE)
    # Silver waistband & buckle
    d.rectangle([5, 3, 19, 6], fill=SILVER_MD, outline=OUTLINE)
    d.rectangle([10, 3, 14, 6], fill=CRIMSON_MD, outline=SILVER_LT)
    # Left & right thigh plates
    d.rectangle([5, 7, 10, 18], fill=SLATE_LT, outline=SLATE_DK)
    d.rectangle([14, 7, 19, 18], fill=SLATE_LT, outline=SLATE_DK)
    # Silver knee & shin guards
    d.rectangle([5, 12, 10, 14], fill=SILVER_MD)
    d.rectangle([14, 12, 19, 14], fill=SILVER_MD)
    # Glowing voltaic conduits down each leg
    d.line([(7, 8), (7, 19)], fill=VOLT_DK, width=1)
    d.line([(8, 8), (8, 19)], fill=VOLT_LT, width=1)
    d.line([(16, 8), (16, 19)], fill=VOLT_DK, width=1)
    d.line([(17, 8), (17, 19)], fill=VOLT_LT, width=1)
    # Reinforced cuffs
    d.rectangle([4, 19, 10, 21], fill=SILVER_DK, outline=OUTLINE)
    d.rectangle([14, 19, 20, 21], fill=SILVER_DK, outline=OUTLINE)


def draw_heretic_boots(d: ImageDraw.ImageDraw):
    # Swift silvered wolf-fang boots
    for dx in (0, 11):
        d.polygon([(2 + dx, 8), (9 + dx, 8), (10 + dx, 16), (11 + dx, 20), (2 + dx, 20)],
                  fill=LEATHER_MD, outline=OUTLINE)
        # Silvered ankle cuff
        d.rectangle([2 + dx, 8, 9 + dx, 11], fill=SILVER_MD, outline=OUTLINE)
        d.line([(3 + dx, 9), (8 + dx, 9)], fill=SILVER_LT)
        # Fang-spur accent on outer edge
        if dx == 0:
            d.polygon([(2, 14), (0, 16), (3, 17)], fill=SILVER_LT, outline=SILVER_DK)
        else:
            d.polygon([(21, 14), (23, 16), (20, 17)], fill=SILVER_LT, outline=SILVER_DK)
        # Sole & crimson strap
        d.rectangle([2 + dx, 18, 11 + dx, 20], fill=SLATE_DK, outline=OUTLINE)
        d.rectangle([3 + dx, 13, 9 + dx, 14], fill=CRIMSON_MD)


def draw_fang_claws(d: ImageDraw.ImageDraw):
    # Triple curved silvered wolf-fang gauntlet claws with leather grip
    # Leather wrist wrap
    d.polygon([(3, 17), (7, 21), (11, 17), (7, 13)], fill=LEATHER_MD, outline=OUTLINE)
    d.line([(4, 16), (8, 20)], fill=CRIMSON_MD)
    # Silver knuckle guard
    d.polygon([(6, 12), (12, 18), (14, 16), (8, 10)], fill=SILVER_MD, outline=OUTLINE)
    d.line([(7, 11), (13, 17)], fill=SILVER_LT)
    # Three razor curved fang blades
    claws = [
        [(9, 10), (13, 4), (17, 2), (14, 7), (11, 12)],
        [(11, 12), (16, 6), (21, 5), (17, 10), (13, 14)],
        [(13, 14), (18, 10), (22, 10), (18, 14), (14, 16)],
    ]
    for pts in claws:
        d.polygon(pts, fill=SILVER_MD, outline=OUTLINE)
        d.line([pts[0], pts[1], pts[2]], fill=SILVER_LT)


def draw_voltaic_censer(d: ImageDraw.ImageDraw):
    # Gothic chained censer glowing with electric cyan & crimson core
    # Top iron ring & chain
    d.arc([9, 1, 15, 7], 0, 360, fill=SILVER_MD, width=1)
    d.line([(12, 5), (12, 8)], fill=SILVER_LT)
    d.line([(8, 7), (16, 7)], fill=SILVER_DK)
    # Ornate silver cage body
    d.polygon([(6, 12), (9, 8), (15, 8), (18, 12), (16, 19), (12, 22), (8, 19)],
              fill=SLATE_MD, outline=OUTLINE)
    # Inner glowing crimson-voltaic core
    d.ellipse([8, 11, 16, 18], fill=VOLT_DK, outline=SILVER_MD)
    d.ellipse([9, 12, 15, 17], fill=CRIMSON_MD)
    d.ellipse([10, 13, 14, 16], fill=VOLT_LT)
    d.point((11, 13), fill="#ffffff")
    # Silver cross bars & fins
    d.line([(12, 8), (12, 21)], fill=SILVER_MD)
    d.line([(6, 12), (18, 12)], fill=SILVER_LT)
    d.polygon([(3, 12), (6, 11), (6, 15)], fill=VOLT_LT, outline=SILVER_DK)
    d.polygon([(21, 12), (18, 11), (18, 15)], fill=VOLT_LT, outline=SILVER_DK)
    # Floating sparks
    for pt in [(4, 8), (20, 7), (5, 19), (19, 19)]:
        d.point(pt, fill=VOLT_LT)


def draw_crimson_elixir(d: ImageDraw.ImageDraw):
    # Elegant Gothic crimson glass elixir flask sealed with silver ash-collar
    # Stopper
    d.rectangle([10, 2, 14, 5], fill=LEATHER_MD, outline=OUTLINE)
    # Neck & silver collar
    d.rectangle([9, 5, 15, 9], fill=SILVER_MD, outline=OUTLINE)
    d.line([(10, 6), (14, 6)], fill=SILVER_LT)
    # Flared glass flask
    d.polygon([(9, 9), (15, 9), (19, 14), (19, 19), (16, 22), (8, 22), (5, 19), (5, 14)],
              fill="#3d1422", outline=OUTLINE)
    # Radiant crimson liquid
    d.polygon([(7, 13), (17, 13), (18, 15), (18, 19), (15, 21), (9, 21), (6, 19), (6, 15)],
              fill=CRIMSON_MD)
    d.polygon([(7, 13), (17, 13), (16, 15), (8, 15)], fill=CRIMSON_LT)
    # Glass & ash highlights
    d.line([(8, 14), (8, 19)], fill="#ff9eb0")
    d.point((9, 14), fill="#ffffff")
    d.polygon([(12, 15), (14, 17), (12, 19), (10, 17)], fill="#ff738f")
    # Silver filigree base wrap
    d.line([(6, 19), (9, 21), (15, 21), (18, 19)], fill=SILVER_MD)


# ---------------------------------------------------------------------------
# Worn 64x32 Minecraft Armor Textures
# ---------------------------------------------------------------------------
def rect(px, x0, y0, w, h, color):
    c = tuple(int(color[i:i + 2], 16) for i in (1, 3, 5)) + (255,)
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            px[x, y] = c


def hbox(px, u, v, w, h, d, color):
    # Top, bottom, left, front, right, back
    rect(px, u + d, v, w, d, color)
    rect(px, u + d + w, v, w, d, color)
    rect(px, u, v + d, d, h, color)
    rect(px, u + d, v + d, w, h, color)
    rect(px, u + d + w, v + d, d, h, color)
    rect(px, u + 2 * d + w, v + d, w, h, color)


def make_armor_layers():
    # Layer 1: Helmet, Chestplate, Boots
    img1 = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    px = img1.load()

    # Helmet (0,0) 8x8x8
    hbox(px, 0, 0, 8, 8, 8, SLATE_MD)
    # Brim & crest
    rect(px, 8, 8, 8, 2, SILVER_MD)
    rect(px, 0, 8, 8, 2, SILVER_DK)
    rect(px, 16, 8, 8, 2, SILVER_DK)
    rect(px, 24, 8, 8, 2, SILVER_DK)
    rect(px, 11, 0, 2, 8, SILVER_LT)
    # Dark visor & glowing crimson eyes
    rect(px, 8, 11, 8, 2, SLATE_DK)
    rect(px, 9, 11, 2, 1, CRIMSON_LT)
    rect(px, 13, 11, 2, 1, CRIMSON_LT)
    # Chin mask
    rect(px, 9, 13, 6, 3, SILVER_MD)
    rect(px, 10, 14, 4, 1, SLATE_DK)

    # Chestplate body (16,16) 8x12x4
    hbox(px, 16, 16, 8, 12, 4, SLATE_MD)
    # Crimson vest & centerpiece
    rect(px, 21, 20, 6, 8, CRIMSON_MD)
    rect(px, 22, 21, 4, 6, CRIMSON_DK)
    rect(px, 23, 22, 2, 2, CRIMSON_LT)
    # Silver collar, lapels & belt
    rect(px, 20, 20, 1, 8, SILVER_LT)
    rect(px, 27, 20, 1, 8, SILVER_LT)
    rect(px, 16, 28, 24, 2, SILVER_DK)
    rect(px, 22, 28, 4, 2, SILVER_LT)
    # Back silver cross emblem
    rect(px, 35, 22, 2, 6, SILVER_MD)
    rect(px, 33, 23, 6, 2, SILVER_MD)

    # Sleeves / Pauldrons (40,16) 4x12x4
    hbox(px, 40, 16, 4, 12, 4, SLATE_MD)
    rect(px, 40, 20, 16, 3, SILVER_MD)
    rect(px, 40, 20, 16, 1, SILVER_LT)
    rect(px, 40, 28, 16, 2, CRIMSON_MD)
    rect(px, 40, 30, 16, 1, SILVER_MD)

    # Boots (0,16) 4x12x4 (only bottom rows visible)
    rect(px, 0, 26, 16, 6, LEATHER_MD)
    rect(px, 0, 26, 16, 2, SILVER_MD)
    rect(px, 0, 26, 16, 1, SILVER_LT)
    rect(px, 0, 29, 16, 1, CRIMSON_MD)
    rect(px, 0, 30, 16, 2, SLATE_DK)
    # Boot soles bottom UV
    rect(px, 8, 16, 4, 4, SLATE_DK)

    img1.save(TEX_ARMOR / "heretic_hunter_layer_1.png")

    # Layer 2: Leggings
    img2 = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    px2 = img2.load()
    # Waistband (16,16) 8x12x4
    hbox(px2, 16, 16, 8, 12, 4, SLATE_MD)
    rect(px2, 16, 27, 24, 2, SILVER_MD)
    rect(px2, 22, 27, 4, 2, CRIMSON_MD)
    # Clear upper torso area above waist
    for y in range(16, 26):
        for x in range(16, 40):
            px2[x, y] = (0, 0, 0, 0)
    # Legs (0,16) 4x12x4
    hbox(px2, 0, 16, 4, 12, 4, SLATE_MD)
    rect(px2, 0, 24, 16, 2, SILVER_MD)
    # Voltaic stripes on outer sides & fronts
    rect(px2, 5, 20, 1, 9, VOLT_LT)
    rect(px2, 1, 20, 1, 9, VOLT_DK)
    rect(px2, 9, 20, 1, 9, VOLT_DK)
    rect(px2, 0, 29, 16, 2, SILVER_DK)

    img2.save(TEX_ARMOR / "heretic_hunter_layer_2.png")


# ---------------------------------------------------------------------------
# High-Detail 256x256 3D Armor Atlas & Emissive Glow Mask (exact match to HereticArmorClient.java)
# ---------------------------------------------------------------------------
def _hex_rgba(color: str, a: int = 255):
    return (int(color[1:3], 16), int(color[3:5], 16), int(color[5:7], 16), a)


def _shade(color, delta: int):
    return (
        max(0, min(255, color[0] + delta)),
        max(0, min(255, color[1] + delta)),
        max(0, min(255, color[2] + delta)),
        color[3],
    )


def _paint_box(px, u, v, w, h, d, hex_color, noise=4, bevel=10, seed=1):
    import random
    rng = random.Random(seed)
    base = _hex_rgba(hex_color)
    faces = [
        (u + d, v, w, d, 10),              # top
        (u + d + w, v, w, d, -18),         # bottom
        (u, v + d, d, h, -6),              # right (-X)
        (u + d, v + d, w, h, 4),           # front (-Z)
        (u + d + w, v + d, d, h, -6),      # left (+X)
        (u + 2 * d + w, v + d, w, h, -10), # back (+Z)
    ]
    for fx, fy, fw, fh, bias in faces:
        for y in range(fh):
            for x in range(fw):
                edge = 0
                if bevel and fw >= 3 and fh >= 3:
                    if x == 0 or y == 0:
                        edge = bevel
                    elif x == fw - 1 or y == fh - 1:
                        edge = -bevel
                n = rng.randint(-noise, noise) if noise > 0 else 0
                px[fx + x, fy + y] = _shade(base, bias + edge + n)


def _frect(px, x0, y0, w, h, hex_color, a=255):
    c = _hex_rgba(hex_color, a)
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            px[x, y] = c


def make_armor_3d_textures():
    img = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    glow = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    px = img.load()
    gx = glow.load()

    # === HEAD (y=0..31) ===
    # Helm shell (0,0) 9x9x9 -> front (9,9,9,9)
    _paint_box(px, 0, 0, 9, 9, 9, SLATE_MD, noise=5, bevel=8, seed=101)
    # Dark interior eye visor band (front rows y=13..14)
    _frect(px, 9, 13, 9, 2, "#0d0c14")
    # Glowing crimson eye slits
    for ex in (10, 15):
        _frect(px, ex, 13, 2, 1, "#ff2b52")
        _frect(px, ex, 14, 2, 1, "#b81234")
        px[ex, 13] = _hex_rgba("#ffd0da")
        _frect(gx, ex, 13, 2, 1, "#ff3b60")
        _frect(gx, ex, 14, 2, 1, "#a8102e")
        gx[ex, 13] = _hex_rgba("#ffe4ea")
    # Silver trim along back of helm shell
    _frect(px, 27, 15, 9, 1, SILVER_DK)
    _frect(px, 27, 16, 9, 1, SILVER_MD)

    # Silver mouth/jaw mask plate (40,0) 8x4x1 -> front (41,1,8,4)
    _paint_box(px, 40, 0, 8, 4, 1, SILVER_MD, noise=3, bevel=14, seed=102)
    for vx in (42, 44, 46, 48):
        _frect(px, vx, 2, 1, 2, SLATE_DK)
    _frect(px, 41, 1, 8, 1, SILVER_LT)

    # Cheek armor plates (64,0) 1x5x5
    _paint_box(px, 64, 0, 1, 5, 5, SLATE_LT, noise=3, bevel=8, seed=103)
    _frect(px, 64, 5, 12, 1, SILVER_MD)

    # Brow visor ridge (80,0) 9x2x1 -> front (81,1,9,2)
    _paint_box(px, 80, 0, 9, 2, 1, SILVER_MD, noise=2, bevel=14, seed=104)
    _frect(px, 81, 1, 9, 1, SILVER_LT)

    # Nose crest (104,0) 2x2x1
    _paint_box(px, 104, 0, 2, 2, 1, SILVER_LT, noise=2, bevel=8, seed=105)

    # Wide swept tricorn brim (116,0) 13x1x13
    _paint_box(px, 116, 0, 13, 1, 13, SLATE_DK, noise=4, bevel=6, seed=106)
    # Silver filigree edge trim on brim top & bottom
    for bx in range(129, 142):
        px[bx, 0] = _hex_rgba(SILVER_MD)
        px[bx, 12] = _hex_rgba(SILVER_MD)
    for by in range(0, 13):
        px[129, by] = _hex_rgba(SILVER_MD)
        px[141, by] = _hex_rgba(SILVER_MD)
    # Crimson underside lining on brim bottom face
    _frect(px, 142, 0, 13, 13, CRIMSON_DK)
    for bx in range(142, 155):
        px[bx, 0] = _hex_rgba(SILVER_DK)
        px[bx, 12] = _hex_rgba(SILVER_DK)

    # Angled tricorn brim wings (172,0) 2x2x11
    _paint_box(px, 172, 0, 2, 2, 11, SLATE_MD, noise=4, bevel=10, seed=107)
    _frect(px, 172, 11, 26, 1, SILVER_MD)

    # Hat crown (204,0) 8x4x8
    _paint_box(px, 204, 0, 8, 4, 8, SLATE_MD, noise=5, bevel=8, seed=108)
    _frect(px, 212, 8, 8, 1, SLATE_LT)

    # Silver hatband (40,14) 9x1x9
    _paint_box(px, 40, 14, 9, 1, 9, CRIMSON_MD, noise=2, bevel=6, seed=109)
    _frect(px, 40, 23, 36, 1, SILVER_MD)

    # Front hat clasp (80,14) 3x2x1
    _paint_box(px, 80, 14, 3, 2, 1, SILVER_LT, noise=1, bevel=10, seed=110)
    px[82, 16] = _hex_rgba(CRIMSON_LT)

    # Trailing crimson hat plume (92,14) 3x7x1
    _paint_box(px, 92, 14, 3, 7, 1, CRIMSON_MD, noise=5, bevel=10, seed=111)
    _frect(px, 94, 15, 1, 6, CRIMSON_LT)
    _frect(px, 94, 21, 1, 1, SILVER_LT)

    # === BODY CHEST (y=32..79) ===
    # Tailored coat torso (0,32) 9x12x5
    _paint_box(px, 0, 32, 9, 12, 5, SLATE_MD, noise=5, bevel=8, seed=201)
    # Front crimson velvet vest center (front x=5..13, y=37..48)
    _frect(px, 7, 37, 5, 10, CRIMSON_DK)
    _frect(px, 8, 38, 3, 8, CRIMSON_MD)
    # Silver lapels & center buttons
    _frect(px, 6, 37, 1, 10, SILVER_MD)
    _frect(px, 12, 37, 1, 10, SILVER_MD)
    for by in (40, 43, 46):
        px[9, by] = _hex_rgba(SILVER_LT)
    # Back silver Gothic cross emblem (back x=19..27, y=37..48)
    _frect(px, 23, 39, 1, 7, SILVER_MD)
    _frect(px, 21, 41, 5, 1, SILVER_MD)
    px[23, 41] = _hex_rgba(CRIMSON_LT)

    # Silver-ribbed cuirass front (32,32) 8x7x1 -> front (33,33,8,7)
    _paint_box(px, 32, 32, 8, 7, 1, SLATE_LT, noise=3, bevel=10, seed=202)
    _frect(px, 35, 33, 4, 6, CRIMSON_DK)
    _frect(px, 34, 33, 1, 7, SILVER_MD)
    _frect(px, 39, 33, 1, 7, SILVER_MD)
    _frect(px, 33, 39, 8, 1, SILVER_LT)
    # Rib lines
    for ry in (35, 37):
        _frect(px, 33, ry, 2, 1, SILVER_DK)
        _frect(px, 39, ry, 2, 1, SILVER_DK)

    # Raised crimson gem brooch (54,32) 3x3x1 -> front (55,33,3,3)
    _paint_box(px, 54, 32, 3, 3, 1, SILVER_LT, noise=0, bevel=0, seed=203)
    _frect(px, 55, 33, 3, 3, "#d91a3d")
    px[56, 34] = _hex_rgba("#ff9eb0")
    px[55, 33] = _hex_rgba(SILVER_LT)
    px[57, 33] = _hex_rgba(SILVER_LT)
    px[55, 35] = _hex_rgba(SILVER_LT)
    px[57, 35] = _hex_rgba(SILVER_LT)
    _frect(gx, 55, 33, 3, 3, "#ff1e4a")
    gx[56, 34] = _hex_rgba("#ffd6e0")
    gx[55, 33] = (0, 0, 0, 0)
    gx[57, 33] = (0, 0, 0, 0)
    gx[55, 35] = (0, 0, 0, 0)
    gx[57, 35] = (0, 0, 0, 0)

    # Silver-buckled chest harness (66,32) 10x2x6
    _paint_box(px, 66, 32, 10, 2, 6, LEATHER_MD, noise=3, bevel=6, seed=204)
    _frect(px, 66, 38, 32, 1, SILVER_DK)
    _frect(px, 75, 38, 4, 2, SILVER_LT)
    _frect(px, 76, 38, 2, 2, CRIMSON_MD)

    # Shoulder mantle drape (102,32) 10x3x6
    _paint_box(px, 102, 32, 10, 3, 6, SLATE_DK, noise=4, bevel=8, seed=205)
    _frect(px, 102, 40, 32, 1, SILVER_MD)
    # Crimson outer crest lines on shoulders
    _frect(px, 108, 32, 10, 1, SILVER_LT)
    _frect(px, 108, 37, 10, 1, CRIMSON_MD)

    # High standing Gothic collar back (140,32) 10x5x1 & wings (166,32) 1x4x5
    _paint_box(px, 140, 32, 10, 5, 1, SLATE_DK, noise=4, bevel=10, seed=206)
    _frect(px, 142, 34, 8, 3, CRIMSON_MD)   # inner lining facing neck
    _frect(px, 141, 33, 10, 1, SILVER_LT)   # top rim
    _paint_box(px, 166, 32, 1, 4, 5, SLATE_DK, noise=3, bevel=8, seed=207)
    _frect(px, 166, 37, 12, 1, SILVER_LT)

    # 3-panel royal hunter cape: center (0,54) 9x17x1 & side (24,54) 5x16x1
    _paint_box(px, 0, 54, 9, 17, 1, SLATE_DK, noise=5, bevel=6, seed=208)
    # Front (inner face facing player back) -> crimson velvet lining!
    _frect(px, 1, 55, 9, 17, CRIMSON_DK)
    _frect(px, 2, 56, 7, 14, CRIMSON_MD)
    # Back (outer face) -> dark slate with ornate silver cross & bottom trim!
    _frect(px, 11, 55, 9, 17, SLATE_MD)
    _frect(px, 15, 58, 1, 10, SILVER_MD)
    _frect(px, 13, 61, 5, 1, SILVER_MD)
    _frect(px, 14, 59, 3, 1, SILVER_LT)
    px[15, 61] = _hex_rgba(CRIMSON_LT)
    _frect(px, 11, 70, 9, 1, SILVER_DK)
    _frect(px, 11, 71, 9, 1, SILVER_LT)
    # Side cape panels (24,54) 5x16x1
    _paint_box(px, 24, 54, 5, 16, 1, SLATE_DK, noise=4, bevel=6, seed=209)
    _frect(px, 25, 55, 5, 16, CRIMSON_DK)   # inner crimson lining
    _frect(px, 31, 55, 5, 16, SLATE_MD)     # outer dark cloth
    _frect(px, 31, 69, 5, 1, SILVER_DK)
    _frect(px, 31, 70, 5, 1, SILVER_LT)

    # === ARMS (y=80..111) ===
    # Sleeves (0,80) 5x12x5
    _paint_box(px, 0, 80, 5, 12, 5, SLATE_MD, noise=4, bevel=6, seed=301)
    _frect(px, 0, 91, 20, 1, CRIMSON_MD)
    _frect(px, 0, 92, 20, 1, SILVER_MD)

    # Multi-tier silver pauldrons (24,80) 6x4x6
    _paint_box(px, 24, 80, 6, 4, 6, SILVER_MD, noise=3, bevel=12, seed=302)
    _frect(px, 30, 80, 6, 6, SILVER_LT)
    _frect(px, 24, 89, 24, 1, SLATE_DK)
    _frect(px, 26, 87, 2, 2, CRIMSON_MD)
    _frect(px, 38, 87, 2, 2, CRIMSON_MD)

    # Outer flared pauldron wing (52,80) 2x4x6
    _paint_box(px, 52, 80, 2, 4, 6, SILVER_DK, noise=3, bevel=12, seed=303)
    _frect(px, 52, 86, 16, 1, SILVER_LT)

    # Forearm bracers (72,80) 5x5x5
    _paint_box(px, 72, 80, 5, 5, 5, SLATE_LT, noise=3, bevel=10, seed=304)
    _frect(px, 72, 85, 20, 1, SILVER_MD)
    _frect(px, 72, 89, 20, 1, SILVER_DK)

    # Flared gauntlet cuffs (96,80) 5x2x6
    _paint_box(px, 96, 80, 5, 2, 6, SILVER_MD, noise=2, bevel=12, seed=305)
    _frect(px, 96, 86, 22, 1, SILVER_LT)

    # === LEGS & WAIST (y=112..143) ===
    # Waist belt (0,112) 9x3x6
    _paint_box(px, 0, 112, 9, 3, 6, LEATHER_MD, noise=3, bevel=6, seed=401)
    _frect(px, 0, 118, 30, 1, SILVER_DK)
    _frect(px, 0, 120, 30, 1, SILVER_MD)

    # Raised crimson belt buckle (34,112) 3x3x1 -> front (35,113,3,3)
    _paint_box(px, 34, 112, 3, 3, 1, SILVER_LT, noise=0, bevel=0, seed=402)
    px[36, 114] = _hex_rgba(CRIMSON_LT)
    gx[36, 114] = _hex_rgba("#ff264e")

    # Hip tassets (46,112) 1x6x5
    _paint_box(px, 46, 112, 1, 6, 5, SLATE_MD, noise=4, bevel=10, seed=403)
    _frect(px, 46, 122, 12, 1, SILVER_MD)
    _frect(px, 48, 118, 2, 3, CRIMSON_MD)

    # Back coat-tail flap (62,112) 8x7x1
    _paint_box(px, 62, 112, 8, 7, 1, SLATE_MD, noise=4, bevel=8, seed=404)
    _frect(px, 63, 113, 8, 7, CRIMSON_DK)
    _frect(px, 72, 119, 8, 1, SILVER_MD)

    # Greave shell (84,112) 5x9x5
    _paint_box(px, 84, 112, 5, 9, 5, SLATE_MD, noise=4, bevel=8, seed=405)
    _frect(px, 84, 123, 20, 1, SILVER_MD)
    _frect(px, 84, 125, 20, 1, SLATE_DK)

    # Sculpted silver knee cop (108,112) 4x3x1 -> front (109,113,4,3)
    _paint_box(px, 108, 112, 4, 3, 1, SILVER_MD, noise=2, bevel=14, seed=406)
    _frect(px, 110, 114, 2, 1, SILVER_LT)

    # Glowing 3D cyan voltaic rail (122,112) 1x7x2
    _paint_box(px, 122, 112, 1, 7, 2, VOLT_DK, noise=1, bevel=0, seed=407)
    _frect(px, 122, 114, 6, 7, VOLT_LT)
    _frect(px, 123, 115, 1, 5, "#e6fbff")
    _frect(px, 126, 115, 1, 5, "#e6fbff")
    _frect(gx, 122, 114, 6, 7, "#64e6ff")
    _frect(gx, 123, 115, 1, 5, "#e6fbff")
    _frect(gx, 126, 115, 1, 5, "#e6fbff")

    # Coil clamps (132,112) 2x1x3
    _paint_box(px, 132, 112, 2, 1, 3, SILVER_LT, noise=1, bevel=8, seed=408)

    # === BOOTS (y=144..175) ===
    # Boot shaft (0,144) 5x5x5
    _paint_box(px, 0, 144, 5, 5, 5, LEATHER_MD, noise=4, bevel=6, seed=501)
    _frect(px, 0, 151, 20, 1, CRIMSON_MD)

    # Folded silver boot collar (24,144) 6x2x6
    _paint_box(px, 24, 144, 6, 2, 6, SILVER_MD, noise=2, bevel=12, seed=502)
    _frect(px, 24, 150, 24, 1, SILVER_LT)

    # Reinforced Gothic sabaton sole/toe (52,144) 5x3x7
    _paint_box(px, 52, 144, 5, 3, 7, SLATE_DK, noise=3, bevel=8, seed=503)
    # Gleaming silver toe cap on front (59,151,5,3)
    _frect(px, 59, 151, 5, 2, SILVER_MD)
    _frect(px, 60, 151, 3, 1, SILVER_LT)
    _frect(px, 59, 153, 5, 1, OUTLINE)

    # Outer silver wolf-fang spur (80,144) 1x2x3
    _paint_box(px, 80, 144, 1, 2, 3, SILVER_LT, noise=1, bevel=10, seed=504)
    _frect(px, 80, 147, 8, 1, SILVER_MD)

    img.save(TEX_ARMOR / "heretic_hunter_3d.png")
    glow.save(TEX_ARMOR / "heretic_hunter_3d_glow.png")


if __name__ == "__main__":
    make_item_icon("heretic_helmet", draw_heretic_helmet)
    make_item_icon("heretic_chestplate", draw_heretic_chestplate)
    make_item_icon("heretic_leggings", draw_heretic_leggings)
    make_item_icon("heretic_boots", draw_heretic_boots)
    make_item_icon("fang_claws", draw_fang_claws, parent="minecraft:item/handheld")
    make_item_icon("voltaic_censer", draw_voltaic_censer)
    make_item_icon("crimson_elixir", draw_crimson_elixir)
    make_armor_layers()
    make_armor_3d_textures()
    print("Generated Heretic Forest armor 3D atlas, glow mask, layers, icons, and gear item models.")
