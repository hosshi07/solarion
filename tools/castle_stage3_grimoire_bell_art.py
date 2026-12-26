"""Generate 64x64 textures, bespoke 3D Minecraft item models, and studio + magic-circle preview sheets for:
  - demon_grimoire   (魔人の魔導書: obsidian-violet leather tome, gold filigree, glowing crimson demon eye)
  - bell_of_memories (思い出の鈴: crimson stitched leather collar, obsidian-gold bell, glowing Nosferatu gem, cat-ear accents)

Run from solarion root: python tools/castle_stage3_grimoire_bell_art.py
"""
from pathlib import Path
import json
import math
import sys
import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/solarion"
TEX_ITEM = ASSETS / "textures/item"
MODELS_ITEM = ASSETS / "models/item"
VFX_DIR = ASSETS / "vfx"
OUT_DIRS = [
    ROOT / "build/weapon_previews",
    Path(r"C:/Users/hosshi/.gemini/antigravity/brain/9d24963a-da7b-4077-93d2-353cf25f61cc/weapon_previews"),
]
for d in (TEX_ITEM, MODELS_ITEM, *OUT_DIRS):
    d.mkdir(parents=True, exist_ok=True)


def clamp(v):
    return max(0, min(255, int(round(v))))


def uv16(x0, y0, x1, y1, tex_size=64):
    s = 16.0 / tex_size
    return [round(x0 * s, 3), round(y0 * s, 3), round(x1 * s, 3), round(y1 * s, 3)]


def box_el(name, frm, to, uv_map, rot=None, glow=False):
    el = {
        "name": name,
        "from": [round(v, 3) for v in frm],
        "to": [round(v, 3) for v in to],
        "faces": {},
    }
    if rot is not None:
        el["rotation"] = {
            "origin": [round(v, 3) for v in rot[0]],
            "axis": rot[1],
            "angle": rot[2],
        }
    if glow:
        el["shade"] = False
        el["forge_data"] = {"block_light": 14, "sky_light": 14}
    default_uv = uv_map.get("all")
    for face in ("north", "south", "east", "west", "up", "down"):
        u = uv_map.get(face, default_uv)
        if u is None:
            continue
        el["faces"][face] = {"uv": u, "texture": "#tex"}
    return el


def fill_grad(draw, x0, y0, x1, y1, c_top, c_bot, noise_amp=6, seed=0):
    rng = np.random.default_rng(seed)
    for y in range(y0, y1):
        t = (y - y0) / max(1, y1 - y0 - 1)
        for x in range(x0, x1):
            n = int(rng.integers(-noise_amp, noise_amp + 1)) if noise_amp > 0 else 0
            col = tuple(clamp(c_top[i] * (1 - t) + c_bot[i] * t + n) for i in range(3)) + (255,)
            draw.point((x, y), fill=col)


