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


if __name__ == "__main__":
    make_item_icon("heretic_helmet", draw_heretic_helmet)
    make_item_icon("heretic_chestplate", draw_heretic_chestplate)
    make_item_icon("heretic_leggings", draw_heretic_leggings)
    make_item_icon("heretic_boots", draw_heretic_boots)
    make_item_icon("fang_claws", draw_fang_claws, parent="minecraft:item/handheld")
    make_item_icon("voltaic_censer", draw_voltaic_censer)
    make_item_icon("crimson_elixir", draw_crimson_elixir)
    make_armor_layers()
    print("Generated Heretic Forest armor layers, icons, and gear item models.")
