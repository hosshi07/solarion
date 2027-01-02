"""Generate closed + open 3D item models, 64x64 texture atlas, UI sprites,
and studio previews for solarion:sword_grimoire (剣の魔導書).

- models/item/sword_grimoire.json      (DEFAULT — closed heavy arcane tome w/ overrides)
- models/item/sword_grimoire_open.json (CASTING — open spread w/ hovering 3-sword crest)

Run from repo root: python tools/sword_grimoire_art.py
"""
from __future__ import annotations

import json
import math
from pathlib import Path
from typing import Any

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
MODEL_DIR = ROOT / "src/main/resources/assets/solarion/models/item"
TEX_DIR = ROOT / "src/main/resources/assets/solarion/textures/item"
UI_DIR = ROOT / "src/main/resources/assets/solarion/textures/gui/abilities"
ARTIFACT_DIR = Path(
    r"C:\Users\tossh\.gemini\antigravity\brain\29beaf00-80b7-43be-a113-d901612868be"
)
for d in (MODEL_DIR, TEX_DIR, UI_DIR, ARTIFACT_DIR):
    d.mkdir(parents=True, exist_ok=True)


def hx(s: str, a: int = 255) -> tuple[int, int, int, int]:
    s = s.lstrip("#")
    return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), a)


def h2(x: int, y: int, seed: int = 0) -> float:
    n = (x * 374761393 + y * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


# ---------------------------------------------------------------------------
# Palette: Royal Indigo Leather, Antique Brass, Aged Ivory Pages, 3 Swords + Optimus Core
# ---------------------------------------------------------------------------
IND_0 = hx("#10142a")
IND_1 = hx("#1c2448")
IND_2 = hx("#2a3769")
IND_3 = hx("#405396")

GOLD_0 = hx("#754c12")
GOLD_1 = hx("#b07b24")
GOLD_2 = hx("#e8be54")
GOLD_3 = hx("#ffefa8")

PAGE_0 = hx("#b6a78b")
PAGE_1 = hx("#d4c8ae")
PAGE_2 = hx("#ece4d0")
PAGE_3 = hx("#fcf8ec")

IRON_0 = hx("#526173")
IRON_1 = hx("#8fa1b5")
IRON_2 = hx("#ccd8e6")
IRON_3 = hx("#f4f9ff")

DIAM_0 = hx("#127e99")
DIAM_1 = hx("#28c7e0")
DIAM_2 = hx("#7ef2ff")
DIAM_W = hx("#edffff")

INK_BLUE = hx("#2b4b8c")
CORE_0 = hx("#167aa8")
CORE_1 = hx("#3ec7f0")
CORE_2 = hx("#8cf0ff")
CORE_W = hx("#f5ffff")


# ---------------------------------------------------------------------------
# 1. 64x64 Material Atlas (4x2 tiles of 16x16px, MC UV 4x4 per tile)
# ---------------------------------------------------------------------------
TILES = {
    "leather":    (0, 0),  # deep royal indigo embossed cover leather
    "gold":       (4, 0),  # antique gilded brass trim, corners & clasps
    "pages_edge": (8, 0),  # stacked ivory page edges with fine dark lines
    "page_face":  (12, 0), # open parchment page with arcane sword diagram ink
    "cover_hero": (0, 4),  # ornate front cover medallion (3-sword emblem + bezel)
    "core":       (4, 4),  # luminous Optimus Core cyan crystal jewel
    "spine":      (8, 4),  # ribbed indigo spine with brass bands
    "iron":       (12, 4), # gleaming silver-iron forged steel
}


def build_atlas() -> Image.Image:
    S = 64
    img = Image.new("RGBA", (S, S), (0, 0, 0, 255))
    px = img.load()

    def fill(name: str, fn):
        ux, vy = TILES[name]
        x0, y0 = ux * 4, vy * 4
        for dy in range(16):
            for dx in range(16):
                px[x0 + dx, y0 + dy] = fn(dx, dy)

    # Embossed leather with fine gold border pinstripe
    fill("leather", lambda x, y: (
        GOLD_2 if ((x == 1 or x == 14) and 1 <= y <= 14) or ((y == 1 or y == 14) and 1 <= x <= 14) else
        IND_0 if (x == 0 or x == 15 or y == 0 or y == 15) else
        IND_3 if ((x + y) % 5 == 0 and h2(x, y, 7) > 0.65) else
        IND_2 if h2(x, y, 3) > 0.55 else IND_1
    ))

    # Gilded brass filigree
    fill("gold", lambda x, y: (
        GOLD_3 if (y <= 1 or (x == 1 and y < 12)) else
        GOLD_0 if (y >= 14 or x == 15) else
        GOLD_2 if ((x + y) % 3 != 0 and h2(x, y, 13) > 0.25) else GOLD_1
    ))

    # Stacked page edges (horizontal paper striations + gilded top edge)
    fill("pages_edge", lambda x, y: (
        GOLD_1 if (x == 0 or x == 15) else
        PAGE_0 if y % 3 == 0 else
        PAGE_3 if y % 3 == 1 and h2(x, y, 21) > 0.35 else
        PAGE_2 if y % 3 == 1 else PAGE_1
    ))

    # Open parchment page with crisp ink lines, sword rune diagram & gold corner
    def page_face(x, y):
        if x == 0 or x == 15 or y == 0 or y == 15:
            return PAGE_0
        if (x in (2, 13) and 2 <= y <= 13) or (y in (2, 13) and 2 <= x <= 13):
            return GOLD_1 if (x + y) % 2 == 0 else PAGE_1
        dx, dy = abs(x - 7.5), abs(y - 7.5)
        if 4 <= y <= 11 and x == 7:
            return INK_BLUE
        if y == 9 and 5 <= x <= 9:
            return GOLD_1
        if y in (4, 6, 8, 10) and ((3 <= x <= 5) or (10 <= x <= 12)) and h2(x, y, 31) > 0.25:
            return INK_BLUE
        if abs(dx - dy) < 0.8 and 5 <= x <= 10 and 4 <= y <= 9:
            return DIAM_1 if (x + y) % 2 == 0 else IRON_1
        return PAGE_3 if h2(x, y, 37) > 0.52 else PAGE_2
    fill("page_face", page_face)

    # Ornate front cover medallion with iron/gold/diamond 3-sword crest & cyan center
    def cover_hero(x, y):
        if x in (0, 15) or y in (0, 15):
            return GOLD_2 if (x + y) % 2 == 0 else GOLD_0
        if x in (1, 14) or y in (1, 14):
            return IND_0
        dx, dy = x - 7.5, y - 7.5
        d = math.hypot(dx, dy)
        if 5.2 <= d <= 6.2:
            return GOLD_3 if (dx + dy) < 0 else GOLD_2
        if abs(dx + dy) < 0.7 and -5.0 <= dy <= 3.0:
            return IRON_3 if dy < -2 else IRON_2
        if abs(dx - dy) < 0.7 and -5.0 <= dy <= 3.0:
            return DIAM_W if dy < -2 else DIAM_2
        if abs(dx) < 0.85 and -5.5 <= dy <= 4.0:
            return GOLD_3 if dy < -1 else GOLD_2
        if d < 2.2:
            return CORE_W if d < 1.1 else CORE_2
        if d < 3.1:
            return CORE_0
        return IND_2 if h2(x, y, 41) > 0.5 else IND_1
    fill("cover_hero", cover_hero)

    # Luminous cyan Optimus Core crystal
    def core_tile(x, y):
        d = math.hypot(x - 7.5, y - 7.5)
        if abs(x - 7.5) + abs(y - 7.5) < 3.0:
            return CORE_W
        if d < 5.0:
            return CORE_2 if (x + y) < 16 else CORE_1
        return CORE_1 if d < 6.8 else CORE_0
    fill("core", core_tile)

    # Ribbed indigo leather spine with gilded raised bands
    fill("spine", lambda x, y: (
        GOLD_3 if y in (3, 12) else
        GOLD_2 if y in (2, 4, 11, 13) else
        GOLD_0 if y in (5, 10) else
        IND_0 if x in (0, 15) else
        IND_3 if x in (6, 7, 8, 9) and y in (7, 8) else
        IND_2 if (x % 3 == 1) else IND_1
    ))

    # Gleaming silver-iron forged steel with crisp fuller highlight
    def iron_tile(x, y):
        if x in (0, 15) or y in (0, 15):
            return IRON_0
        if x in (6, 7, 8, 9) and y <= 11:
            return IRON_3
        if y <= 3 or x <= 3:
            return IRON_2
        return IRON_1 if (x + y) % 3 != 0 else IRON_2
    fill("iron", iron_tile)

    return img


def tile_uv(name: str, pad: float = 0.08) -> list[float]:
    ux, vy = TILES[name]
    return [ux + pad, vy + pad, ux + 4 - pad, vy + 4 - pad]


VALID_ANGLES = {-45.0, -22.5, 0.0, 22.5, 45.0}


def box_elem(name: str, frm, to, tile_map, rot=None, shade: bool = True) -> dict[str, Any]:
    assert all(-16 <= c <= 32 for c in list(frm) + list(to)), f"OOB bounds in {name}: {frm} {to}"
    assert all(frm[k] <= to[k] for k in range(3)), f"from > to in {name}: {frm} {to}"
    faces = {}
    default_t = tile_map if isinstance(tile_map, str) else tile_map.get("all", "leather")
    for f in ("north", "south", "east", "west", "up", "down"):
        tname = default_t if isinstance(tile_map, str) else tile_map.get(f, default_t)
        faces[f] = {"uv": tile_uv(tname), "texture": "#tex"}
    el: dict[str, Any] = {"name": name, "from": frm, "to": to, "shade": shade, "faces": faces}
    if rot is not None:
        assert float(rot["angle"]) in VALID_ANGLES, f"Invalid MC 1.20.1 angle in {name}: {rot['angle']}"
        el["rotation"] = rot
    return el


# ---------------------------------------------------------------------------
# 2A. DEFAULT Model: CLOSED Heavy Grimoire (matching demon/violet grimoires)
# ---------------------------------------------------------------------------
def build_closed_model() -> dict[str, Any]:
    els = [
        # --- Stacked Ivory Pages & Gilded Fore-Edge (matches demon_grimoire) ---
        box_elem("pages_main",      [3.9, 2.3, 6.2],   [12.3, 13.7, 9.8],   "pages_edge"),
        box_elem("pages_gild_edge", [12.15, 2.4, 6.45],[12.45, 13.6, 9.55], "gold"),

        # --- Front & Back Royal Indigo Leather Covers ---
        box_elem("cover_front", [3.2, 1.8, 5.1], [12.8, 14.2, 6.2], "leather"),
        box_elem("cover_back",  [3.2, 1.8, 9.8], [12.8, 14.2, 10.9], "leather"),

        # --- Raised Antique Brass Border Trims (front & back) ---
        box_elem("trim_ft", [3.7, 13.3, 4.88], [12.3, 13.85, 5.12], "gold"),
        box_elem("trim_fb", [3.7, 2.15, 4.88], [12.3, 2.7, 5.12],   "gold"),
        box_elem("trim_fl", [3.7, 2.7, 4.88],  [4.25, 13.3, 5.12],  "gold"),
        box_elem("trim_fr", [11.75, 2.7, 4.88],[12.3, 13.3, 5.12],  "gold"),

        box_elem("trim_bt", [3.7, 13.3, 10.88], [12.3, 13.85, 11.12], "gold"),
        box_elem("trim_bb", [3.7, 2.15, 10.88], [12.3, 2.7, 11.12],   "gold"),
        box_elem("trim_bl", [3.7, 2.7, 10.88],  [4.25, 13.3, 11.12],  "gold"),
        box_elem("trim_br", [11.75, 2.7, 10.88],[12.3, 13.3, 11.12],  "gold"),

        # --- Heavy Brass Corner Brackets (front & back, 4 corners each) ---
        box_elem("corner_ftl", [3.08, 12.85, 4.80], [4.55, 14.32, 6.26], "gold"),
        box_elem("corner_ftr", [11.45, 12.85, 4.80],[12.92, 14.32, 6.26],"gold"),
        box_elem("corner_fbl", [3.08, 1.68, 4.80],  [4.55, 3.15, 6.26],  "gold"),
        box_elem("corner_fbr", [11.45, 1.68, 4.80], [12.92, 3.15, 6.26], "gold"),

        box_elem("corner_btl", [3.08, 12.85, 9.74], [4.55, 14.32, 11.20],"gold"),
        box_elem("corner_btr", [11.45, 12.85, 9.74],[12.92, 14.32, 11.20],"gold"),
        box_elem("corner_bbl", [3.08, 1.68, 9.74],  [4.55, 3.15, 11.20], "gold"),
        box_elem("corner_bbr", [11.45, 1.68, 9.74], [12.92, 3.15, 11.20],"gold"),

        # --- Ribbed Spine, 4 Raised Brass Bands & Glowing Spine Jewel ---
        box_elem("spine_body",   [2.45, 1.9, 5.4],  [3.4, 14.1, 10.6], "spine"),
        box_elem("spine_band_1", [2.25, 12.4, 5.28],[3.38, 13.05, 10.72], "gold"),
        box_elem("spine_band_2", [2.25, 9.6, 5.28], [3.38, 10.25, 10.72], "gold"),
        box_elem("spine_band_3", [2.25, 5.75, 5.28],[3.38, 6.4, 10.72],   "gold"),
        box_elem("spine_band_4", [2.25, 2.95, 5.28],[3.38, 3.6, 10.72],   "gold"),
        box_elem("spine_gem_bz", [2.16, 7.2, 7.2],  [2.52, 8.8, 8.8],   "gold"),
        box_elem("spine_gem",    [2.08, 7.45, 7.45],[2.32, 8.55, 8.55], "core", shade=False),

        # --- Fore-Edge Brass Lock Strap & Buckle ---
        box_elem("lock_strap",   [12.1, 7.1, 5.05],  [12.95, 8.9, 10.95], "gold"),
        box_elem("lock_buckle",  [12.78, 6.85, 6.8], [13.22, 9.15, 9.2],  "gold"),
        box_elem("lock_core",    [13.06, 7.4, 7.45], [13.30, 8.6, 8.55],  "core", shade=False),

        # --- Hero Front Cover Relief: 3 Embossed Swords + Optimus Core Medallion (-Z face) ---
        # Beveled brass octagonal bezel framing the glowing cyan core
        box_elem("core_bezel_a", [6.8, 6.8, 4.72],  [9.2, 9.2, 5.12],  "gold"),
        box_elem("core_bezel_b", [6.85, 6.85, 4.68],[9.15, 9.15, 5.08],"gold",
                 rot={"origin": [8.0, 8.0, 4.88], "axis": "z", "angle": 45}),
        box_elem("core_gem",     [7.25, 7.25, 4.52],[8.75, 8.75, 4.98],"core", shade=False,
                 rot={"origin": [8.0, 8.0, 4.75], "axis": "z", "angle": 45}),

        # Left relief sword (silver-iron blade angled outward -22.5°)
        box_elem("rel_iron_blade", [5.25, 7.5, 4.72], [5.95, 11.7, 5.08], "iron", shade=False,
                 rot={"origin": [5.6, 7.6, 4.9], "axis": "z", "angle": 22.5}),
        box_elem("rel_iron_guard", [4.85, 7.2, 4.66], [6.35, 7.72, 5.12], "gold",
                 rot={"origin": [5.6, 7.6, 4.9], "axis": "z", "angle": 22.5}),
        box_elem("rel_iron_hilt",  [5.35, 5.8, 4.74], [5.85, 7.25, 5.08], "leather",
                 rot={"origin": [5.6, 7.6, 4.9], "axis": "z", "angle": 22.5}),

        # Center relief sword (radiant gold hero blade rising straight above core)
        box_elem("rel_gold_blade", [7.62, 8.8, 4.62], [8.38, 12.6, 5.08], "gold", shade=False),
        box_elem("rel_gold_guard", [6.95, 8.95, 4.58],[9.05, 9.48, 5.10], "gold"),
        box_elem("rel_gold_hilt",  [7.72, 4.55, 4.70],[8.28, 6.95, 5.08], "gold"),
        box_elem("rel_gold_pommel",[7.55, 4.15, 4.62],[8.45, 4.85, 5.10], "core", shade=False),

        # Right relief sword (crystalline cyan diamond blade angled outward +22.5°)
        box_elem("rel_diam_blade", [10.05, 7.5, 4.72], [10.75, 11.7, 5.08], "core", shade=False,
                 rot={"origin": [10.4, 7.6, 4.9], "axis": "z", "angle": -22.5}),
        box_elem("rel_diam_guard", [9.65, 7.2, 4.66],  [11.15, 7.72, 5.12], "gold",
                 rot={"origin": [10.4, 7.6, 4.9], "axis": "z", "angle": -22.5}),
        box_elem("rel_diam_hilt",  [10.15, 5.8, 4.74], [10.65, 7.25, 5.08], "leather",
                 rot={"origin": [10.4, 7.6, 4.9], "axis": "z", "angle": -22.5}),

        # --- Back Cover Medallion Seal (+Z face) ---
        box_elem("back_seal_a", [6.7, 6.7, 10.88], [9.3, 9.3, 11.24], "gold"),
        box_elem("back_seal_b", [7.15, 7.15, 11.08],[8.85, 8.85, 11.34],"core", shade=False,
                 rot={"origin": [8.0, 8.0, 11.2], "axis": "z", "angle": 45}),

        # --- Bottom Bookmark Ribbon Tails ---
        box_elem("ribbon_cyan", [7.1, 0.55, 7.55], [7.8, 2.4, 7.95], "core", shade=False),
        box_elem("ribbon_gold", [8.3, 0.90, 8.15], [9.0, 2.4, 8.55], "gold"),
    ]

    return {
        "credit": "Solarion - Sword Grimoire (Closed)",
        "parent": "minecraft:block/block",
        "textures": {
            "tex": "solarion:item/sword_grimoire",
            "particle": "#tex",
        },
        "display": {
            "gui": {
                "rotation": [24, 146, 0],
                "translation": [0.0, 0.2, 0.0],
                "scale": [0.95, 0.95, 0.95],
            },
            "ground": {
                "rotation": [0, 0, 0],
                "translation": [0, 3.0, 0],
                "scale": [0.55, 0.55, 0.55],
            },
            "fixed": {
                "rotation": [0, 180, 0],
                "translation": [0, 0, 0],
                "scale": [0.85, 0.85, 0.85],
            },
            "firstperson_righthand": {
                "rotation": [8, 152, -6],
                "translation": [-1.2, 4.2, -0.8],
                "scale": [0.68, 0.68, 0.68],
            },
            "firstperson_lefthand": {
                "rotation": [8, -152, 6],
                "translation": [1.2, 4.2, -0.8],
                "scale": [0.68, 0.68, 0.68],
            },
            "thirdperson_righthand": {
                "rotation": [64, 16, -24],
                "translation": [0.0, 2.6, 1.8],
                "scale": [0.62, 0.62, 0.62],
            },
            "thirdperson_lefthand": {
                "rotation": [64, -16, 24],
                "translation": [0.0, 2.6, 1.8],
                "scale": [0.62, 0.62, 0.62],
            },
        },
        "overrides": [
            {
                "predicate": {"solarion:open": 1.0},
                "model": "solarion:item/sword_grimoire_open",
            }
        ],
        "elements": els,
    }


# ---------------------------------------------------------------------------
# 2B. CASTING Model: OPEN Spread Tome (activated on right-click skills)
# ---------------------------------------------------------------------------
def build_open_model() -> dict[str, Any]:
    left_rot = {"origin": [7.8, 8.0, 9.2], "axis": "y", "angle": -22.5}
    right_rot = {"origin": [8.2, 8.0, 9.2], "axis": "y", "angle": 22.5}

    els = [
        # --- Central Ribbed Leather & Brass Spine ---
        box_elem("spine", [6.9, 2.2, 8.4], [9.1, 13.8, 10.2],
                 {"all": "spine", "up": "gold", "down": "gold"}),
        box_elem("spine_bezel", [7.3, 6.8, 9.95], [8.7, 9.2, 10.55], "gold"),
        box_elem("spine_core",  [7.55, 7.25, 10.4], [8.45, 8.75, 10.75], "core", shade=False),
        box_elem("spine_bot_cap", [6.7, 1.9, 8.2], [9.3, 2.6, 10.35], "gold"),
        box_elem("spine_top_cap", [6.7, 13.4, 8.2], [9.3, 14.1, 10.35], "gold"),

        # --- Left Cover Board (tilted open -22.5°) ---
        box_elem("cover_l", [1.2, 2.3, 8.5], [7.8, 13.7, 9.35],
                 {"all": "leather", "south": "cover_hero", "west": "gold"}, rot=left_rot),
        box_elem("corner_lt", [0.95, 12.6, 8.3], [2.45, 13.95, 9.55], "gold", rot=left_rot),
        box_elem("corner_lb", [0.95, 2.05, 8.3], [2.45, 3.4, 9.55], "gold", rot=left_rot),
        box_elem("pages_l", [1.7, 2.85, 7.3], [7.7, 13.15, 8.55],
                 {"all": "pages_edge", "north": "page_face", "south": "pages_edge"}, rot=left_rot),
        box_elem("leaf_l", [2.1, 3.15, 6.9], [7.55, 12.85, 7.32],
                 {"all": "page_face"}, rot={"origin": [7.8, 8.0, 8.8], "axis": "y", "angle": -22.5}),

        # --- Right Cover Board (tilted open +22.5°) ---
        box_elem("cover_r", [8.2, 2.3, 8.5], [14.8, 13.7, 9.35],
                 {"all": "leather", "south": "cover_hero", "east": "gold"}, rot=right_rot),
        box_elem("corner_rt", [13.55, 12.6, 8.3], [15.05, 13.95, 9.55], "gold", rot=right_rot),
        box_elem("corner_rb", [13.55, 2.05, 8.3], [15.05, 3.4, 9.55], "gold", rot=right_rot),
        box_elem("pages_r", [8.3, 2.85, 7.3], [14.3, 13.15, 8.55],
                 {"all": "pages_edge", "north": "page_face", "south": "pages_edge"}, rot=right_rot),
        box_elem("leaf_r", [8.45, 3.15, 6.9], [13.9, 12.85, 7.32],
                 {"all": "page_face"}, rot={"origin": [8.2, 8.0, 8.8], "axis": "y", "angle": 22.5}),

        # --- Brass Lock Clasps ---
        box_elem("clasp_l", [0.75, 7.3, 7.0], [1.65, 8.7, 9.45], "gold", rot=left_rot),
        box_elem("clasp_r", [14.35, 7.3, 7.0], [15.25, 8.7, 9.45], "gold", rot=right_rot),

        # --- Floating Tri-Sword Crest & Optimus Core Jewel ---
        box_elem("float_core", [7.15, 7.15, 5.1], [8.85, 8.85, 6.1], "core", shade=False,
                 rot={"origin": [8.0, 8.0, 5.6], "axis": "z", "angle": 45}),
        box_elem("float_halo_x", [6.6, 7.75, 5.45], [9.4, 8.25, 5.85], "gold", shade=False),
        box_elem("float_halo_y", [7.75, 6.6, 5.45], [8.25, 9.4, 5.85], "gold", shade=False),

        box_elem("mini_iron", [4.7, 9.2, 5.05], [5.45, 14.3, 5.55], "iron", shade=False,
                 rot={"origin": [5.08, 10.6, 5.3], "axis": "z", "angle": 22.5}),
        box_elem("mini_iron_g", [4.15, 9.8, 4.95], [6.0, 10.3, 5.65], "gold",
                 rot={"origin": [5.08, 10.6, 5.3], "axis": "z", "angle": 22.5}),
        box_elem("mini_gold", [7.55, 9.8, 4.65], [8.45, 15.6, 5.2], "gold", shade=False),
        box_elem("mini_gold_g", [6.8, 10.4, 4.55], [9.2, 10.95, 5.3], "gold"),
        box_elem("mini_diam", [10.55, 9.2, 5.05], [11.3, 14.3, 5.55], "core", shade=False,
                 rot={"origin": [10.92, 10.6, 5.3], "axis": "z", "angle": -22.5}),
        box_elem("mini_diam_g", [10.0, 9.8, 4.95], [11.85, 10.3, 5.65], "gold",
                 rot={"origin": [10.92, 10.6, 5.3], "axis": "z", "angle": -22.5}),

        # --- Lower Bookmark Ribbons ---
        box_elem("ribbon_cyan", [7.35, 0.7, 8.6], [7.9, 2.4, 8.9], "core", shade=False),
        box_elem("ribbon_gold", [8.1, 1.0, 8.55], [8.65, 2.4, 8.85], "gold"),
    ]

    return {
        "credit": "Solarion - Sword Grimoire (Open)",
        "parent": "minecraft:block/block",
        "textures": {
            "tex": "solarion:item/sword_grimoire",
            "particle": "#tex",
        },
        "display": {
            "gui": {
                "rotation": [16, 156, 0],
                "translation": [0.0, -0.4, 0.0],
                "scale": [0.78, 0.78, 0.78],
            },
            "ground": {
                "rotation": [0, 0, 12],
                "translation": [0, 4.5, 0],
                "scale": [0.65, 0.65, 0.65],
            },
            "fixed": {
                "rotation": [0, 180, 0],
                "translation": [0, 0, 0.5],
                "scale": [0.85, 0.85, 0.85],
            },
            "firstperson_righthand": {
                "rotation": [16, 158, -4],
                "translation": [-0.8, 4.4, -0.8],
                "scale": [0.66, 0.66, 0.66],
            },
            "firstperson_lefthand": {
                "rotation": [16, -158, 4],
                "translation": [0.8, 4.4, -0.8],
                "scale": [0.66, 0.66, 0.66],
            },
            "thirdperson_righthand": {
                "rotation": [48, 18, -14],
                "translation": [0.0, 3.2, 1.8],
                "scale": [0.68, 0.68, 0.68],
            },
            "thirdperson_lefthand": {
                "rotation": [48, -18, 14],
                "translation": [0.0, 3.2, 1.8],
                "scale": [0.68, 0.68, 0.68],
            },
        },
        "elements": els,
    }


# ---------------------------------------------------------------------------
# 3. UI Sprites (40x40 motif/crown, 24x24 ability icons)
# ---------------------------------------------------------------------------
def draw_sword(draw: ImageDraw.ImageDraw, cx, cy, angle_deg, length, blade_w, col_dark, col_mid, col_hi, hilt_col):
    ang = math.radians(angle_deg)
    dx, dy = math.sin(ang), -math.cos(ang)
    px, py = -dy, dx

    tip = (cx + dx * length, cy + dy * length)
    base = (cx - dx * length * 0.35, cy - dy * length * 0.35)
    guard_c = (cx - dx * length * 0.25, cy - dy * length * 0.25)
    pommel = (cx - dx * length * 0.65, cy - dy * length * 0.65)

    p_l = (guard_c[0] + px * blade_w, guard_c[1] + py * blade_w)
    p_r = (guard_c[0] - px * blade_w, guard_c[1] - py * blade_w)
    m_l = (cx + dx * length * 0.72 + px * blade_w, cy + dy * length * 0.72 + py * blade_w)
    m_r = (cx + dx * length * 0.72 - px * blade_w, cy + dy * length * 0.72 - py * blade_w)
    draw.polygon([p_l, m_l, tip, m_r, p_r], fill=col_mid, outline=col_dark)
    draw.line([guard_c, (cx + dx * length * 0.82, cy + dy * length * 0.82)], fill=col_hi, width=1)
    g_l = (guard_c[0] + px * (blade_w + 2.4), guard_c[1] + py * (blade_w + 2.4))
    g_r = (guard_c[0] - px * (blade_w + 2.4), guard_c[1] - py * (blade_w + 2.4))
    draw.line([g_l, g_r], fill=hilt_col, width=2)
    draw.line([base, pommel], fill=col_dark, width=2)
    draw.ellipse([pommel[0] - 1.2, pommel[1] - 1.2, pommel[0] + 1.2, pommel[1] + 1.2], fill=hilt_col)


def chamfer_frame(fill_col, border_col, inner_col, corner_col, selected: bool, crest_col=None) -> Image.Image:
    im = Image.new("RGBA", (40, 40), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    outer_pts = [(6, 2), (33, 2), (37, 6), (37, 33), (33, 37), (6, 37), (2, 33), (2, 6)]
    d.polygon(outer_pts, fill=(fill_col[0], fill_col[1], fill_col[2], 228), outline=border_col)
    inner_pts = [(7, 4), (32, 4), (35, 7), (35, 32), (32, 35), (7, 35), (4, 32), (4, 7)]
    d.polygon(inner_pts, outline=inner_col)
    for (cx, cy) in ((5, 5), (34, 5), (5, 34), (34, 34)):
        d.rectangle([cx - 1, cy - 1, cx + 1, cy + 1], fill=corner_col)
    if selected:
        cc = crest_col if crest_col is not None else corner_col
        d.polygon([(20, 0), (23, 3), (20, 6), (17, 3)], fill=cc, outline=border_col)
        d.line([(10, 2), (29, 2)], fill=cc, width=1)
        d.line([(10, 37), (29, 37)], fill=inner_col, width=1)
    return im


def build_ui_sprites() -> dict[str, Image.Image]:
    out: dict[str, Image.Image] = {}

    # Clean, calm chamfered frames (zero center overlap with 24x24 skill icons!)
    out["sword_grimoire"] = chamfer_frame(IND_0, IND_3, GOLD_1, GOLD_2, False)
    out["sword_grimoire_crown"] = chamfer_frame(IND_0, GOLD_2, CORE_2, CORE_W, True, GOLD_3)

    # Icon 1: Iron (24x24) — bold crossed steel X-blades (no noisy outer circle)
    iron = Image.new("RGBA", (24, 24), (0, 0, 0, 0))
    di = ImageDraw.Draw(iron)
    draw_sword(di, 12, 12, -45, 9.8, 1.9, IRON_0, IRON_2, IRON_3, GOLD_2)
    draw_sword(di, 12, 12, 45, 9.8, 1.9, IRON_0, IRON_2, IRON_3, GOLD_2)
    di.polygon([(12, 9), (15, 12), (12, 15), (9, 12)], fill=IRON_3, outline=IRON_0)
    out["sword_grimoire_iron"] = iron

    # Icon 2: Gold (24x24) — bright converging radial starburst of golden blades (no outer circle)
    gold = Image.new("RGBA", (24, 24), (0, 0, 0, 0))
    dg = ImageDraw.Draw(gold)
    for ang in (0, 60, 120, 180, 240, 300):
        r = math.radians(ang)
        ox, oy = 12 + math.sin(r) * 9.5, 12 - math.cos(r) * 9.5
        ix, iy = 12 + math.sin(r) * 2.8, 12 - math.cos(r) * 2.8
        dg.line([(ox, oy), (ix, iy)], fill=GOLD_2, width=2)
        dg.line([(ox, oy), (12 + math.sin(r) * 5.0, 12 - math.cos(r) * 5.0)], fill=GOLD_3, width=1)
    dg.polygon([(12, 8), (16, 12), (12, 16), (8, 12)], fill=GOLD_3, outline=GOLD_0)
    out["sword_grimoire_gold"] = gold

    # Icon 3: Diamond (24x24) — crisp cyan diamond crystal flanked by twin curved slashes
    diam = Image.new("RGBA", (24, 24), (0, 0, 0, 0))
    dd = ImageDraw.Draw(diam)
    dd.arc([2, 2, 21, 21], 200, 340, fill=DIAM_2, width=2)
    dd.arc([2, 2, 21, 21], 20, 160, fill=DIAM_1, width=2)
    dd.polygon([(12, 4), (17, 12), (12, 20), (7, 12)], fill=DIAM_2, outline=DIAM_0)
    dd.polygon([(12, 7), (15, 12), (12, 17), (9, 12)], fill=DIAM_W)
    out["sword_grimoire_diamond"] = diam

    return out


# ---------------------------------------------------------------------------
# Textured Z-Buffer Preview Renderer
# ---------------------------------------------------------------------------
def rot_axis(axis: str, deg: float) -> np.ndarray:
    r = math.radians(deg); c, s = math.cos(r), math.sin(r)
    if axis == "x":
        return np.array([[1, 0, 0], [0, c, -s], [0, s, c]], dtype=np.float64)
    if axis == "y":
        return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]], dtype=np.float64)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]], dtype=np.float64)