def build_demon_grimoire():
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 255))
    d = ImageDraw.Draw(img)

    # Region A (0,0)-(32,32): Obsidian-violet pebbled leather front/back cover with recessed border
    fill_grad(d, 0, 0, 32, 32, (46, 20, 56), (22, 10, 28), noise_amp=7, seed=11)
    d.rectangle([0, 0, 31, 31], outline=(18, 8, 22, 255))
    d.rectangle([2, 2, 29, 29], outline=(196, 152, 68, 255))
    d.rectangle([3, 3, 28, 28], outline=(112, 74, 28, 255))
    # Subtle embossed crimson pentagram lines on cover
    d.line([(6, 6), (25, 25)], fill=(86, 22, 42, 255), width=1)
    d.line([(25, 6), (6, 25)], fill=(86, 22, 42, 255), width=1)
    d.ellipse([7, 7, 24, 24], outline=(128, 34, 58, 255), width=1)
    d.ellipse([9, 9, 22, 22], outline=(196, 148, 68, 255), width=1)

    # Region B (32,0)-(48,32): Ribbed dark leather spine with gold filigree bands
    fill_grad(d, 32, 0, 48, 32, (58, 22, 60), (26, 10, 30), noise_amp=5, seed=22)
    for y in (4, 11, 19, 26):
        fill_grad(d, 32, y, 48, y + 2, (242, 198, 102), (168, 118, 42), noise_amp=3, seed=y)
        d.line([(32, y - 1), (47, y - 1)], fill=(102, 20, 38, 255))
    d.line([(33, 0), (33, 31)], fill=(120, 26, 48, 255))
    d.line([(46, 0), (46, 31)], fill=(120, 26, 48, 255))

    # Region C (48,0)-(64,32): Aged ivory parchment pages with horizontal page strata & gold edge
    fill_grad(d, 48, 0, 64, 32, (236, 222, 192), (198, 178, 142), noise_amp=4, seed=33)
    for y in range(1, 32, 2):
        shade = (176, 152, 118, 255) if y % 4 == 1 else (218, 196, 152, 255)
        d.line([(48, y), (63, y)], fill=shade)
    d.rectangle([48, 0, 63, 31], outline=(146, 118, 72, 255))

    # Region D (0,32)-(20,52): Ornate dark antique gold hardware (corner clasps, bezel, bands)
    fill_grad(d, 0, 32, 20, 52, (248, 208, 114), (154, 104, 34), noise_amp=5, seed=44)
    d.rectangle([0, 32, 19, 51], outline=(98, 62, 18, 255))
    d.rectangle([2, 34, 17, 49], outline=(255, 232, 168, 255))
    d.point((5, 37), fill=(88, 18, 32, 255))
    d.point((14, 37), fill=(88, 18, 32, 255))
    d.point((5, 46), fill=(88, 18, 32, 255))
    d.point((14, 46), fill=(88, 18, 32, 255))

    # Region E (20,32)-(44,56): Glowing crimson demon-eye / Nosferatu core jewel
    for y in range(32, 56):
        for x in range(20, 44):
            dx, dy = (x - 31.5) / 10.5, (y - 43.5) / 10.5
            r = math.hypot(dx, dy)
            if r < 0.18:
                col = (255, 248, 242, 255)
            elif r < 0.36 and abs(dx) < 0.14:
                col = (28, 4, 12, 255)  # vertical slit pupil!
            elif r < 0.48:
                col = (255, 112, 134, 255)
            elif r < 0.78:
                col = (224, 24, 58, 255)
            else:
                col = (128, 8, 28, 255)
            d.point((x, y), fill=col)
    # Specular glint on demon eye
    d.rectangle([27, 38, 29, 40], fill=(255, 238, 244, 255))

    # Region F (44,32)-(64,52): Deep blood-crimson silk bookmark ribbon
    fill_grad(d, 44, 32, 64, 52, (192, 22, 48), (92, 8, 22), noise_amp=4, seed=55)
    d.line([(46, 32), (46, 51)], fill=(232, 188, 92, 255))
    d.line([(61, 32), (61, 51)], fill=(232, 188, 92, 255))

    # Region G (0,52)-(64,64): Horned dark brass accents & blackened iron rivets
    fill_grad(d, 0, 52, 64, 64, (92, 70, 58), (34, 22, 28), noise_amp=4, seed=66)
    for x in range(4, 62, 10):
        d.rectangle([x, 54, x + 3, 57], fill=(214, 168, 76, 255))

    img.save(TEX_ITEM / "demon_grimoire.png")

    U_COVER = {"all": uv16(0, 0, 32, 32)}
    U_SPINE = {"all": uv16(32, 0, 48, 32)}
    U_PAGE = {"all": uv16(48, 0, 64, 32)}
    U_GOLD = {"all": uv16(0, 32, 20, 52)}
    U_EYE = {"all": uv16(20, 32, 44, 56)}
    U_RIB = {"all": uv16(44, 32, 64, 52)}
    U_IRON = {"all": uv16(0, 52, 64, 64)}

    els = [
        # Main recessed ivory page block (leaves overhanging covers!)
        box_el("pages_main", [3.9, 2.3, 6.2], [12.3, 13.7, 9.8], U_PAGE),
        # Gilded page fore-edge bevel strip
        box_el("pages_gild_edge", [12.15, 2.4, 6.45], [12.45, 13.6, 9.55], U_GOLD),
        # Front & Back thick leather covers (facing -Z front, +Z back)
        box_el("cover_front", [3.2, 1.8, 5.1], [12.8, 14.2, 6.2], U_COVER),
        box_el("cover_back", [3.2, 1.8, 9.8], [12.8, 14.2, 10.9], U_COVER),
        # Raised inner gilded trim frame on front cover
        box_el("trim_front_top", [3.7, 13.3, 4.88], [12.3, 13.85, 5.15], U_GOLD),
        box_el("trim_front_bot", [3.7, 2.15, 4.88], [12.3, 2.7, 5.15], U_GOLD),
        box_el("trim_front_l", [3.7, 2.7, 4.88], [4.25, 13.3, 5.15], U_GOLD),
        box_el("trim_front_r", [11.75, 2.7, 4.88], [12.3, 13.3, 5.15], U_GOLD),
        # Raised inner trim on back cover
        box_el("trim_back_top", [3.7, 13.3, 10.85], [12.3, 13.85, 11.12], U_GOLD),
        box_el("trim_back_bot", [3.7, 2.15, 10.85], [12.3, 2.7, 11.12], U_GOLD),
        box_el("trim_back_l", [3.7, 2.7, 10.85], [4.25, 13.3, 11.12], U_GOLD),
        box_el("trim_back_r", [11.75, 2.7, 10.85], [12.3, 13.3, 11.12], U_GOLD),
        # Curved leather spine + 4 raised gold cord bands
        box_el("spine_body", [2.75, 1.9, 5.4], [3.95, 14.1, 10.6], U_SPINE),
        box_el("spine_band_1", [2.62, 3.2, 5.25], [3.4, 3.9, 10.75], U_GOLD),
        box_el("spine_band_2", [2.62, 6.2, 5.25], [3.4, 6.9, 10.75], U_GOLD),
        box_el("spine_band_3", [2.62, 9.1, 5.25], [3.4, 9.8, 10.75], U_GOLD),
        box_el("spine_band_4", [2.62, 12.1, 5.25], [3.4, 12.8, 10.75], U_GOLD),
        # 4 protruding horned corner clasps on front & back covers
        box_el("clasp_tr", [11.6, 12.9, 4.75], [13.05, 14.45, 6.35], U_GOLD),
        box_el("clasp_br", [11.6, 1.55, 4.75], [13.05, 3.1, 6.35], U_GOLD),
        box_el("clasp_tr_back", [11.6, 12.9, 9.65], [13.05, 14.45, 11.25], U_GOLD),
        box_el("clasp_br_back", [11.6, 1.55, 9.65], [13.05, 3.1, 11.25], U_GOLD),
        # Dark curved demonic corner horns on front outer corners
        box_el("horn_top", [12.55, 13.7, 4.85], [13.55, 15.1, 5.65], U_IRON, rot=([12.8, 14.0, 5.2], "z", -22.5)),
        box_el("horn_bot", [12.55, 0.9, 4.85], [13.55, 2.3, 5.65], U_IRON, rot=([12.8, 2.0, 5.2], "z", 22.5)),
        # Side locking clasp wrapping across page edge
        box_el("lock_strap", [12.25, 7.1, 5.0], [12.95, 8.9, 11.0], U_IRON),
        box_el("lock_buckle", [12.4, 7.45, 4.8], [13.05, 8.55, 6.0], U_GOLD),
        # Centerpiece octagonal gold bezel + glowing crimson demon-eye core!
        box_el("eye_bezel_a", [6.15, 6.15, 4.72], [9.85, 9.85, 5.15], U_GOLD),
        box_el("eye_bezel_b", [6.15, 6.15, 4.70], [9.85, 9.85, 5.12], U_GOLD, rot=([8.0, 8.0, 4.9], "z", 45)),
        box_el("eye_gem", [6.75, 6.75, 4.48], [9.25, 9.25, 4.95], U_EYE, glow=True),
        # Back cover miniature crimson seal
        box_el("back_seal", [6.9, 6.9, 10.95], [9.1, 9.1, 11.25], U_EYE, glow=True),
        # Trailing crimson silk bookmark ribbon protruding below page block
        box_el("ribbon_upper", [7.5, -0.4, 7.5], [8.6, 2.5, 8.1], U_RIB, rot=([8.0, 2.4, 7.8], "x", 22.5)),
    ]

    model = {
        "credit": "Solarion - Demon Grimoire",
        "textures": {"tex": "solarion:item/demon_grimoire", "particle": "solarion:item/demon_grimoire"},
        "elements": els,
        "display": {
            "gui": {"rotation": [24, 146, 0], "translation": [0.0, 0.2, 0.0], "scale": [0.95, 0.95, 0.95]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 3.0, 0], "scale": [0.55, 0.55, 0.55]},
            "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.85, 0.85, 0.85]},
            "firstperson_righthand": {"rotation": [8, 152, -6], "translation": [-1.2, 4.2, -0.8], "scale": [0.68, 0.68, 0.68]},
            "firstperson_lefthand": {"rotation": [8, -152, 6], "translation": [1.2, 4.2, -0.8], "scale": [0.68, 0.68, 0.68]},
            "thirdperson_righthand": {"rotation": [64, 16, -24], "translation": [0.0, 2.6, 1.8], "scale": [0.62, 0.62, 0.62]},
            "thirdperson_lefthand": {"rotation": [64, -16, 24], "translation": [0.0, 2.6, 1.8], "scale": [0.62, 0.62, 0.62]},
        },
    }
    (MODELS_ITEM / "demon_grimoire.json").write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8")
    return model


