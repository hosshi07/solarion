"""Generate Noble Blood item textures (empty & animated sloshing crimson full vial with gold rim),
item models, crimson-black vampire fang motif UI, and 5 ability icons.
Run from Solarion root with Pillow: python tools/noble_blood_art.py
"""
from PIL import Image, ImageDraw
from pathlib import Path
import json
import math

ASSETS = Path("src/main/resources/assets/solarion")
TEX_ITEM = ASSETS / "textures/item"
TEX_GUI = ASSETS / "textures/gui"
MODELS_ITEM = ASSETS / "models/item"

for p in (TEX_ITEM, TEX_GUI, MODELS_ITEM):
    p.mkdir(parents=True, exist_ok=True)


def write_json(path: Path, data: dict):
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def draw_vial(frame_idx: int, filled: bool) -> Image.Image:
    # Draw crisp luxury vial at 24x24 and upscale NEAREST to 48x48
    img = Image.new("RGBA", (24, 24), (0, 0, 0, 0))
    px = img.load()
    d = ImageDraw.Draw(img)

    gold_dark = (140, 96, 26, 255)
    gold = (224, 178, 68, 255)
    gold_hi = (255, 238, 152, 255)
    glass_edge = (54, 42, 60, 255)
    glass_in = (42, 34, 48, 170)
    glass_hi = (226, 230, 244, 190)

    # Ornate crown cork & neck
    d.rectangle([10, 1, 13, 3], fill=(138, 24, 44, 255), outline=(44, 8, 18, 255))
    d.point((10, 1), fill=gold_hi)
    d.point((13, 1), fill=gold_hi)
    d.rectangle([9, 3, 14, 5], fill=gold, outline=gold_dark)
    d.line([(10, 3), (13, 3)], fill=gold_hi)
    d.rectangle([9, 5, 14, 7], fill=glass_in, outline=gold)

    # Rounded diamond-faceted luxury flask silhouette
    for y in range(8, 21):
        # Symmetric half-width curving nicely
        dy = (y - 14.0) / 6.5
        hw = int(round(max(2.0, 7.2 * (1.0 - dy * dy * 0.65))))
        x0 = 12 - hw
        x1 = 11 + hw
        for x in range(x0, x1 + 1):
            if x == x0 or x == x1 or y == 20:
                px[x, y] = gold_dark if (y > 16 and x == x1) else gold
            elif x == x0 + 1 or x == x1 - 1 or y == 19:
                px[x, y] = glass_edge
            else:
                px[x, y] = glass_in

    # Gold shoulder & base filigree accents
    d.line([(7, 8), (16, 8)], fill=gold_hi)
    d.line([(8, 21), (15, 21)], fill=gold)
    d.line([(9, 22), (14, 22)], fill=gold_dark)
    d.point((11, 21), fill=gold_hi)
    d.point((12, 21), fill=gold_hi)

    if filled:
        phase = frame_idx * (math.tau / 8.0)
        for y in range(10, 19):
            dy = (y - 14.0) / 6.5
            hw = int(round(max(2.0, 7.2 * (1.0 - dy * dy * 0.65)))) - 2
            x0 = 12 - hw
            x1 = 11 + hw
            for x in range(x0, x1 + 1):
                wave = 11.4 + math.sin(phase + x * 0.65) * 1.15
                if y >= wave:
                    depth = (y - wave) / 8.0
                    swirl = math.sin(phase * 2.0 + x * 0.5 - y * 0.7)
                    if y < wave + 1.0:
                        px[x, y] = (255, 86, 112, 255)
                    elif swirl > 0.58:
                        px[x, y] = (232, 32, 62, 255)
                    elif depth > 0.55:
                        px[x, y] = (118, 8, 26, 255)
                    else:
                        px[x, y] = (176, 14, 40, 255)
        # Rising tiny blood shimmer bubble
        bx = 10 + (frame_idx // 2) % 4
        by = 18 - (frame_idx % 6)
        if 12 <= by <= 18 and 7 <= bx <= 16:
            px[bx, by] = (255, 196, 208, 255)

        # Animated traveling gold glint across the outer rim
        glint_x = 6 + (frame_idx * 2) % 12
        d.point((glint_x, 8), fill=(255, 255, 224, 255))
        if frame_idx in (0, 4):
            d.line([(17, 5), (21, 5)], fill=gold_hi)
            d.line([(19, 3), (19, 7)], fill=gold_hi)
            d.point((19, 5), fill=(255, 255, 255, 255))
        elif frame_idx in (2, 6):
            d.line([(3, 12), (5, 12)], fill=(255, 120, 142, 255))
            d.line([(4, 11), (4, 13)], fill=(255, 120, 142, 255))

    # Crisp glass reflection crescent on left interior
    for x, y in [(7, 11), (7, 12), (7, 13), (8, 10), (8, 14)]:
        if not filled or y < 14:
            px[x, y] = glass_hi

    return img.resize((48, 48), Image.Resampling.NEAREST)


def make_noble_blood_item():
    empty = draw_vial(0, False)
    empty.save(TEX_ITEM / "noble_blood_empty.png")

    sheet = Image.new("RGBA", (48, 48 * 8), (0, 0, 0, 0))
    for i in range(8):
        sheet.paste(draw_vial(i, True), (0, i * 48))
    sheet.save(TEX_ITEM / "noble_blood_full.png")
    (TEX_ITEM / "noble_blood_full.png.mcmeta").write_text(
        json.dumps({"animation": {"frametime": 3, "interpolate": True}}, indent=2) + "\n",
        encoding="utf-8",
    )

    write_json(MODELS_ITEM / "noble_blood_empty.json", {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "solarion:item/noble_blood_empty"},
    })
    write_json(MODELS_ITEM / "noble_blood_full.json", {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "solarion:item/noble_blood_full"},
    })
    write_json(MODELS_ITEM / "noble_blood.json", {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "solarion:item/noble_blood_empty"},
        "overrides": [
            {"predicate": {"solarion:full": 1}, "model": "solarion:item/noble_blood_full"}
        ],
    })