def elem_faces(el: dict[str, Any]):
    x0, y0, z0 = el["from"]; x1, y1, z1 = el["to"]
    pts = [
        np.array([x0, y0, z0]), np.array([x1, y0, z0]), np.array([x1, y1, z0]), np.array([x0, y1, z0]),
        np.array([x0, y0, z1]), np.array([x1, y0, z1]), np.array([x1, y1, z1]), np.array([x0, y1, z1]),
    ]
    if "rotation" in el:
        rot = el["rotation"]
        orig = np.array(rot["origin"], dtype=np.float64)
        R = rot_axis(rot["axis"], rot["angle"])
        pts = [orig + R @ (p - orig) for p in pts]
    return [
        ("north", [pts[3], pts[2], pts[1], pts[0]], (0, 0, -1)),
        ("south", [pts[6], pts[7], pts[4], pts[5]], (0, 0, 1)),
        ("west",  [pts[7], pts[3], pts[0], pts[4]], (-1, 0, 0)),
        ("east",  [pts[2], pts[6], pts[5], pts[1]], (1, 0, 0)),
        ("up",    [pts[7], pts[6], pts[2], pts[3]], (0, 1, 0)),
        ("down",  [pts[0], pts[1], pts[5], pts[4]], (0, -1, 0)),
    ]