def build_bell_of_memories():
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 255))
    d = ImageDraw.Draw(img)

    # Region A (0,0)-(32,20): Stitched dark crimson velvet-leather collar band
    fill_grad(d, 0, 0, 32, 20, (124, 20, 42), (62, 10, 22), noise_amp=5, seed=71)
    d.line([(0, 2), (31, 2)], fill=(208, 158, 72, 255))
    d.line([(0, 17), (31, 17)], fill=(208, 158, 72, 255))
    for x in range(2, 30, 4):
        d.line([(x, 4), (x + 1, 4)], fill=(224, 198, 148, 255))
        d.line([(x, 15), (x + 1, 15)], fill=(224, 198, 148, 255))

    # Region B (32,0)-(64,32): Sculpted obsidian-gold bell body with warm specular & feline gold bands
    fill_grad(d, 32, 0, 64, 32, (250, 212, 118), (146, 96, 30), noise_amp=5, seed=82)
    d.rectangle([32, 0, 63, 31], outline=(88, 54, 18, 255))
    # Dark obsidian decorative waist band
    fill_grad(d, 32, 10, 64, 18, (48, 24, 60), (22, 10, 28), noise_amp=4, seed=83)
    d.line([(32, 10), (63, 10)], fill=(255, 228, 146, 255))
    d.line([(32, 18), (63, 18)], fill=(255, 228, 146, 255))
    # Highlight sheen column
    for y in range(2, 30):
        d.line([(40, y), (43, y)], fill=(255, 242, 192, 255) if y < 10 or y > 18 else (98, 52, 128, 255))

    # Region C (0,20)-(24,44): Radiant crimson Nosferatu gem
    for y in range(20, 44):
        for x in range(0, 24):
            r = math.hypot((x - 11.5) / 10.5, (y - 31.5) / 10.5)
            if r < 0.28:
                col = (255, 232, 238, 255)
            elif r < 0.56:
                col = (242, 42, 76, 255)
            else:
                col = (132, 8, 28, 255)
            d.point((x, y), fill=col)
    d.rectangle([6, 25, 8, 27], fill=(255, 252, 254, 255))

    # Region D (24,32)-(44,52): Obsidian-black bell interior / shadow chime slit & cat-ear velvet
    fill_grad(d, 24, 32, 44, 52, (34, 18, 42), (10, 6, 14), noise_amp=3, seed=94)
    d.rectangle([28, 36, 39, 47], fill=(255, 222, 68, 255))  # glowing golden cat-eye motif glint!
    d.rectangle([32, 37, 35, 46], fill=(18, 10, 24, 255))

    # Region E (44,32)-(64,52): Brushed antique silver buckle & rivets
    fill_grad(d, 44, 32, 64, 52, (232, 238, 246), (132, 140, 156), noise_amp=4, seed=105)
    d.rectangle([44, 32, 63, 51], outline=(76, 82, 98, 255))

    # Region F (0,44)-(24,64): Pure pale-gold clapper & ribbon tassel
    fill_grad(d, 0, 44, 24, 64, (255, 232, 128), (186, 124, 28), noise_amp=4, seed=116)

    # Region G (24,52)-(64,64): Rich dark crimson ribbon trim
    fill_grad(d, 24, 52, 64, 64, (168, 22, 48), (78, 8, 22), noise_amp=3, seed=127)

    img.save(TEX_ITEM / "bell_of_memories.png")

    U_COL = {"all": uv16(0, 0, 32, 20)}
    U_BELL = {"all": uv16(32, 0, 64, 32)}
    U_GEM = {"all": uv16(0, 20, 24, 44)}
    U_DARK = {"all": uv16(24, 32, 44, 52)}
    U_OBSID = {"all": uv16(24, 32, 30, 38)}
    U_SILV = {"all": uv16(44, 32, 64, 52)}
    U_GOLD = {"all": uv16(0, 44, 24, 64)}
    U_TRIM = {"all": uv16(24, 52, 64, 64)}

    els = [
        # Stitched crimson leather collar loop (4 angled octagonal segments + front strap)
        box_el("collar_back", [4.8, 10.6, 9.6], [11.2, 12.6, 10.8], U_COL),
        box_el("collar_left", [4.0, 10.6, 5.8], [5.2, 12.6, 10.0], U_COL),
        box_el("collar_right", [10.8, 10.6, 5.8], [12.0, 12.6, 10.0], U_COL),
        box_el("collar_front_l", [4.8, 10.6, 5.0], [7.8, 12.6, 6.2], U_COL),
        box_el("collar_front_r", [8.2, 10.6, 5.0], [11.2, 12.6, 6.2], U_COL),
        # Silver buckle on back of collar + rivets on sides
        box_el("buckle_frame", [6.8, 10.35, 10.55], [9.2, 12.85, 11.15], U_SILV),
        box_el("rivet_l", [3.8, 11.3, 7.6], [4.15, 11.9, 8.2], U_GOLD),
        box_el("rivet_r", [11.85, 11.3, 7.6], [12.2, 11.9, 8.2], U_GOLD),
        # Crimson decorative ribbon bow flanking the collar clasp
        box_el("bow_center", [7.2, 9.9, 4.4], [8.8, 11.6, 5.5], U_TRIM),
        box_el("bow_wing_l", [4.8, 9.7, 4.45], [7.3, 11.7, 5.25], U_TRIM, rot=([7.2, 10.7, 4.8], "z", 22.5)),
        box_el("bow_wing_r", [8.7, 9.7, 4.45], [11.2, 11.7, 5.25], U_TRIM, rot=([8.8, 10.7, 4.8], "z", -22.5)),
        # Glowing crimson Nosferatu gem clasp mounted on top of the bell!
        box_el("gem_bezel", [6.8, 8.9, 3.85], [9.2, 11.1, 4.75], U_GOLD),
        box_el("gem_core", [7.25, 9.35, 3.62], [8.75, 10.65, 4.3], U_GEM, glow=True),
        # Hanging link connecting collar clasp down to ornate cat-bell
        box_el("bell_bail", [7.4, 7.9, 5.6], [8.6, 10.4, 6.8], U_GOLD),
        # Sculpted faceted obsidian-gold cat-bell sphere (stacked rounded octahedron tiers)
        box_el("bell_top", [6.0, 6.8, 4.4], [10.0, 8.1, 8.4], U_BELL),
        box_el("bell_mid", [5.2, 4.4, 3.6], [10.8, 7.0, 9.2], U_BELL),
        box_el("bell_mid_bevel_l", [4.75, 4.8, 4.2], [5.4, 6.6, 8.6], U_GOLD),
        box_el("bell_mid_bevel_r", [10.6, 4.8, 4.2], [11.25, 6.6, 8.6], U_GOLD),
        box_el("bell_equator", [4.9, 5.3, 3.3], [11.1, 6.1, 9.5], U_GOLD),
        box_el("bell_bot", [5.8, 3.2, 4.2], [10.2, 4.6, 8.6], U_BELL),
        # Tiny gilded obsidian cat-ear silhouette accents crowning the bell!
        box_el("ear_l", [5.3, 7.6, 5.6], [6.6, 9.4, 6.8], U_OBSID, rot=([6.0, 7.8, 6.2], "z", 22.5)),
        box_el("ear_r", [9.4, 7.6, 5.6], [10.7, 9.4, 6.8], U_OBSID, rot=([10.0, 7.8, 6.2], "z", -22.5)),
        # Glowing golden feline-eye chime slit carved across the front of the bell
        box_el("chime_slit", [7.35, 3.15, 3.18], [8.65, 5.15, 4.15], U_DARK, glow=True),
        box_el("chime_mouth", [6.1, 2.85, 3.55], [9.9, 3.5, 4.45], U_OBSID),
        # Gleaming golden clapper bead suspended inside the bottom rim
        box_el("clapper", [7.25, 1.9, 5.65], [8.75, 3.3, 7.15], U_GOLD, glow=True),
        # Small trailing crimson tassel ribbons below collar
        box_el("tail_l", [5.6, 7.8, 4.8], [6.4, 10.2, 5.2], U_TRIM, rot=([6.0, 10.0, 5.0], "z", 22.5)),
        box_el("tail_r", [9.6, 7.8, 4.8], [10.4, 10.2, 5.2], U_TRIM, rot=([10.0, 10.0, 5.0], "z", -22.5)),
    ]

    model = {
        "credit": "Solarion - Bell of Memories",
        "textures": {"tex": "solarion:item/bell_of_memories", "particle": "solarion:item/bell_of_memories"},
        "elements": els,
        "display": {
            "gui": {"rotation": [18, 152, 0], "translation": [0.0, 0.5, 0.0], "scale": [1.05, 1.05, 1.05]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 3.0, 0], "scale": [0.65, 0.65, 0.65]},
            "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.95, 0.95, 0.95]},
            "firstperson_righthand": {"rotation": [6, 155, -8], "translation": [-1.4, 4.4, -0.8], "scale": [0.76, 0.76, 0.76]},
            "firstperson_lefthand": {"rotation": [6, -155, 8], "translation": [1.4, 4.4, -0.8], "scale": [0.76, 0.76, 0.76]},
            "thirdperson_righthand": {"rotation": [48, 16, -12], "translation": [0.0, 2.8, 1.2], "scale": [0.68, 0.68, 0.68]},
            "thirdperson_lefthand": {"rotation": [48, -16, 12], "translation": [0.0, 2.8, 1.2], "scale": [0.68, 0.68, 0.68]},
        },
    }
    (MODELS_ITEM / "bell_of_memories.json").write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8")
    return model


