"""Generate textures, bespoke 3D models, armor 256x256 texture + glow map, 2D icons, and preview sheets for:
  - Tokoyami Armor Set (常闇装備: black gothic crown, crimson-lined obsidian noble coat, shadow greaves, swift boots)
  - Violet Lightning Grimoire (紫電の魔導書: 3D indigo-violet tome w/ silver lightning rods & glowing violet core)
  - Fang Chalice (牙の聖杯: ornate gold goblet cradled by 4 vampire fangs w/ glowing blood pool & Nosferatu orb)

Run from solarion root: python tools/castle_stage3_fang_gear_art.py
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
TEX_ARMOR = ASSETS / "textures/models/armor"
MODELS_ITEM = ASSETS / "models/item"
OUT_DIRS = [
    ROOT / "build/weapon_previews",
    Path(r"C:/Users/hosshi/.gemini/antigravity/brain/9d24963a-da7b-4077-93d2-353cf25f61cc/weapon_previews"),
]
for d in (TEX_ITEM, TEX_ARMOR, MODELS_ITEM, *OUT_DIRS):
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
        el["rotation"] = {"origin": [round(v, 3) for v in rot[0]], "axis": rot[1], "angle": rot[2]}
    if glow:
        el["shade"] = False
        el["forge_data"] = {"block_light": 14, "sky_light": 14}
    default_uv = uv_map.get("all")
    for face in ("north", "south", "east", "west", "up", "down"):
        u = uv_map.get(face, default_uv)
        if u is not None:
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


def fill_box_uv(img, u, v, w, h, d, c_top, c_bot, edge=None, seed=0):
    """Fill a standard MC integer box-UV footprint starting at (u, v) for size (w, h, d)."""
    dr = ImageDraw.Draw(img)
    total_w = 2 * (d + w)
    # top/bottom strip + side wrap
    fill_grad(dr, u + d, v, u + d + 2 * w, v + d, c_top, c_bot, noise_amp=5, seed=seed)
    fill_grad(dr, u, v + d, u + total_w, v + d + h, c_top, c_bot, noise_amp=6, seed=seed + 1)
    if edge is not None:
        dr.rectangle([u, v + d, u + total_w - 1, v + d + h - 1], outline=edge)
        dr.rectangle([u + d, v, u + d + w - 1, v + d - 1], outline=edge)


def paint_glow(glow_img, u, v, w, h, col):
    dr = ImageDraw.Draw(glow_img)
    dr.rectangle([u, v, u + w - 1, v + h - 1], fill=col)


# ---------------------------------------------------------------------------
# 1. TOKOYAMI ARMOR SET (256x256 integer-box UV + emissive glow + 4 16x16 icons)
# ---------------------------------------------------------------------------
def build_tokoyami_armor():
    tex = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    glow = Image.new("RGBA", (256, 256), (0, 0, 0, 255))
    dr = ImageDraw.Draw(tex)
    dg = ImageDraw.Draw(glow)

    OBSID_HI = (36, 28, 48)
    OBSID_LO = (12, 9, 18)
    BLACK_HI = (22, 18, 30)
    BLACK_LO = (6, 5, 10)
    CRIM_HI = (172, 16, 42)
    CRIM_LO = (82, 8, 20)
    GOLD_HI = (218, 174, 82)
    GOLD_LO = (124, 84, 28)
    EDGE_DARK = (46, 36, 58, 255)
    SILV_HI = (224, 228, 238)
    SILV_LO = (128, 134, 152)
    GLOW_RED = (255, 42, 76, 255)
    GLOW_CORE = (255, 198, 212, 255)

    # Row 0 (y=0): BLACK CROWN (head) — sleek jet-black obsidian band + jagged black spires + glowing crimson jewels
    # Crown band: (9, 2, 9) at (0, 0)
    fill_box_uv(tex, 0, 0, 9, 2, 9, BLACK_HI, BLACK_LO, edge=EDGE_DARK, seed=1)
    # Single delicate antique-gold filigree bottom rim only on outer lower edge
    dr.line([(0, 10), (35, 10)], fill=GOLD_LO + (255,))
    # Center tall obsidian spire: (3, 6, 1) at (40, 0)
    fill_box_uv(tex, 40, 0, 3, 6, 1, OBSID_HI, BLACK_LO, edge=EDGE_DARK, seed=2)
    dr.line([(42, 1), (42, 5)], fill=GOLD_LO + (255,))
    # Twin stepped spires: (2, 4, 1) at (52, 0)
    fill_box_uv(tex, 52, 0, 2, 4, 1, BLACK_HI, BLACK_LO, edge=EDGE_DARK, seed=3)
    # Side wing prongs: (1, 4, 3) at (62, 0)
    fill_box_uv(tex, 62, 0, 1, 4, 3, BLACK_HI, BLACK_LO, edge=EDGE_DARK, seed=4)
    # Rear crown arch: (7, 3, 1) at (74, 0)
    fill_box_uv(tex, 74, 0, 7, 3, 1, BLACK_HI, BLACK_LO, edge=EDGE_DARK, seed=5)
    # Glowing crimson crown jewel: (2, 2, 1) at (94, 0)
    fill_box_uv(tex, 94, 0, 2, 2, 1, (255, 62, 92), (168, 12, 36), seed=6)
    paint_glow(glow, 94, 1, 6, 2, GLOW_RED)
    paint_glow(glow, 95, 1, 2, 1, GLOW_CORE)
    paint_glow(glow, 42, 3, 1, 2, GLOW_RED)

    # Row 1 (y=32): CHEST COAT + HIGH CRIMSON COLLAR + CHEST CREST + BELT
    fill_box_uv(tex, 0, 32, 9, 12, 5, OBSID_HI, OBSID_LO, edge=EDGE_DARK, seed=10)
    dr.line([(9, 37), (9, 48)], fill=CRIM_HI + (255,))
    dr.line([(10, 37), (10, 48)], fill=GOLD_LO + (255,))
    # Double-breasted front plate (8, 7, 1) at (32, 32)
    fill_box_uv(tex, 32, 32, 8, 7, 1, BLACK_HI, OBSID_LO, edge=EDGE_DARK, seed=11)
    for y in (34, 36, 38):
        dr.point((34, y), fill=GOLD_HI + (255,))
        dr.point((39, y), fill=GOLD_HI + (255,))
    # Glowing crimson chest crest (3, 3, 1) at (54, 32)
    fill_box_uv(tex, 54, 32, 3, 3, 1, (255, 48, 82), CRIM_LO, edge=GOLD_HI + (255,), seed=12)
    paint_glow(glow, 55, 33, 3, 3, GLOW_RED)
    paint_glow(glow, 56, 34, 1, 1, GLOW_CORE)
    # Waist sash / belt (10, 2, 6) at (66, 32)
    fill_box_uv(tex, 66, 32, 10, 2, 6, CRIM_HI, CRIM_LO, edge=(62, 12, 24, 255), seed=13)
    # Shoulder yoke (10, 3, 6) at (102, 32)
    fill_box_uv(tex, 102, 32, 10, 3, 6, BLACK_HI, BLACK_LO, edge=EDGE_DARK, seed=14)
    # High noble standing collar back (10, 6, 1) at (140, 32)
    fill_box_uv(tex, 140, 32, 10, 6, 1, CRIM_HI, CRIM_LO, edge=GOLD_LO + (255,), seed=15)
    # Collar side wings (1, 5, 5) at (166, 32)
    fill_box_uv(tex, 166, 32, 1, 5, 5, CRIM_HI, BLACK_LO, edge=EDGE_DARK, seed=16)

    # Row 2 (y=54): ANIMATED 3-PANEL NOBLE CAPE (obsidian outer + crimson lining + gold edge)
    fill_box_uv(tex, 0, 54, 9, 18, 1, BLACK_HI, (10, 6, 16), edge=EDGE_DARK, seed=20)
    dr.line([(1, 70), (19, 70)], fill=CRIM_HI + (255,))
    dr.line([(1, 71), (19, 71)], fill=GOLD_LO + (255,))
    paint_glow(glow, 5, 62, 1, 5, GLOW_RED)
    fill_box_uv(tex, 24, 54, 5, 17, 1, OBSID_HI, BLACK_LO, edge=CRIM_LO + (255,), seed=21)
    dr.line([(25, 69), (35, 69)], fill=GOLD_LO + (255,))

    # Row 3 (y=80): ARMS + PAULDRONS + VAMPIRE FANG CLASPS + GAUNTLETS
    fill_box_uv(tex, 0, 80, 5, 12, 5, OBSID_HI, OBSID_LO, edge=EDGE_DARK, seed=30)
    fill_box_uv(tex, 24, 80, 6, 4, 6, BLACK_HI, BLACK_LO, edge=EDGE_DARK, seed=31)
    fill_box_uv(tex, 52, 80, 2, 4, 6, OBSID_HI, CRIM_LO, edge=GOLD_LO + (255,), seed=32)
    fill_box_uv(tex, 122, 80, 1, 3, 2, (248, 242, 232), (188, 164, 152), edge=CRIM_LO + (255,), seed=33)
    fill_box_uv(tex, 72, 80, 5, 5, 5, BLACK_HI, BLACK_LO, edge=EDGE_DARK, seed=34)
    paint_glow(glow, 77, 87, 3, 1, GLOW_RED)
    fill_box_uv(tex, 96, 80, 5, 2, 6, CRIM_HI, CRIM_LO, edge=GOLD_LO + (255,), seed=35)

    # Row 4 (y=112): LEGS — WAIST SASH + TASSETS + SHADOW GREAVES
    fill_box_uv(tex, 0, 112, 9, 3, 6, BLACK_HI, BLACK_LO, edge=EDGE_DARK, seed=40)
    fill_box_uv(tex, 34, 112, 3, 3, 1, GOLD_HI, GOLD_LO, edge=CRIM_HI + (255,), seed=41)
    paint_glow(glow, 36, 114, 1, 1, GLOW_RED)
    fill_box_uv(tex, 46, 112, 1, 7, 5, OBSID_HI, CRIM_LO, edge=EDGE_DARK, seed=42)
    fill_box_uv(tex, 62, 112, 8, 8, 1, BLACK_HI, BLACK_LO, edge=CRIM_LO + (255,), seed=43)
    fill_box_uv(tex, 84, 112, 5, 9, 5, OBSID_HI, OBSID_LO, edge=EDGE_DARK, seed=44)
    fill_box_uv(tex, 108, 112, 4, 3, 1, BLACK_HI, OBSID_LO, edge=GOLD_LO + (255,), seed=45)
    paint_glow(glow, 110, 114, 2, 1, GLOW_RED)
    fill_box_uv(tex, 122, 112, 1, 7, 2, BLACK_HI, CRIM_LO, edge=EDGE_DARK, seed=46)

    # Row 5 (y=144): BOOTS — OBSIDIAN SABATONS + CRIMSON CUFFS + SILVER SPURS
    fill_box_uv(tex, 0, 144, 5, 5, 5, BLACK_HI, BLACK_LO, edge=EDGE_DARK, seed=50)
    fill_box_uv(tex, 24, 144, 6, 2, 6, CRIM_HI, CRIM_LO, edge=EDGE_DARK, seed=51)
    fill_box_uv(tex, 52, 144, 5, 3, 7, OBSID_HI, BLACK_LO, edge=EDGE_DARK, seed=52)
    paint_glow(glow, 59, 152, 3, 1, GLOW_RED)
    fill_box_uv(tex, 80, 144, 1, 2, 3, SILV_HI, SILV_LO, edge=BLACK_LO + (255,), seed=53)

    tex.save(TEX_ARMOR / "tokoyami_armor_3d.png")
    glow.save(TEX_ARMOR / "tokoyami_armor_3d_glow.png")

    # 4 Crisp 16x16 Inventory Icons
    def save_icon(name, rows, pal):
        im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        for y, row in enumerate(rows):
            for x, ch in enumerate(row):
                if ch != ".":
                    im.putpixel((x, y), pal[ch])
        im.save(TEX_ITEM / f"{name}.png")
        (MODELS_ITEM / f"{name}.json").write_text(json.dumps({
            "parent": "minecraft:item/generated",
            "textures": {"layer0": f"solarion:item/{name}"},
        }, indent=2) + "\n", encoding="utf-8")
        return im

    pal = {
        "K": (12, 8, 18, 255),
        "D": (34, 24, 48, 255),
        "M": (62, 46, 82, 255),
        "G": (214, 168, 72, 255),
        "Y": (248, 218, 128, 255),
        "R": (182, 20, 48, 255),
        "B": (255, 58, 92, 255),
        "W": (255, 224, 232, 255),
        "I": (242, 234, 222, 255),
    }

    # Crown icon — unmistakable Black Gothic Crown with jagged spikes & glowing crimson center gem!
    crown_rows = [
        "................",
        ".......KK.......",
        "......KMDK......",
        "..KK..KGDK..KK..",
        ".KMDK.KDGK.KDMK.",
        ".KDMK.KRDK.KMDK.",
        ".KDGGKKBWKKGGDK.",
        ".KDMMKKRRKKMMDK.",
        ".KDDDDKDDKDDDDK.",
        ".KGGGGGGGGGGGGK.",
        ".KYYGRRBBYYGGYK.",
        "..KKKKKKKKKKKK..",
        "................",
        "................",
        "................",
        "................",
    ]
    ic_crown = save_icon("tokoyami_crown", crown_rows, pal)

    coat_rows = [
        "..KKK.KKKK.KKK..",
        ".KRRKKRRRRKKRRK.",
        "KIKRKKRRRRKKRKIK",
        "KDGMDDRRGRRDMGDK",
        "KDMDDDDWBDDDDMDK",
        ".KK.KDDGGDDK.KK.",
        "....KDGDDGDK....",
        "....KDDRRDDK....",
        "....KGGGGGGK....",
        "....KDRRRRDK....",
        "...KDDRDDDRDK...",
        "...KDMR..RMDK...",
        "...KDMK..KMDK...",
        "...KGGK..KGGK...",
        "....KK....KK....",
        "................",
    ]
    ic_coat = save_icon("tokoyami_coat", coat_rows, pal)

    greaves_rows = [
        "................",
        "..KKKKKKKKKKKK..",
        "..KRRRRBBRRRRK..",
        "..KGGGGGGGGGGK..",
        "..KDDDDKKDDDDK..",
        "..KDMDK..KDMDK..",
        "..KGDGK..KGDGK..",
        "..KRBRK..KRBRK..",
        "..KDMDK..KDMDK..",
        "..KDDDK..KDDDK..",
        "..KDDDK..KDDDK..",
        "..KMDMK..KMDMK..",
        "..KGGGK..KGGGK..",
        "...KKK....KKK...",
        "................",
        "................",
    ]
    ic_greaves = save_icon("tokoyami_greaves", greaves_rows, pal)

    boots_rows = [
        "................",
        "................",
        "................",
        "..KKKK....KKKK..",
        "..KRRK....KRRK..",
        "..KGGK....KGGK..",
        "..KDMK....KDMK..",
        "..KDDK....KDDK..",
        ".KMDMK....KMDMK.",
        ".KDDDK....KDDDK.",
        "KDDBDMK..KMDBDDK",
        "KGGGGDK..KDGGGGK",
        "KKKKKKK..KKKKKKK",
        "................",
        "................",
        "................",
    ]
    ic_boots = save_icon("tokoyami_boots", boots_rows, pal)

    return tex, glow, (ic_crown, ic_coat, ic_greaves, ic_boots)


# ---------------------------------------------------------------------------
# 2. VIOLET LIGHTNING GRIMOIRE (64x64 + 28-element 3D tome)
# ---------------------------------------------------------------------------
def build_violet_lightning_grimoire():
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 255))
    d = ImageDraw.Draw(img)

    # Region A (0,0)-(32,32): Deep midnight indigo-violet leather cover w/ silver storm filigree
    fill_grad(d, 0, 0, 32, 32, (38, 22, 68), (18, 10, 36), noise_amp=7, seed=201)
    d.rectangle([0, 0, 31, 31], outline=(14, 8, 26, 255))
    d.rectangle([2, 2, 29, 29], outline=(198, 206, 232, 255))
    d.rectangle([3, 3, 28, 28], outline=(98, 62, 168, 255))
    # Subtle silver-violet arcane lightning lines radiating from center
    d.line([(6, 15), (12, 10), (16, 14), (24, 7)], fill=(154, 96, 255, 255))
    d.line([(7, 25), (14, 18), (19, 21), (25, 16)], fill=(154, 96, 255, 255))
    d.ellipse([8, 8, 23, 23], outline=(188, 134, 255, 255))

    # Region B (32,0)-(48,32): Ribbed violet leather spine with silver bands
    fill_grad(d, 32, 0, 48, 32, (48, 26, 82), (20, 10, 42), noise_amp=5, seed=202)
    for y in (4, 11, 19, 26):
        fill_grad(d, 32, y, 48, y + 2, (228, 236, 255), (132, 140, 178), noise_amp=3, seed=y)
        d.line([(32, y - 1), (47, y - 1)], fill=(138, 56, 235, 255))

    # Region C (48,0)-(64,32): Pale lavender-white parchment page strata
    fill_grad(d, 48, 0, 64, 32, (232, 224, 246), (186, 176, 214), noise_amp=4, seed=203)
    for y in range(1, 32, 2):
        d.line([(48, y), (63, y)], fill=(158, 146, 192, 255) if y % 4 == 1 else (214, 206, 236, 255))
    d.rectangle([48, 0, 63, 31], outline=(136, 126, 168, 255))

    # Region D (0,32)-(20,52): Brushed antique silver-storm hardware
    fill_grad(d, 0, 32, 20, 52, (232, 238, 252), (128, 136, 168), noise_amp=5, seed=204)
    d.rectangle([0, 32, 19, 51], outline=(76, 80, 108, 255))
    d.rectangle([2, 34, 17, 49], outline=(248, 250, 255, 255))

    # Region E (20,32)-(44,56): Crackling glowing violet lightning core jewel
    for y in range(32, 56):
        for x in range(20, 44):
            dx, dy = (x - 31.5) / 10.5, (y - 43.5) / 10.5
            r = math.hypot(dx, dy)
            if r < 0.24:
                col = (255, 248, 255, 255)
            elif r < 0.50:
                col = (206, 128, 255, 255)
            elif r < 0.80:
                col = (142, 42, 242, 255)
            else:
                col = (68, 14, 132, 255)
            d.point((x, y), fill=col)
    # Crisp white lightning bolt rune across core center
    d.line([(33, 34), (28, 43), (34, 43), (29, 52)], fill=(255, 255, 255, 255), width=2)

    # Region F (44,32)-(64,52): Royal violet-silver silk bookmark ribbon
    fill_grad(d, 44, 32, 64, 52, (152, 54, 242), (62, 14, 118), noise_amp=4, seed=205)
    d.line([(46, 32), (46, 51)], fill=(224, 232, 255, 255))
    d.line([(61, 32), (61, 51)], fill=(224, 232, 255, 255))

    # Region G (0,52)-(64,64): Dark gunmetal lightning-rod steel
    fill_grad(d, 0, 52, 64, 64, (98, 92, 128), (38, 32, 54), noise_amp=4, seed=206)

    img.save(TEX_ITEM / "violet_lightning_grimoire.png")

    U_COVER = {"all": uv16(0, 0, 32, 32)}
    U_SPINE = {"all": uv16(32, 0, 48, 32)}
    U_PAGE = {"all": uv16(48, 0, 64, 32)}
    U_SILV = {"all": uv16(0, 32, 20, 52)}
    U_CORE = {"all": uv16(20, 32, 44, 56)}
    U_RIB = {"all": uv16(44, 32, 64, 52)}
    U_ROD = {"all": uv16(0, 52, 64, 64)}

    els = [
        box_el("pages_main", [3.9, 2.3, 6.2], [12.3, 13.7, 9.8], U_PAGE),
        box_el("pages_silver_edge", [12.15, 2.4, 6.45], [12.45, 13.6, 9.55], U_SILV),
        box_el("cover_front", [3.2, 1.8, 5.1], [12.8, 14.2, 6.2], U_COVER),
        box_el("cover_back", [3.2, 1.8, 9.8], [12.8, 14.2, 10.9], U_COVER),
        box_el("trim_ft", [3.7, 13.3, 4.88], [12.3, 13.85, 5.15], U_SILV),
        box_el("trim_fb", [3.7, 2.15, 4.88], [12.3, 2.7, 5.15], U_SILV),
        box_el("trim_fl", [3.7, 2.7, 4.88], [4.25, 13.3, 5.15], U_SILV),
        box_el("trim_fr", [11.75, 2.7, 4.88], [12.3, 13.3, 5.15], U_SILV),
        box_el("trim_bt", [3.7, 13.3, 10.85], [12.3, 13.85, 11.12], U_SILV),
        box_el("trim_bb", [3.7, 2.15, 10.85], [12.3, 2.7, 11.12], U_SILV),
        box_el("trim_bl", [3.7, 2.7, 10.85], [4.25, 13.3, 11.12], U_SILV),
        box_el("trim_br", [11.75, 2.7, 10.85], [12.3, 13.3, 11.12], U_SILV),
        box_el("spine_body", [2.75, 1.9, 5.4], [3.95, 14.1, 10.6], U_SPINE),
        box_el("spine_b1", [2.62, 3.2, 5.25], [3.4, 3.9, 10.75], U_SILV),
        box_el("spine_b2", [2.62, 6.2, 5.25], [3.4, 6.9, 10.75], U_SILV),
        box_el("spine_b3", [2.62, 9.1, 5.25], [3.4, 9.8, 10.75], U_SILV),
        box_el("spine_b4", [2.62, 12.1, 5.25], [3.4, 12.8, 10.75], U_SILV),
        box_el("clasp_tr", [11.6, 12.9, 4.75], [13.05, 14.45, 6.35], U_SILV),
        box_el("clasp_br", [11.6, 1.55, 4.75], [13.05, 3.1, 6.35], U_SILV),
        box_el("clasp_tr_b", [11.6, 12.9, 9.65], [13.05, 14.45, 11.25], U_SILV),
        box_el("clasp_br_b", [11.6, 1.55, 9.65], [13.05, 3.1, 11.25], U_SILV),
        # Twin lightning-rod conductor spires jutting sharply from outer corners
        box_el("rod_top", [12.5, 13.8, 4.9], [13.25, 15.9, 5.6], U_ROD, rot=([12.8, 14.1, 5.2], "z", -22.5)),
        box_el("rod_tip_t", [12.85, 15.35, 5.0], [13.6, 16.05, 5.5], U_CORE, glow=True),
        box_el("rod_bot", [12.5, 0.1, 4.9], [13.25, 2.2, 5.6], U_ROD, rot=([12.8, 1.9, 5.2], "z", 22.5)),
        box_el("rod_tip_b", [12.85, -0.05, 5.0], [13.6, 0.65, 5.5], U_CORE, glow=True),
        box_el("lock_strap", [12.25, 7.1, 5.0], [12.95, 8.9, 11.0], U_ROD),
        box_el("lock_buckle", [12.4, 7.45, 4.8], [13.05, 8.55, 6.0], U_SILV),
        box_el("core_bezel_a", [6.15, 6.15, 4.72], [9.85, 9.85, 5.15], U_SILV),
        box_el("core_bezel_b", [6.15, 6.15, 4.70], [9.85, 9.85, 5.12], U_SILV, rot=([8.0, 8.0, 4.9], "z", 45)),
        box_el("core_gem", [6.75, 6.75, 4.48], [9.25, 9.25, 4.95], U_CORE, glow=True),
        box_el("back_seal", [6.9, 6.9, 10.95], [9.1, 9.1, 11.25], U_CORE, glow=True),
        box_el("ribbon_upper", [7.5, -0.4, 7.5], [8.6, 2.5, 8.1], U_RIB, rot=([8.0, 2.4, 7.8], "x", 22.5)),
    ]

    model = {
        "credit": "Solarion - Violet Lightning Grimoire",
        "textures": {"tex": "solarion:item/violet_lightning_grimoire", "particle": "solarion:item/violet_lightning_grimoire"},
        "elements": els,
        "display": {
            "gui": {"rotation": [24, 146, 0], "translation": [0.0, 0.2, 0.0], "scale": [0.92, 0.92, 0.92]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 3.0, 0], "scale": [0.55, 0.55, 0.55]},
            "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.85, 0.85, 0.85]},
            "firstperson_righthand": {"rotation": [8, 152, -6], "translation": [-1.2, 4.2, -0.8], "scale": [0.68, 0.68, 0.68]},
            "firstperson_lefthand": {"rotation": [8, -152, 6], "translation": [1.2, 4.2, -0.8], "scale": [0.68, 0.68, 0.68]},
            "thirdperson_righthand": {"rotation": [64, 16, -24], "translation": [0.0, 2.6, 1.8], "scale": [0.62, 0.62, 0.62]},
            "thirdperson_lefthand": {"rotation": [64, -16, 24], "translation": [0.0, 2.6, 1.8], "scale": [0.62, 0.62, 0.62]},
        },
    }
    (MODELS_ITEM / "violet_lightning_grimoire.json").write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8")
    return model


# ---------------------------------------------------------------------------
# 3. FANG CHALICE (64x64 + 26-element ornate golden chalice w/ 4 vampire fangs)
# ---------------------------------------------------------------------------
def build_fang_chalice():
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 255))
    d = ImageDraw.Draw(img)

    # Region A (0,0)-(32,32): Ornate antique gold fluted metal
    fill_grad(d, 0, 0, 32, 32, (252, 214, 118), (158, 106, 34), noise_amp=5, seed=301)
    d.rectangle([0, 0, 31, 31], outline=(104, 66, 20, 255))
    for x in range(4, 28, 6):
        d.line([(x, 2), (x, 29)], fill=(255, 236, 168, 255))
        d.line([(x + 1, 2), (x + 1, 29)], fill=(128, 84, 26, 255))

    # Region B (32,0)-(64,32): Glowing crimson blood pool inside chalice
    for y in range(0, 32):
        for x in range(32, 64):
            r = math.hypot((x - 47.5) / 15.0, (y - 15.5) / 15.0)
            if r < 0.35:
                c = (255, 92, 118, 255)
            elif r < 0.72:
                c = (212, 18, 48, 255)
            else:
                c = (118, 8, 24, 255)
            d.point((x, y), fill=c)
    d.ellipse([39, 8, 44, 12], fill=(255, 206, 214, 255))

    # Region C (0,32)-(24,64): Vampire fang ivory (tip tinted dark crimson blood!)
    fill_grad(d, 0, 32, 24, 64, (252, 246, 236), (192, 178, 166), noise_amp=3, seed=302)
    fill_grad(d, 0, 32, 24, 42, (238, 32, 62), (248, 236, 224), noise_amp=2, seed=303)

    # Region D (24,32)-(44,52): Glowing crimson Nosferatu orb jewel
    for y in range(32, 52):
        for x in range(24, 44):
            r = math.hypot((x - 33.5) / 9.5, (y - 41.5) / 9.5)
            if r < 0.28:
                c = (255, 236, 242, 255)
            elif r < 0.62:
                c = (238, 38, 72, 255)
            else:
                c = (128, 8, 28, 255)
            d.point((x, y), fill=c)
    d.rectangle([29, 36, 31, 38], fill=(255, 255, 255, 255))

    # Region E (44,32)-(64,64): Deep obsidian-crimson velvet base trim
    fill_grad(d, 44, 32, 64, 64, (58, 20, 44), (24, 8, 18), noise_amp=4, seed=304)
    d.rectangle([44, 32, 63, 63], outline=(214, 168, 72, 255))

    img.save(TEX_ITEM / "fang_chalice.png")

    U_GOLD = {"all": uv16(0, 0, 32, 32)}
    U_BLOOD = {"all": uv16(32, 0, 64, 32)}
    U_FANG = {"all": uv16(0, 32, 24, 64)}
    U_ORB = {"all": uv16(24, 32, 44, 52)}
    U_VELV = {"all": uv16(44, 32, 64, 64)}

    els = [
        # Wide gilded gothic pedestal base
        box_el("base_bottom", [4.8, 0.4, 4.8], [11.2, 1.35, 11.2], U_GOLD),
        box_el("base_velvet", [5.2, 1.3, 5.2], [10.8, 1.9, 10.8], U_VELV),
        box_el("base_tier2", [5.9, 1.85, 5.9], [10.1, 2.7, 10.1], U_GOLD),
        # Fluted slender stem + Nosferatu orb centerpiece cradle!
        box_el("stem_lower", [7.1, 2.6, 7.1], [8.9, 5.1, 8.9], U_GOLD),
        box_el("orb_cage_top", [6.4, 6.2, 6.4], [9.6, 6.9, 9.6], U_GOLD),
        box_el("orb_cage_bot", [6.4, 4.5, 6.4], [9.6, 5.2, 9.6], U_GOLD),
        box_el("nosferatu_orb", [6.7, 4.95, 6.7], [9.3, 6.45, 9.3], U_ORB, glow=True),
        box_el("stem_upper", [6.9, 6.8, 6.9], [9.1, 8.3, 9.1], U_GOLD),
        # Flared cup bowl (stacked octagons + glowing crimson blood pool at top!)
        box_el("cup_bottom", [5.5, 7.9, 5.5], [10.5, 9.0, 10.5], U_GOLD),
        box_el("cup_mid", [4.5, 8.9, 4.5], [11.5, 11.8, 11.5], U_GOLD),
        box_el("cup_lip_n", [4.1, 11.7, 4.1], [11.9, 13.4, 4.9], U_GOLD),
        box_el("cup_lip_s", [4.1, 11.7, 11.1], [11.9, 13.4, 11.9], U_GOLD),
        box_el("cup_lip_w", [4.1, 11.7, 4.9], [4.9, 13.4, 11.1], U_GOLD),
        box_el("cup_lip_e", [11.1, 11.7, 4.9], [11.9, 13.4, 11.1], U_GOLD),
        box_el("blood_pool", [4.85, 11.8, 4.85], [11.15, 12.85, 11.15], U_BLOOD, glow=True),
        # 4 sculpted curved ivory-crimson vampire fangs hugging & cradling the golden chalice bowl!
        box_el("fang_n_base", [7.35, 8.3, 4.0], [8.65, 11.4, 5.0], U_FANG),
        box_el("fang_n_tip", [7.55, 11.1, 3.85], [8.45, 14.1, 4.75], U_FANG, rot=([8.0, 11.2, 4.35], "x", 22.5)),
        box_el("fang_s_base", [7.35, 8.3, 11.0], [8.65, 11.4, 12.0], U_FANG),
        box_el("fang_s_tip", [7.55, 11.1, 11.25], [8.45, 14.1, 12.15], U_FANG, rot=([8.0, 11.2, 11.65], "x", -22.5)),
        box_el("fang_w_base", [4.0, 8.3, 7.35], [5.0, 11.4, 8.65], U_FANG),
        box_el("fang_w_tip", [3.85, 11.1, 7.55], [4.75, 14.1, 8.45], U_FANG, rot=([4.35, 11.2, 8.0], "z", -22.5)),
        box_el("fang_e_base", [11.0, 8.3, 7.35], [12.0, 11.4, 8.65], U_FANG),
        box_el("fang_e_tip", [11.25, 11.1, 7.55], [12.15, 14.1, 8.45], U_FANG, rot=([11.65, 11.2, 8.0], "z", 22.5)),
        # Small glowing blood drop rimming the lip
        box_el("blood_drop", [7.55, 10.6, 3.8], [8.45, 12.1, 4.35], U_BLOOD, glow=True),
        # Gilded decorative collar rings
        box_el("collar_ring_1", [5.1, 9.6, 4.35], [10.9, 10.25, 11.65], U_VELV),
        box_el("collar_ring_2", [4.35, 9.6, 5.1], [11.65, 10.25, 10.9], U_VELV),
    ]

    model = {
        "credit": "Solarion - Fang Chalice",
        "textures": {"tex": "solarion:item/fang_chalice", "particle": "solarion:item/fang_chalice"},
        "elements": els,
        "display": {
            "gui": {"rotation": [22, 42, 0], "translation": [0.0, 0.2, 0.0], "scale": [0.95, 0.95, 0.95]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 3.0, 0], "scale": [0.60, 0.60, 0.60]},
            "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.90, 0.90, 0.90]},
            "firstperson_righthand": {"rotation": [4, 24, 0], "translation": [-1.2, 4.0, -0.8], "scale": [0.72, 0.72, 0.72]},
            "firstperson_lefthand": {"rotation": [4, -24, 0], "translation": [1.2, 4.0, -0.8], "scale": [0.72, 0.72, 0.72]},
            "thirdperson_righthand": {"rotation": [12, 0, 0], "translation": [0.0, 3.2, 0.8], "scale": [0.62, 0.62, 0.62]},
            "thirdperson_lefthand": {"rotation": [12, 0, 0], "translation": [0.0, 3.2, 0.8], "scale": [0.62, 0.62, 0.62]},
        },
    }
    (MODELS_ITEM / "fang_chalice.json").write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8")
    return model


# ---------------------------------------------------------------------------
# 4. PREVIEW SHEETS (Armor + Close-up Black Crown, Violet Grimoire, Fang Chalice)
# ---------------------------------------------------------------------------
def build_armor_box_quads(tex_arr, glow_arr):
    """Build exact 3D quads matching TokoyamiArmorClient.java."""
    quads = []

    def add_box(px, py, pz, ox, oy, oz, w, h, d, u, v, mirror=False):
        # Convert MC armor coordinates (Y down, pixels) -> preview space (Y up, pixels)
        x0, x1 = ox, ox + w
        y0, y1 = -(oy + h), -oy
        z0, z1 = oz, oz + d
        if mirror:
            pass
        # Apply parent part offset
        cx0, cx1 = x0 + px, x1 + px
        cy0, cy1 = y0 + py, y1 + py
        cz0, cz1 = z0 + pz, z1 + pz
        # Map MC box faces to (u,v,w,h,d)
        faces = [
            ([(cx0, cy1, cz0), (cx1, cy1, cz0), (cx1, cy0, cz0), (cx0, cy0, cz0)], (0, 0, -1), (u + d, v + d, u + d + w, v + d + h)),       # front (-Z)
            ([(cx1, cy1, cz1), (cx0, cy1, cz1), (cx0, cy0, cz1), (cx1, cy0, cz1)], (0, 0, 1),  (u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h)), # back (+Z)
            ([(cx0, cy1, cz1), (cx0, cy1, cz0), (cx0, cy0, cz0), (cx0, cy0, cz1)], (-1, 0, 0), (u, v + d, u + d, v + d + h)),               # right (-X)
            ([(cx1, cy1, cz0), (cx1, cy1, cz1), (cx1, cy0, cz1), (cx1, cy0, cz0)], (1, 0, 0),  (u + d + w, v + d, u + 2 * d + w, v + d + h)), # left (+X)
            ([(cx0, cy1, cz1), (cx1, cy1, cz1), (cx1, cy1, cz0), (cx0, cy1, cz0)], (0, 1, 0),  (u + d, v, u + d + w, v + d)),               # top (+Y)
            ([(cx0, cy0, cz0), (cx1, cy0, cz0), (cx1, cy0, cz1), (cx0, cy0, cz1)], (0, -1, 0), (u + d + w, v, u + d + 2 * w, v + d)),       # bottom (-Y)
        ]
        for verts, nrm, uv_px in faces:
            uv16_f = [uv_px[0] / 16.0, uv_px[1] / 16.0, uv_px[2] / 16.0, uv_px[3] / 16.0]
            quads.append((np.array(verts, dtype=np.float64), uv16_f, tex_arr, glow_arr, np.array(nrm, dtype=np.float64)))

    # Head (offset y=0) — BLACK CROWN resting at hairline!
    add_box(0, 0, 0, -4.5, -8.8, -4.5, 9, 2, 9, 0, 0)         # circlet band
    add_box(0, 0, 0, -1.5, -14.4, -4.9, 3, 6, 1, 40, 0)       # tall central black spire
    add_box(0, 0, 0, -1.0, -11.4, -5.3, 2, 2, 1, 94, 0)       # glowing crimson front jewel
    add_box(0, 0, 0, -4.1, -12.4, -4.8, 2, 4, 1, 52, 0)       # front-left spire
    add_box(0, 0, 0, 2.1, -12.4, -4.8, 2, 4, 1, 52, 0)        # front-right spire
    add_box(0, 0, 0, -4.9, -12.2, -1.5, 1, 4, 3, 62, 0)       # right wing prong
    add_box(0, 0, 0, 3.9, -12.2, -1.5, 1, 4, 3, 62, 0)        # left wing prong
    add_box(0, 0, 0, -3.5, -11.4, 3.9, 7, 3, 1, 74, 0)        # rear gothic crown arch
    add_box(0, 0, 0, -1.0, -10.4, 4.3, 2, 2, 1, 94, 0)        # rear crimson jewel

    # Body (y=0..12 down -> 0..-12 up)
    add_box(0, 0, 0, -4.5, -0.3, -2.5, 9, 12, 5, 0, 32)
    add_box(0, 0, 0, -4.0, 0.4, -3.2, 8, 7, 1, 32, 32)
    add_box(0, 0, 0, -1.5, 1.8, -3.8, 3, 3, 1, 54, 32)
    add_box(0, 0, 0, -5.0, 7.6, -3.0, 10, 2, 6, 66, 32)
    add_box(0, 0, 0, -5.0, -0.8, -3.0, 10, 3, 6, 102, 32)
    add_box(0, 0, 0, -5.0, -5.6, 2.2, 10, 6, 1, 140, 32)      # high crimson collar
    add_box(0, 0, 0, -5.2, -4.6, -2.0, 1, 5, 5, 166, 32)
    add_box(0, 0, 0, 4.2, -4.6, -2.0, 1, 5, 5, 166, 32)
    # Noble cape (back)
    add_box(0, 0, 0, -4.5, 0.2, 3.1, 9, 18, 1, 0, 54)
    add_box(0, 0, 0, 4.2, 0.4, 3.2, 5, 17, 1, 24, 54)
    add_box(0, 0, 0, -9.2, 0.4, 3.2, 5, 17, 1, 24, 54)

    # Waist belt & tassets
    add_box(0, 0, 0, -4.5, 9.6, -3.0, 9, 3, 6, 0, 112)
    add_box(0, 0, 0, -1.5, 9.4, -3.4, 3, 3, 1, 34, 112)
    add_box(0, 0, 0, 4.3, 11.4, -2.5, 1, 7, 5, 46, 112)
    add_box(0, 0, 0, -5.3, 11.4, -2.5, 1, 7, 5, 46, 112)
    add_box(0, 0, 0, -4.0, 11.4, 2.6, 8, 8, 1, 62, 112)

    # Arms (offset x=±5, y=-2 in preview coords)
    add_box(-5, -2, 0, -3.5, -2.4, -2.5, 5, 12, 5, 0, 80)
    add_box(-5, -2, 0, -4.5, -3.2, -3.0, 6, 4, 6, 24, 80)
    add_box(-5, -2, 0, -5.3, -1.6, -3.0, 2, 4, 6, 52, 80)
    add_box(-5, -2, 0, -2.0, -3.0, -3.6, 1, 3, 2, 122, 80)    # fang clasp
    add_box(-5, -2, 0, -3.7, 4.4, -2.5, 5, 5, 5, 72, 80)
    add_box(-5, -2, 0, -3.8, 7.6, -3.0, 5, 2, 6, 96, 80)

    add_box(5, -2, 0, -1.5, -2.4, -2.5, 5, 12, 5, 0, 80)
    add_box(5, -2, 0, -1.5, -3.2, -3.0, 6, 4, 6, 24, 80)
    add_box(5, -2, 0, 3.3, -1.6, -3.0, 2, 4, 6, 52, 80)
    add_box(5, -2, 0, 1.0, -3.0, -3.6, 1, 3, 2, 122, 80)
    add_box(5, -2, 0, -1.3, 4.4, -2.5, 5, 5, 5, 72, 80)
    add_box(5, -2, 0, -1.2, 7.6, -3.0, 5, 2, 6, 96, 80)

    # Legs (offset x=±1.9, y=-12 in preview coords)
    for sx in (-1.9, 1.9):
        add_box(sx, -12, 0, -2.5, -0.2, -2.5, 5, 9, 5, 84, 112)
        add_box(sx, -12, 0, -2.0, 3.4, -3.1, 4, 3, 1, 108, 112)
        add_box(sx, -12, 0, -2.5, 6.8, -2.5, 5, 5, 5, 0, 144)
        add_box(sx, -12, 0, -3.0, 6.4, -3.0, 6, 2, 6, 24, 144)
        add_box(sx, -12, 0, -2.5, 9.5, -3.8, 5, 3, 7, 52, 144)
    return quads


def render_previews(armor_tex, armor_glow, icons):
    sys.path.insert(0, str(ROOT / "tools"))
    import render_castle_weapons_preview as rwp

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

    def render_ortho_armor(quads, W, H, yaw_deg, pitch_deg, sc, y_center, bg=(20, 14, 26, 255)):
        R = rwp.rot_x(math.radians(pitch_deg)) @ rwp.rot_y(math.radians(yaw_deg))
        img = np.zeros((H, W, 4), dtype=np.float32)
        img[:, :, :3] = bg[:3]; img[:, :, 3] = 255.0
        zbuf = np.full((H, W), -1e9, dtype=np.float64)
        l1 = np.array([0.42, 0.55, 0.72]); l1 /= np.linalg.norm(l1)
        l2 = np.array([-0.55, 0.25, -0.78]); l2 /= np.linalg.norm(l2)
        for wv, uv, tarr, garr, wn in quads:
            rw = wv @ R.T
            rn = R @ wn
            vn = rn if rn[2] >= 0 else -rn
            shade = min(1.18, 0.50 + 0.52 * max(0.0, float(np.dot(vn, l1))) + 0.24 * max(0.0, float(np.dot(vn, l2))))
            sx = rw[:, 0] * sc + W * 0.5
            sy = -(rw[:, 1] - y_center) * sc + H * 0.5
            sz = rw[:, 2]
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
                gc = garr[tv, tu]
                mask = mask & (tc[:, :, 3] >= 120)
                if not np.any(mask):
                    continue
                sub_z[mask] = depth[mask]
                sub_img = img[miny:maxy + 1, minx:maxx + 1]
                for c in range(3):
                    lit = tc[:, :, c].astype(np.float32) * shade
                    em = gc[:, :, c].astype(np.float32)
                    val = np.where(gc[:, :, 0] > 20, np.maximum(lit, em), lit)
                    sub_img[:, :, c] = np.where(mask, np.clip(val, 0, 255), sub_img[:, :, c])
        return Image.fromarray(img.astype(np.uint8), "RGBA")

    # 1) tokoyami_armor_preview.png
    t_arr = np.array(armor_tex)
    g_arr = np.array(armor_glow)
    a_quads = build_armor_box_quads(t_arr, g_arr)
    sheet_a = Image.new("RGBA", (1280, 680), (14, 10, 20, 255))
    da = ImageDraw.Draw(sheet_a)
    da.text((22, 14), "常闇装備一式 — 黒い冠（MP回復2倍）＋貴族外套＋影脚甲＋疾駆靴（3D・耐久なし）", fill=(252, 232, 238), font=f_lg)

    for i, (lbl, yaw, pitch, sc, yc) in enumerate([
        ("正面 (Front)", 180, 4, 8.8, -5.0),
        ("側面 (Side)", 90, 4, 8.8, -5.0),
        ("背面 (Back)", 0, 4, 8.8, -5.0),
    ]):
        x0 = 22 + i * 252
        im = render_ortho_armor(a_quads, 238, 410, yaw, pitch, sc, yc)
        sheet_a.alpha_composite(im, (x0, 56))
        da.rectangle([x0, 56, x0 + 238, 466], outline=(112, 62, 92, 255), width=2)
        da.text((x0 + 8, 442), lbl, fill=(236, 216, 228), font=f_sm)

    # Crown close-up panel
    crown_q = a_quads[:9 * 6]  # 9 boxes * 6 faces = 54 quads
    cim = render_ortho_armor(crown_q, 472, 286, 152, -16, 21.0, 10.6, bg=(26, 16, 34, 255))
    sheet_a.alpha_composite(cim, (782, 56))
    da.rectangle([782, 56, 1254, 342], outline=(198, 152, 72, 255), width=2)
    da.text((794, 316), "常闇の冠 アップ（黒いゴシック冠・MP回復×2）", fill=(252, 226, 168), font=f_sm)

    # 4 Inventory icons row
    icon_labels = ("常闇の冠", "常闇の貴族外套", "常闇の影脚甲", "常闇の疾駆靴")
    for idx, (ic, lbl) in enumerate(zip(icons, icon_labels)):
        x0 = 22 + idx * 190
        y0 = 492
        da.rectangle([x0, y0, x0 + 174, y0 + 166], fill=(120, 120, 128, 255), outline=(110, 62, 88, 255), width=2)
        sheet_a.alpha_composite(ic.resize((112, 112), Image.Resampling.NEAREST), (x0 + 31, y0 + 12))
        sheet_a.alpha_composite(ic.resize((32, 32), Image.Resampling.NEAREST), (x0 + 134, y0 + 10))
        da.rectangle([x0 + 134, y0 + 10, x0 + 166, y0 + 42], outline=(255, 255, 255, 255), width=1)
        da.text((x0 + 12, y0 + 138), lbl, fill=(255, 248, 250), font=f_sm)

    for out_dir in OUT_DIRS:
        sheet_a.save(out_dir / "tokoyami_armor_preview.png")

    # 2) violet_lightning_grimoire_preview.png & 3) fang_chalice_preview.png
    def render_ortho_item(quads, W, H, yaw_deg, pitch_deg, sc, bg=(22, 16, 28, 255)):
        R = rwp.rot_x(math.radians(pitch_deg)) @ rwp.rot_y(math.radians(yaw_deg))
        img = np.zeros((H, W, 4), dtype=np.float32)
        img[:, :, :3] = bg[:3]; img[:, :, 3] = 255.0
        zbuf = np.full((H, W), -1e9, dtype=np.float64)
        l1 = np.array([0.45, 0.55, 0.70]); l1 /= np.linalg.norm(l1)
        l2 = np.array([-0.55, 0.25, -0.78]); l2 /= np.linalg.norm(l2)
        for wv, uv, tarr, wn, glow in quads:
            rw = wv @ R.T
            rn = R @ wn
            vn = rn if rn[2] >= 0 else -rn
            shade = 1.12 if glow >= 11 else min(1.16, 0.48 + 0.52 * max(0.0, float(np.dot(vn, l1))) + 0.22 * max(0.0, float(np.dot(vn, l2))))
            sx = rw[:, 0] * sc + W * 0.5
            sy = -rw[:, 1] * sc + H * 0.5
            sz = rw[:, 2]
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

    for name, title in [
        ("violet_lightning_grimoire", "紫電の魔導書 (violet_lightning_grimoire) — 連鎖紫電・鈍足＆感電DoT（自然属性）"),
        ("fang_chalice", "牙の聖杯 (fang_chalice) — 牙が支える黄金聖杯・HP/MP吸収＆被ダメ軽減"),
    ]:
        md, qs = rwp.validate_and_build_quads(name)
        sh = Image.new("RGBA", (1280, 620), (14, 10, 20, 255))
        dr = ImageDraw.Draw(sh)
        dr.text((22, 14), title, fill=(252, 232, 238), font=f_lg)
        for i, (lbl, yaw, pitch) in enumerate([
            ("正面 (Front)", 180 if "grimoire" in name else 0, 8),
            ("側面 (Side)", 90, 8),
            ("背面 (Back)", 0 if "grimoire" in name else 180, 8),
        ]):
            x0 = 22 + i * 270
            im = render_ortho_item(qs, 250, 260, yaw, pitch, 14.5)
            sh.alpha_composite(im, (x0, 56))
            dr.rectangle([x0, 56, x0 + 250, 316], outline=(108, 64, 118, 255), width=2)
            dr.text((x0 + 8, 292), lbl, fill=(232, 216, 240), font=f_sm)

        # GUI slot
        gui_q = rwp.apply_item_transform_mc(qs, md["display"]["gui"])
        gim = render_ortho_item(gui_q, 380, 260, 0, 0, 15.0, bg=(139, 139, 139, 255))
        sh.alpha_composite(gim, (842, 56))
        dr.rectangle([842, 56, 1222, 316], outline=(255, 255, 255, 255), width=2)
        mini = gim.resize((32, 32), Image.Resampling.NEAREST)
        sh.alpha_composite(mini, (1180, 66))
        dr.rectangle([1180, 66, 1212, 98], outline=(255, 255, 255, 255), width=1)
        dr.text((852, 292), "GUI (右上に32px)", fill=(252, 248, 250), font=f_sm)

        # First-person preview
        fp_q = rwp.apply_item_transform_mc(qs, md["display"]["firstperson_righthand"],
                                           left_hand=False, hand_anchor=(8.9, -7.8, -11.6))
        fp_im = rwp.rasterize_perspective(fp_q, 600, 264, 70, (24, 18, 34), (48, 30, 52))
        sh.alpha_composite(fp_im, (22, 336))
        dr.rectangle([22, 336, 622, 600], outline=(108, 64, 118, 255), width=2)
        dr.text((34, 576), "一人称視点 (First-Person Right Hand)", fill=(232, 216, 240), font=f_sm)

        # Concept art box on right
        rx0, ry0 = 644, 336
        box = Image.new("RGBA", (578, 264), (16, 10, 28, 255))
        db = ImageDraw.Draw(box, "RGBA")
        if "grimoire" in name:
            # Chain lightning visual sketch
            pts1 = [(110, 12), (96, 56), (124, 92), (104, 146), (118, 200)]
            pts2 = [(118, 168), (192, 134), (258, 166), (324, 138)]
            pts3 = [(324, 138), (392, 112), (468, 154)]
            for pts in (pts1, pts2, pts3):
                db.line(pts, fill=(148, 42, 255, 160), width=12)
                db.line(pts, fill=(216, 152, 255, 220), width=6)
                db.line(pts, fill=(255, 248, 255, 255), width=2)
            for cx, cy in ((118, 200), (324, 138), (468, 154)):
                db.ellipse([cx - 16, cy - 16, cx + 16, cy + 16], fill=(168, 62, 255, 110), outline=(242, 212, 255, 240), width=2)
            db.text((16, 232), "連鎖紫電VFX（落雷＋最大5体連鎖＋鈍足＆感電DoT）", fill=(236, 216, 255), font=f_sm)
        else:
            # Glow aura illustration
            db.ellipse([214, 52, 364, 202], fill=(228, 24, 58, 56), outline=(248, 204, 96, 190), width=3)
            db.ellipse([244, 82, 334, 172], fill=(255, 68, 98, 92), outline=(255, 232, 164, 220), width=2)
            db.text((16, 232), "オフハンド所持：命中時HP+1.5・MP+3吸収＆被ダメージ−15%", fill=(252, 228, 212), font=f_sm)
        sh.alpha_composite(box, (rx0, ry0))
        dr.rectangle([rx0, ry0, rx0 + 578, ry0 + 264], outline=(108, 64, 118, 255), width=2)

        for out_dir in OUT_DIRS:
            sh.save(out_dir / f"{name}_preview.png")


if __name__ == "__main__":
    a_tex, a_glow, a_icons = build_tokoyami_armor()
    build_violet_lightning_grimoire()
    build_fang_chalice()
    render_previews(a_tex, a_glow, a_icons)
    print("Generated tokoyami armor, violet_lightning_grimoire, fang_chalice assets & previews.")