def raster_mc_quad(buf, zbuf, p2, z4, uv_rect, arr, shade):
    h, w = zbuf.shape
    xs = [p[0] for p in p2]; ys = [p[1] for p in p2]
    x0 = max(0, int(math.floor(min(xs)))); x1 = min(w - 1, int(math.ceil(max(xs))))
    y0 = max(0, int(math.floor(min(ys)))); y1 = min(h - 1, int(math.ceil(max(ys))))
    if x0 > x1 or y0 > y1:
        return
    S = arr.shape[0]
    u0, v0, u1, v1 = [c * (S / 16.0) for c in uv_rect]
    gx = np.arange(x0, x1 + 1, dtype=np.float64) + 0.5
    gy = np.arange(y0, y1 + 1, dtype=np.float64) + 0.5
    px_g, py_g = np.meshgrid(gx, gy)
    for i0, i1, i2, t0, t1, t2 in (
        (0, 1, 2, (u0, v0), (u1, v0), (u1, v1)),
        (0, 2, 3, (u0, v0), (u1, v1), (u0, v1)),
    ):
        ax, ay = p2[i0]; bx, by = p2[i1]; cx, cy = p2[i2]
        denom = (by - cy) * (ax - cx) + (cx - bx) * (ay - cy)
        if abs(denom) < 1e-6:
            continue
        w0 = ((by - cy) * (px_g - cx) + (cx - bx) * (py_g - cy)) / denom
        w1 = ((cy - ay) * (px_g - cx) + (ax - cx) * (py_g - cy)) / denom
        w2 = 1.0 - w0 - w1
        mask = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
        if not np.any(mask):
            continue
        zv = w0 * z4[i0] + w1 * z4[i1] + w2 * z4[i2]
        sub_z = zbuf[y0:y1 + 1, x0:x1 + 1]
        vis = mask & (zv < sub_z)
        if not np.any(vis):
            continue
        tu = np.clip((w0[vis] * t0[0] + w1[vis] * t1[0] + w2[vis] * t2[0]), 0, S - 1).astype(np.int32)
        tv = np.clip((w0[vis] * t0[1] + w1[vis] * t1[1] + w2[vis] * t2[1]), 0, S - 1).astype(np.int32)
        col = np.clip(arr[tv, tu, :3].astype(np.float64) * shade, 0, 255).astype(np.uint8)
        sub_buf = buf[y0:y1 + 1, x0:x1 + 1]
        sub_buf[vis] = col
        sub_z[vis] = zv[vis]