def render_previews():
    sys.path.insert(0, str(ROOT / "tools"))
    import render_castle_weapons_preview as rwp
    import render_vfx_and_sigil_previews as rv

    sigils = json.loads((VFX_DIR / "sigils.json").read_text(encoding="utf-8"))

    fonts = None
    for fp in ("C:/Windows/Fonts/meiryo.ttc", "C:/Windows/Fonts/YuGothM.ttc", "C:/Windows/Fonts/segoeui.ttf"):
        if Path(fp).exists():
            try:
                fonts = (ImageFont.truetype(fp, 22), ImageFont.truetype(fp, 15), ImageFont.truetype(fp, 13))
                break
            except Exception:
                pass
    if fonts is None:
        df = ImageFont.load_default()
        fonts = (df, df, df)
    f_lg, f_md, f_sm = fonts

    def render_ortho(quads, W, H, yaw_deg, pitch_deg, scale_px, bg=(22, 16, 28, 255)):
        R = rwp.rot_x(math.radians(pitch_deg)) @ rwp.rot_y(math.radians(yaw_deg))
        rot_q = []
        for wv, uv, tarr, wn, glow in quads:
            rot_q.append((wv @ R.T, uv, tarr, R @ wn, glow))
        img = np.zeros((H, W, 4), dtype=np.float32)
        img[:, :, 0] = bg[0]; img[:, :, 1] = bg[1]; img[:, :, 2] = bg[2]; img[:, :, 3] = 255.0
        zbuf = np.full((H, W), -1e9, dtype=np.float64)
        l1 = np.array([0.45, 0.55, 0.70]); l1 /= np.linalg.norm(l1)
        l2 = np.array([-0.55, 0.25, -0.78]); l2 /= np.linalg.norm(l2)
        for wv, uv, tarr, wn, glow in rot_q:
            sx = wv[:, 0] * scale_px + W * 0.5
            sy = -wv[:, 1] * scale_px + H * 0.5
            sz = wv[:, 2]
            vn = wn if wn[2] >= 0 else -wn
            shade = 1.08 if glow >= 11 else min(1.16, 0.48 + 0.52 * max(0.0, float(np.dot(vn, l1))) + 0.22 * max(0.0, float(np.dot(vn, l2))))
            th, tw = tarr.shape[:2]
            u0, v0, u1, v1 = uv[0] / 16.0 * tw, uv[1] / 16.0 * th, uv[2] / 16.0 * tw, uv[3] / 16.0 * th
            uvc = np.array([[u0, v0], [u1, v0], [u1, v1], [u0, v1]], dtype=np.float64)
            for i0, i1, i2 in ((0, 1, 2), (0, 2, 3)):
                x0, x1, x2 = sx[i0], sx[i1], sx[i2]
                y0, y1, y2 = sy[i0], sy[i1], sy[i2]
                minx = max(0, int(math.floor(min(x0, x1, x2))))
                maxx = min(W - 1, int(math.ceil(max(x0, x1, x2))))
                miny = max(0, int(math.floor(min(y0, y1, y2))))
                maxy = min(H - 1, int(math.ceil(max(y0, y1, y2))))
                if minx > maxx or miny > maxy:
                    continue
                denom = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
                if abs(denom) < 1e-9:
                    continue
                pxs = np.arange(minx, maxx + 1, dtype=np.float64)[None, :] + 0.5
                pys = np.arange(miny, maxy + 1, dtype=np.float64)[:, None] + 0.5
                w0 = ((y1 - y2) * (pxs - x2) + (x2 - x1) * (pys - y2)) / denom
                w1 = ((y2 - y0) * (pxs - x2) + (x0 - x2) * (pys - y2)) / denom
                w2 = 1.0 - w0 - w1
                inside = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
                if not np.any(inside):
                    continue
                depth = w0 * sz[i0] + w1 * sz[i1] + w2 * sz[i2]
                sub_z = zbuf[miny:maxy + 1, minx:maxx + 1]
                mask = inside & (depth > sub_z)
                if not np.any(mask):
                    continue
                tu = np.clip((w0 * uvc[i0, 0] + w1 * uvc[i1, 0] + w2 * uvc[i2, 0]).astype(np.int32), 0, tw - 1)
                tv = np.clip((w0 * uvc[i0, 1] + w1 * uvc[i1, 1] + w2 * uvc[i2, 1]).astype(np.int32), 0, th - 1)
                tc = tarr[tv, tu]
                mask = mask & (tc[:, :, 3] >= 120)
                if not np.any(mask):
                    continue
                sub_z[mask] = depth[mask]
                sub_img = img[miny:maxy + 1, minx:maxx + 1]
                for c in range(3):
                    sub_img[:, :, c] = np.where(mask, np.clip(tc[:, :, c].astype(np.float32) * shade, 0, 255), sub_img[:, :, c])
        return Image.fromarray(img.astype(np.uint8), "RGBA")

    specs = [
        ("demon_grimoire", "魔人の魔導書 (demon_grimoire) — 3Dモデル & 上空6層「demon_grimoire_sigil」+ 赤い光柱",
         "demon_grimoire_sigil", True),
        ("bell_of_memories", "思い出の鈴 (bell_of_memories) — 3Dモデル & 召喚6層「satarat_summon_circle」",
         "satarat_summon_circle", False),
    ]
    for name, title, sigil_key, draw_pillar in specs:
        model_data, quads = rwp.validate_and_build_quads(name)
        sheet = Image.new("RGBA", (1280, 680), (14, 10, 20, 255))
        dr = ImageDraw.Draw(sheet)
        dr.text((22, 14), title, fill=(252, 232, 238), font=f_lg)

        # Row 1: Front / Side / Back / GUI (+ 32px mini)
        views = [
            ("正面 (Front)", 180, 6, 15.0),
            ("側面 (Side)", 90, 6, 15.0),
            ("背面 (Back)", 0, 6, 15.0),
        ]
        for i, (lbl, yaw, pitch, sc) in enumerate(views):
            x0 = 22 + i * 214
            im = render_ortho(quads, 198, 250, yaw, pitch, sc)
            sheet.alpha_composite(im, (x0, 56))
            dr.rectangle([x0, 56, x0 + 198, 306], outline=(108, 64, 88, 255), width=2)
            dr.text((x0 + 8, 282), lbl, fill=(232, 212, 224), font=f_sm)

        # GUI slot
        gx0 = 22
        gx_disp = model_data["display"]["gui"]
        gui_q = rwp.apply_item_transform_mc(quads, gx_disp)
        gui_im = render_ortho(gui_q, 210, 250, 0, 0, 15.0, bg=(139, 139, 139, 255))
        sheet.alpha_composite(gui_im, (gx0, 326))
        dr.rectangle([gx0, 326, gx0 + 210, 576], outline=(255, 255, 255, 255), width=2)
        mini = gui_im.resize((32, 32), Image.Resampling.NEAREST)
        sheet.alpha_composite(mini, (gx0 + 168, 336))
        dr.rectangle([gx0 + 168, 336, gx0 + 200, 368], outline=(255, 255, 255, 255), width=1)
        dr.text((gx0 + 8, 552), "GUI (右上に32px)", fill=(252, 248, 250), font=f_sm)

        # First-person preview
        fp_q = rwp.apply_item_transform_mc(quads, model_data["display"]["firstperson_righthand"],
                                           left_hand=False, hand_anchor=(8.9, -7.8, -11.6))
        fp_im = rwp.rasterize_perspective(fp_q, 410, 250, 70, (24, 18, 34), (48, 30, 48))
        sheet.alpha_composite(fp_im, (250, 326))
        dr.rectangle([250, 326, 660, 576], outline=(108, 64, 88, 255), width=2)
        dr.text((258, 552), "一人称視点 (First-Person Right Hand)", fill=(232, 212, 224), font=f_sm)

        # Right Half: Magic Circle rendered directly from sigils.json
        dr.text((686, 56), f"魔法陣「{sigil_key}」（{len(sigils['styles'][sigil_key]['planes'])}層）", fill=(232, 212, 224), font=f_md)
        buf = rv.make_sky_bg(570, 552, "night")
        if draw_pillar:
            # Emissive descending red pillar beam behind/through overhead sigils
            h_px, w_px = buf.shape[:2]
            cx = w_px * 0.5
            for y in range(210, h_px - 30):
                for x in range(int(cx - 88), int(cx + 88)):
                    d = abs(x - cx)
                    f_out = max(0.0, 1.0 - d / 88.0) ** 2.2
                    f_mid = max(0.0, 1.0 - d / 44.0) ** 1.8
                    f_core = max(0.0, 1.0 - d / 16.0) ** 1.6
                    buf[y, x, 0] += 180 * f_out + 220 * f_mid + 255 * f_core
                    buf[y, x, 1] += 16 * f_out + 42 * f_mid + 215 * f_core
                    buf[y, x, 2] += 36 * f_out + 72 * f_mid + 228 * f_core
            rv.render_sigil_to_buf(buf, sigils, sigil_key, 285, 220, 165, color_idx=0, age=46.0, pulse=0.8, view_pitch=58)
        else:
            # Satarat summoning circle layered violet + golden + crimson
            rv.render_sigil_to_buf(buf, sigils, sigil_key, 285, 286, 200, color_idx=0, age=64.0, pulse=0.75, view_pitch=24)
        sheet.paste(Image.fromarray(np.clip(buf, 0, 255).astype(np.uint8)), (686, 84))
        dr.rectangle([686, 84, 1256, 636], outline=(110, 56, 88, 255), width=2)

        for out_dir in OUT_DIRS:
            sheet.save(out_dir / f"{name}_preview.png")
    print("Generated demon_grimoire & bell_of_memories 3D models, 64x64 textures, and preview sheets.")


if __name__ == "__main__":
    build_demon_grimoire()
    build_bell_of_memories()
    render_previews()