def make_vampire_fangs_motif():
    # 72x32 symmetric Gothic bat-wing + sharp white fangs + dripping blood ornament
    img = Image.new("RGBA", (72, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    obsidian = (20, 9, 14, 255)
    crimson = (158, 16, 40, 255)
    crimson_hi = (255, 48, 78, 255)
    gold = (224, 182, 82, 255)
    fang = (244, 238, 242, 255)
    fang_shade = (196, 186, 198, 255)

    for side in (-1, 1):
        cx = 36
        def pt(dx, y):
            return (cx + side * dx, y)

        # Sharp bat-wing obsidian silhouette with crimson inner web
        d.polygon([pt(0, 6), pt(12, 3), pt(28, 1), pt(34, 6), pt(27, 13), pt(30, 20), pt(21, 18), pt(16, 26), pt(8, 20), pt(0, 17)],
                  fill=obsidian, outline=crimson)
        d.polygon([pt(2, 8), pt(13, 5), pt(27, 3), pt(31, 7), pt(24, 12), pt(22, 16), pt(16, 21), pt(9, 17), pt(2, 15)],
                  fill=crimson)
        d.line([pt(2, 6), pt(14, 4), pt(28, 2), pt(33, 6)], fill=crimson_hi, width=1)
        d.line([pt(12, 5), pt(16, 21)], fill=obsidian, width=1)
        d.line([pt(20, 4), pt(24, 12)], fill=obsidian, width=1)

        # Razor white vampire fang emerging cleanly from upper jaw ridge
        d.polygon([pt(7, 8), pt(14, 8), pt(11, 24)], fill=fang, outline=obsidian)
        d.polygon([pt(10, 9), pt(13, 9), pt(11, 22)], fill=fang_shade)
        # Blood droplet clinging to fang tip
        d.line([pt(11, 21), pt(11, 26)], fill=crimson_hi, width=1)
        d.point(pt(11, 27), fill=crimson_hi)

        # Gold gothic diamond clasp near center
        d.polygon([pt(0, 9), pt(4, 12), pt(0, 15)], fill=gold)

    img.save(TEX_GUI / "vampire_fangs.png")


def make_vampire_abilities_atlas():
    # 120x24 = five 24x24 icons: 0 slash, 1 knives, 2 blood moon sigil, 3 summon, 4 vampire emblem
    atlas = Image.new("RGBA", (120, 24), (0, 0, 0, 0))
    ink = (20, 9, 14, 255)
    crimson = (196, 20, 50, 255)
    bright = (255, 62, 92, 255)
    white = (255, 232, 238, 255)
    silver = (214, 222, 238, 255)
    gold = (228, 192, 92, 255)

    def slot(idx):
        im = Image.new("RGBA", (24, 24), (0, 0, 0, 0))
        return im, ImageDraw.Draw(im)

    # 0: Crimson Claw Slash
    im, d = slot(0)
    for off in (-5, 0, 5):
        d.line([(4 + off // 2, 19), (12 + off, 11), (19 + off // 2, 4)], fill=crimson, width=3)
        d.line([(5 + off // 2, 18), (12 + off, 11), (18 + off // 2, 5)], fill=bright, width=1)
        d.point((12 + off, 11), fill=white)
    atlas.paste(im, (0, 0))

    # 1: Vampire Knives (5 fanned crimson daggers)
    im, d = slot(1)
    for a in (-0.55, -0.28, 0.0, 0.28, 0.55):
        bx = 12 + math.sin(a) * 3
        by = 19 - math.cos(a) * 2
        tx = 12 + math.sin(a) * 14
        ty = 17 - math.cos(a) * 14
        d.line([(bx, by), (tx, ty)], fill=crimson, width=3)
        d.line([(bx, by), (tx, ty)], fill=silver, width=1)
        d.point((round(tx), round(ty)), fill=white)
    d.line([(6, 19), (18, 19)], fill=bright, width=1)
    atlas.paste(im, (24, 0))

    # 2: Blood Moon Sigil
    im, d = slot(2)
    d.ellipse([2, 2, 21, 21], fill=(56, 8, 20, 255), outline=bright, width=2)
    d.ellipse([5, 5, 18, 18], outline=crimson, width=1)
    # Inscribed hexagram star
    for tri in (0, 1):
        pts = [(12 + math.cos(tri * math.pi / 3 + i * math.tau / 3 - math.pi / 2) * 7.5,
                12 + math.sin(tri * math.pi / 3 + i * math.tau / 3 - math.pi / 2) * 7.5) for i in range(3)]
        d.polygon(pts, outline=bright)
    d.ellipse([9, 9, 14, 14], fill=white)
    atlas.paste(im, (48, 0))

    # 3: Summon Familiars (3 ghoul silhouettes with glowing red eyes)
    im, d = slot(3)
    for cx, cy in [(6, 15), (17, 15), (12, 9)]:
        d.ellipse([cx - 3, cy - 3, cx + 3, cy + 3], fill=(64, 72, 60, 255), outline=ink)
        d.rectangle([cx - 2, cy + 3, cx + 2, cy + 7], fill=(42, 48, 40, 255), outline=ink)
        d.point((cx - 1, cy), fill=bright)
        d.point((cx + 1, cy), fill=bright)
    d.line([(3, 21), (20, 21)], fill=crimson, width=2)
    atlas.paste(im, (72, 0))

    # 4: Noble Vampire Emblem (white slicked-back hair + crimson eyes + fangs)
    im, d = slot(4)
    d.ellipse([2, 2, 21, 21], fill=ink, outline=gold, width=2)
    # White slicked-back hair crown
    d.polygon([(5, 10), (7, 4), (17, 4), (19, 10), (16, 8), (12, 10), (8, 8)], fill=(238, 242, 252, 255))
    # Pale face
    d.polygon([(6, 9), (18, 9), (16, 17), (12, 19), (8, 17)], fill=(224, 218, 232, 255))
    # Glowing red eyes
    d.line([(8, 12), (10, 12)], fill=bright, width=1)
    d.line([(14, 12), (16, 12)], fill=bright, width=1)
    d.point((9, 12), fill=white)
    d.point((15, 12), fill=white)
    # Fangs
    d.line([(10, 15), (10, 17)], fill=white, width=1)
    d.line([(14, 15), (14, 17)], fill=white, width=1)
    d.point((10, 18), fill=bright)
    d.point((14, 18), fill=bright)
    atlas.paste(im, (96, 0))

    atlas.save(TEX_GUI / "vampire_abilities.png")


if __name__ == "__main__":
    make_noble_blood_item()
    make_vampire_fangs_motif()
    make_vampire_abilities_atlas()
    print("Generated Noble Blood animated vial, vampire fang motif, and crimson ability atlas.")