def render_view(model, arr, yaw, pitch, zoom, label, tgt=(8.0, 8.0, 8.0), size=(420, 320)):
    w, h = size
    buf = np.full((h, w, 3), (12, 16, 32), dtype=np.uint8)
    zbuf = np.full((h, w), 1e9, dtype=np.float64)
    cam = rot_axis("x", pitch) @ rot_axis("y", yaw)
    ld = np.array([-0.4, 0.72, -0.56]); ld /= np.linalg.norm(ld)
    tvec = np.array(tgt, dtype=np.float64)
    cx, cy = w * 0.5, h * 0.54
    for el in model["elements"]:
        shaded = el.get("shade", True)
        for fn, wpts, nrm in elem_faces(el):
            uv = el["faces"][fn]["uv"]
            cpts = [cam @ (p - tvec) for p in wpts]
            wn = np.array(nrm, dtype=np.float64)
            if "rotation" in el:
                wn = rot_axis(el["rotation"]["axis"], el["rotation"]["angle"]) @ wn
            shade = 1.0 if not shaded else (0.62 + 0.38 * max(0.0, float(np.dot(wn, ld)) * 0.65 + abs(float(np.dot(wn, ld))) * 0.35))
            p2 = [(cx + p[0] * zoom, cy - p[1] * zoom) for p in cpts]
            z4 = [p[2] for p in cpts]
            raster_mc_quad(buf, zbuf, p2, z4, uv, arr, shade)
    im = Image.fromarray(buf, "RGB")
    dr = ImageDraw.Draw(im)
    dr.rectangle([6, 6, len(label) * 7 + 16, 26], fill=(10, 12, 26))
    dr.text((12, 10), label, fill=(228, 246, 255))
    return im


def make_ui_preview(sprites: dict[str, Image.Image]) -> Image.Image:
    W, H = 760, 290
    canvas = Image.new("RGB", (W, H), (14, 18, 34))
    draw = ImageDraw.Draw(canvas)
    draw.text((16, 12), "Sword Grimoire Ability UI Sprites (Crisp Nearest Scale)", fill=(228, 246, 255))

    items = [
        ("sword_grimoire", "Motif (40x40)", 3),
        ("sword_grimoire_crown", "Selected (40x40)", 3),
        ("sword_grimoire_iron", "Iron (24x24)", 4),
        ("sword_grimoire_gold", "Gold (24x24)", 4),
        ("sword_grimoire_diamond", "Diamond (24x24)", 4),
    ]
    x = 24
    for key, label, scale in items:
        im = sprites[key]
        sw, sh = im.width * scale, im.height * scale
        by = 62 + (120 - sh) // 2
        draw.rectangle([x - 6, 56, x + max(sw, 118) + 6, 190], fill=(24, 30, 52), outline=(74, 96, 140))
        big = im.resize((sw, sh), Image.Resampling.NEAREST)
        canvas.paste(big, (x + (max(sw, 118) - sw) // 2, by), big)
        draw.text((x + 2, 198), label, fill=(184, 212, 240))
        x += max(sw, 118) + 22

    draw.text((24, 232), "Simulated Combat HUD:", fill=(184, 212, 240))
    hx0 = 190
    for idx, k in enumerate(("sword_grimoire_iron", "sword_grimoire_gold", "sword_grimoire_diamond")):
        sx = hx0 + idx * 54
        draw.rectangle([sx, 224, sx + 44, 268], fill=(22, 26, 48), outline=(142, 180, 232), width=2)
        if idx == 1:
            cr = sprites["sword_grimoire_crown"].resize((40, 40), Image.Resampling.NEAREST)
            canvas.paste(cr, (sx + 2, 226), cr)
        ic = sprites[k].resize((24, 24), Image.Resampling.NEAREST)
        canvas.paste(ic, (sx + 10, 234), ic)
    return canvas


def main() -> None:
    atlas = build_atlas()
    atlas.save(TEX_DIR / "sword_grimoire.png")

    closed_model = build_closed_model()
    open_model = build_open_model()
    (MODEL_DIR / "sword_grimoire.json").write_text(json.dumps(closed_model, indent=2), encoding="utf-8")
    (MODEL_DIR / "sword_grimoire_open.json").write_text(json.dumps(open_model, indent=2), encoding="utf-8")

    sprites = build_ui_sprites()
    for name, im in sprites.items():
        im.save(UI_DIR / f"{name}.png")

    arr = np.array(atlas.convert("RGBA"))
    sheet = Image.new("RGB", (1284, 656), (8, 11, 24))
    specs = [
        (closed_model, "CLOSED: Front Cover (-Z)",      0,   -4,  15.5, (8.0, 8.0, 7.6)),
        (closed_model, "CLOSED: 3/4 Hero Iso",          34,  -18, 15.5, (8.0, 8.0, 7.8)),
        (closed_model, "CLOSED: Spine & Back Cover",    146, -14, 15.5, (8.0, 8.0, 8.2)),
        (closed_model, "CLOSED: 1st-Person Held",       -28, -8,  15.5, (8.0, 8.0, 7.8)),
        (open_model,   "OPEN: Casting Front Spread",    0,   -6,  14.5, (8.0, 8.2, 7.2)),
        (open_model,   "OPEN: 1st-Person Skill Cast",   22,  -14, 14.5, (8.0, 8.2, 7.2)),
    ]
    for i, (mdl, lbl, yaw, pitch, zm, tgt) in enumerate(specs):
        v = render_view(mdl, arr, yaw, pitch, zm, lbl, tgt=tgt)
        sheet.paste(v, ((i % 3) * 426 + 4, (i // 3) * 326 + 4))
    sheet.save(ARTIFACT_DIR / "sword_grimoire_views.png")
    make_ui_preview(sprites).save(ARTIFACT_DIR / "sword_grimoire_ui_preview.png")
    print("Generated closed + open sword_grimoire models, atlas, UI sprites, and previews!")


if __name__ == "__main__":
    main()
