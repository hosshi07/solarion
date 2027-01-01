"""Generate all Deep Sea Sunken City assets:
  - 20 original purple-themed deep-sea block textures (pixel art), blockstates, block & item models
  - 10 valid gzipped MC 1.20.1 Structure NBT templates under data/solarion/structures/deep_sea/
    (strictly ZERO minecraft:air cells; all open space is minecraft:water, all decor/stairs/slabs waterlogged)
  - 3 visual previews in scratch/:
      deep_sea_blocks_preview.png
      deep_sea_city_map.png
      deep_sea_city_3d_preview.png

Run from repo root: python tools/deep_sea_city_art.py
"""
from __future__ import annotations

import gzip
import json
import math
import struct
from pathlib import Path
from typing import Any

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/solarion"
TEX_DIR = ASSETS / "textures/block"
BS_DIR = ASSETS / "blockstates"
BM_DIR = ASSETS / "models/block"
IM_DIR = ASSETS / "models/item"
STRUCT_DIR = ROOT / "src/main/resources/data/solarion/structures/deep_sea"

PREVIEW_DIR = Path(
    r"C:\Users\tossh\.gemini\antigravity\brain\29beaf00-80b7-43be-a113-d901612868be\scratch"
)
for d in (TEX_DIR, BS_DIR, BM_DIR, IM_DIR, STRUCT_DIR, PREVIEW_DIR):
    d.mkdir(parents=True, exist_ok=True)


# ---------------------------------------------------------------------------
# Color & Pixel Helpers
# ---------------------------------------------------------------------------
def hx(s: str, a: int = 255) -> tuple[int, int, int, int]:
    s = s.lstrip("#")
    return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), a)


def h2(x: int, y: int, seed: int = 0) -> float:
    n = (x * 374761393 + y * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


# Royal Deep Sea Purple + Abyssal Indigo + Pearl Gold + Bioluminescent Cyan/Violet
ABYSS_0 = hx("#121526")
ABYSS_1 = hx("#1d213a")
ABYSS_2 = hx("#2a2f4f")
ABYSS_3 = hx("#3d426a")

VIO_0 = hx("#241536")
VIO_1 = hx("#3a2254")
VIO_2 = hx("#56347a")
VIO_3 = hx("#784ea3")
VIO_4 = hx("#a174cc")
VIO_5 = hx("#ceb0eb")

SHELL_0 = hx("#311642")
SHELL_1 = hx("#512369")
SHELL_2 = hx("#773594")
SHELL_3 = hx("#a45ac4")
SHELL_4 = hx("#d499eb")

GOLD_0 = hx("#755838")
GOLD_1 = hx("#b08d57")
GOLD_2 = hx("#e3c584")
GOLD_3 = hx("#fff0c4")

ALGAE_0 = hx("#1c454a")
ALGAE_1 = hx("#2e7073")
ALGAE_2 = hx("#4fa8a0")

GLOW_V = hx("#d56eff")
GLOW_M = hx("#ff6ce0")
GLOW_C = hx("#6bf0ff")
GLOW_W = hx("#f4ecff")
GLASS_BG = hx("#592b82", 128)
GLASS_LT = hx("#9d5ce0", 155)
GLASS_SP = hx("#e8c8ff", 210)


def make_tex(w: int, h: int, fn) -> Image.Image:
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    px = img.load()
    for y in range(h):
        for x in range(w):
            px[x, y] = fn(x, y)
    return img


def generate_textures() -> dict[str, Image.Image]:
    t: dict[str, Image.Image] = {}

    def abyssal_stone(x, y):
        n = h2(x, y, 1)
        ridge = ((x + (y // 3) * 2) % 8 == 0) or ((y % 6 == 0) and (n > 0.35))
        if ridge and n > 0.25:
            return ABYSS_0
        return ABYSS_3 if n > 0.84 else ABYSS_2 if n > 0.50 else ABYSS_1 if n > 0.16 else ABYSS_0

    def violet_brick(x, y):
        row = y // 4
        off = 4 if (row % 2 == 1) else 0
        lx = (x + off) % 8
        ly = y % 4
        if ly == 0 or lx == 0:
            return VIO_0
        if ly == 1 or lx == 1:
            return VIO_4 if h2(x, y, 3) > 0.65 else VIO_3
        if ly == 3 or lx == 7:
            return VIO_1
        return VIO_2 if h2(x, y, 5) > 0.25 else VIO_3

    def cracked_brick(x, y):
        c = violet_brick(x, y)
        n = h2(x, y, 9)
        if abs((x * 0.7 - y) % 7 - 3) < 0.65 and n > 0.35:
            return ABYSS_0
        if y >= 11 and n > 0.52:
            return ALGAE_1 if n > 0.75 else ALGAE_0
        if y <= 3 and n > 0.82:
            return ALGAE_2
        return c

    def carved_relief(x, y):
        border = x in (0, 15) or y in (0, 15)
        if border:
            return GOLD_1 if (x + y) % 2 == 0 else VIO_0
        inner_b = x in (1, 14) or y in (1, 14)
        if inner_b:
            return VIO_4 if (x == 1 or y == 1) else VIO_1
        cx, cy = abs(x - 7.5), abs(y - 7.5)
        diamond = abs(cx + cy - 4.5) < 0.9
        eye = cx < 1.5 and cy < 1.5
        wave = abs(y - (7.5 + 2.5 * math.sin(x * 0.8))) < 0.9
        if eye:
            return GLOW_C
        if diamond:
            return GLOW_V if (x + y) % 2 == 0 else GOLD_2
        if wave:
            return VIO_4
        return VIO_2 if h2(x, y, 13) > 0.3 else VIO_1

    def pillar_side(x, y):
        flute = x % 4
        cap = y in (0, 1, 14, 15)
        if cap:
            return GOLD_2 if y in (1, 14) else GOLD_0
        if y in (2, 13):
            return VIO_0
        if flute == 0:
            return VIO_0
        if flute == 1:
            return VIO_4 if h2(x, y, 17) > 0.3 else VIO_3
        if flute == 2:
            return VIO_2
        return VIO_1

    def pillar_top(x, y):
        cx, cy = abs(x - 7.5), abs(y - 7.5)
        r = max(cx, cy)
        if r > 6.5:
            return GOLD_1
        if r > 5.0:
            return VIO_0
        if r < 2.2:
            return VIO_4
        return VIO_2 if (x + y) % 2 == 0 else VIO_3

    def gilded_cornice(x, y):
        if y in (0, 15):
            return GOLD_2 if y == 0 else GOLD_0
        if y in (1, 14):
            return GOLD_1
        if y in (6, 9):
            return GOLD_2 if x % 2 == 0 else GOLD_1
        if y in (7, 8):
            return GLOW_V if (x % 4 in (1, 2)) else VIO_1
        return VIO_3 if (x % 2 == 0 and y < 6) else VIO_1 if y > 9 else VIO_2

    def mosaic_tile(x, y):
        cx, cy = abs(x - 7.5), abs(y - 7.5)
        d = cx + cy
        if x in (0, 15) or y in (0, 15):
            return GOLD_1 if (x + y) % 2 == 0 else VIO_0
        if abs(d - 5.5) < 0.85:
            return SHELL_4
        if d < 2.4:
            return GLOW_V if (d < 1.2) else GOLD_2
        if (x + y) % 4 == 0:
            return VIO_3
        return ABYSS_2 if (x // 4 + y // 4) % 2 == 0 else VIO_2

    def canal_marker(x, y):
        cx, cy = abs(x - 7.5), abs(y - 7.5)
        if x in (0, 15) or y in (0, 15):
            return ABYSS_0
        if x in (1, 14) or y in (1, 14):
            return GOLD_1
        if abs(cx - 3.5) < 0.8 or abs(cy - 3.5) < 0.8:
            return GLOW_C if (cx < 2.0 or cy < 2.0) else GLOW_V
        if cx < 2.0 and cy < 2.0:
            return GLOW_W if (cx < 1.0 and cy < 1.0) else GLOW_C
        return VIO_1 if h2(x, y, 21) > 0.4 else ABYSS_2

    def shell_roof(x, y):
        row = y // 4
        ox = 4 if row % 2 else 0
        lx = (x + ox) % 8
        ly = y % 4
        # Scalloped rounded overlap
        if ly == 3 and (lx == 0 or lx == 7):
            return SHELL_0
        if ly == 3:
            return SHELL_1
        if ly == 0:
            return SHELL_4 if 2 <= lx <= 5 else SHELL_3
        if ly == 1:
            return SHELL_3 if 1 <= lx <= 6 else SHELL_2
        return SHELL_2 if h2(x, y, 29) > 0.35 else SHELL_1

    def stained_glass(x, y):
        cx, cy = abs(x - 7.5), abs(y - 7.5)
        if x in (0, 15) or y in (0, 15):
            return GOLD_1
        if x in (1, 14) or y in (1, 14):
            return VIO_0
        if abs(cx + cy - 5.5) < 0.8:
            return GOLD_2
        if cx + cy < 2.5:
            return GLASS_SP
        if (x + y) % 4 == 0:
            return GLASS_LT
        return GLASS_BG

    def balustrade(x, y):
        return VIO_4 if y < 3 else GOLD_1 if y in (3, 12) else VIO_2 if h2(x, y, 31) > 0.35 else VIO_1

    def lantern_tex(x, y):
        if x in (0, 15) or y in (0, 15) or y in (3, 12):
            return GOLD_1 if (x + y) % 2 == 0 else ABYSS_0
        cx, cy = abs(x - 7.5), abs(y - 7.5)
        r = math.hypot(cx, cy)
        return GLOW_W if r < 2.4 else GLOW_C if r < 4.0 else GLOW_V

    def brazier_crystal(x, y):
        cx, cy = abs(x - 7.5), abs(y - 7.5)
        d = cx + cy
        if x in (0, 15) or y in (0, 15):
            return VIO_0
        if d < 2.2:
            return GLOW_W
        if d < 4.5:
            return GLOW_C if ((x + y) % 3 == 0) else GLOW_M
        if d < 6.8:
            return GLOW_V if (h2(x, y, 37) > 0.3) else SHELL_3
        return SHELL_1

    def coral_tex(x, y):
        n = h2(x, y, 41)
        if y < 4:
            return GLOW_M if n > 0.35 else GLOW_W
        if y < 9:
            return SHELL_4 if n > 0.45 else SHELL_3
        return SHELL_2 if n > 0.3 else SHELL_1

    def anemone_tex(x, y):
        n = h2(x, y, 47)
        if y < 4:
            return GLOW_C if n > 0.3 else GLOW_W
        if y < 8:
            return GLOW_V if n > 0.4 else SHELL_4
        return VIO_3 if n > 0.35 else VIO_1

    def pearl_tex(x, y):
        r = math.hypot(x - 7.5, y - 7.5)
        if r < 2.3:
            return GLOW_W
        if r < 4.3:
            return GLOW_C
        if r < 6.0:
            return GLOW_V
        return VIO_3

    t["deep_sea_abyssal_stone"] = make_tex(16, 16, abyssal_stone)
    t["deep_sea_violet_brick"] = make_tex(16, 16, violet_brick)
    t["deep_sea_cracked_brick"] = make_tex(16, 16, cracked_brick)
    t["deep_sea_carved_relief"] = make_tex(16, 16, carved_relief)
    t["deep_sea_pillar_side"] = make_tex(16, 16, pillar_side)
    t["deep_sea_pillar_top"] = make_tex(16, 16, pillar_top)
    t["deep_sea_gilded_cornice"] = make_tex(16, 16, gilded_cornice)
    t["deep_sea_mosaic_tile"] = make_tex(16, 16, mosaic_tile)
    t["deep_sea_canal_marker"] = make_tex(16, 16, canal_marker)
    t["deep_sea_shell_roof"] = make_tex(16, 16, shell_roof)
    t["deep_sea_stained_glass"] = make_tex(16, 16, stained_glass)
    t["deep_sea_balustrade"] = make_tex(16, 16, balustrade)
    t["deep_sea_lantern_core"] = make_tex(16, 16, lantern_tex)
    t["deep_sea_brazier_core"] = make_tex(16, 16, brazier_crystal)
    t["deep_sea_luminous_coral"] = make_tex(16, 16, coral_tex)
    t["deep_sea_abyss_anemone"] = make_tex(16, 16, anemone_tex)
    t["deep_sea_pearl_orb"] = make_tex(16, 16, pearl_tex)

    for name, img in t.items():
        img.save(TEX_DIR / f"{name}.png")
    return t


# ---------------------------------------------------------------------------
# Blockstates, Block Models & Item Models
# ---------------------------------------------------------------------------
def write_json(path: Path, data: Any) -> None:
    path.write_text(json.dumps(data, indent=2), encoding="utf-8")


def generate_models() -> None:
    cube_all = [
        "deep_sea_abyssal_stone",
        "deep_sea_violet_brick",
        "deep_sea_cracked_brick",
        "deep_sea_carved_relief",
        "deep_sea_gilded_cornice",
        "deep_sea_mosaic_tile",
        "deep_sea_canal_marker",
        "deep_sea_shell_roof",
        "deep_sea_stained_glass",
    ]
    for bid in cube_all:
        write_json(BM_DIR / f"{bid}.json", {
            "parent": "minecraft:block/cube_all",
            "textures": {"all": f"solarion:block/{bid}"},
        })
        write_json(BS_DIR / f"{bid}.json", {
            "variants": {"": {"model": f"solarion:block/{bid}"}},
        })
        write_json(IM_DIR / f"{bid}.json", {"parent": f"solarion:block/{bid}"})

    # Pillar (axis x/y/z)
    write_json(BM_DIR / "deep_sea_pillar.json", {
        "parent": "minecraft:block/cube_column",
        "textures": {
            "end": "solarion:block/deep_sea_pillar_top",
            "side": "solarion:block/deep_sea_pillar_side",
        },
    })
    write_json(BM_DIR / "deep_sea_pillar_horizontal.json", {
        "parent": "minecraft:block/cube_column_horizontal",
        "textures": {
            "end": "solarion:block/deep_sea_pillar_top",
            "side": "solarion:block/deep_sea_pillar_side",
        },
    })
    write_json(BS_DIR / "deep_sea_pillar.json", {
        "variants": {
            "axis=x": {"model": "solarion:block/deep_sea_pillar_horizontal", "x": 90, "y": 90},
            "axis=y": {"model": "solarion:block/deep_sea_pillar"},
            "axis=z": {"model": "solarion:block/deep_sea_pillar_horizontal", "x": 90},
        }
    })
    write_json(IM_DIR / "deep_sea_pillar.json", {"parent": "solarion:block/deep_sea_pillar"})

    # Stairs & Slabs
    for base, tex in [("deep_sea_violet_brick", "deep_sea_violet_brick"), ("deep_sea_shell_roof", "deep_sea_shell_roof")]:
        sid = f"{base}_stairs"
        write_json(BM_DIR / f"{sid}.json", {
            "parent": "minecraft:block/stairs",
            "textures": {"bottom": f"solarion:block/{tex}", "top": f"solarion:block/{tex}", "side": f"solarion:block/{tex}"},
        })
        write_json(BM_DIR / f"{sid}_inner.json", {
            "parent": "minecraft:block/inner_stairs",
            "textures": {"bottom": f"solarion:block/{tex}", "top": f"solarion:block/{tex}", "side": f"solarion:block/{tex}"},
        })
        write_json(BM_DIR / f"{sid}_outer.json", {
            "parent": "minecraft:block/outer_stairs",
            "textures": {"bottom": f"solarion:block/{tex}", "top": f"solarion:block/{tex}", "side": f"solarion:block/{tex}"},
        })
        variants = {}
        for facing, ry in [("east", 0), ("south", 90), ("west", 180), ("north", 270)]:
            for half, rx in [("bottom", 0), ("top", 180)]:
                for shape, sfx in [("straight", ""), ("inner_left", "_inner"), ("inner_right", "_inner"),
                                   ("outer_left", "_outer"), ("outer_right", "_outer")]:
                    y = ry
                    if shape in ("inner_left", "outer_left") and half == "bottom":
                        y = (ry + 270) % 360
                    if shape in ("inner_right", "outer_right") and half == "top":
                        y = (ry + 90) % 360
                    entry: dict[str, Any] = {"model": f"solarion:block/{sid}{sfx}", "uvlock": True}
                    if rx:
                        entry["x"] = rx
                    if y:
                        entry["y"] = y
                    variants[f"facing={facing},half={half},shape={shape}"] = entry
        write_json(BS_DIR / f"{sid}.json", {"variants": variants})
        write_json(IM_DIR / f"{sid}.json", {"parent": f"solarion:block/{sid}"})

        slid = f"{base}_slab"
        write_json(BM_DIR / f"{slid}.json", {
            "parent": "minecraft:block/slab",
            "textures": {"bottom": f"solarion:block/{tex}", "top": f"solarion:block/{tex}", "side": f"solarion:block/{tex}"},
        })
        write_json(BM_DIR / f"{slid}_top.json", {
            "parent": "minecraft:block/slab_top",
            "textures": {"bottom": f"solarion:block/{tex}", "top": f"solarion:block/{tex}", "side": f"solarion:block/{tex}"},
        })
        write_json(BS_DIR / f"{slid}.json", {
            "variants": {
                "type=bottom": {"model": f"solarion:block/{slid}"},
                "type=double": {"model": f"solarion:block/{tex}"},
                "type=top": {"model": f"solarion:block/{slid}_top"},
            }
        })
        write_json(IM_DIR / f"{slid}.json", {"parent": f"solarion:block/{slid}"})

    # Helper for multi-element sculpted 3D blocks
    def box_el(f, t, tex, shade=True):
        return {
            "from": f, "to": t, "shade": shade,
            "faces": {k: {"texture": tex} for k in ("north", "south", "east", "west", "up", "down")},
        }

    # Balustrade
    write_json(BM_DIR / "deep_sea_balustrade.json", {
        "textures": {
            "stone": "solarion:block/deep_sea_balustrade",
            "gold": "solarion:block/deep_sea_gilded_cornice",
            "particle": "solarion:block/deep_sea_balustrade",
        },
        "elements": [
            box_el([2, 0, 2], [14, 3, 14], "#stone"),
            box_el([5, 3, 5], [11, 11, 11], "#stone"),
            box_el([3, 11, 3], [13, 14, 13], "#gold"),
        ],
    })

    # Violet Sea Lantern
    write_json(BM_DIR / "deep_sea_violet_lantern.json", {
        "textures": {
            "frame": "solarion:block/deep_sea_gilded_cornice",
            "core": "solarion:block/deep_sea_lantern_core",
            "particle": "solarion:block/deep_sea_lantern_core",
        },
        "elements": [
            box_el([4, 0, 4], [12, 2, 12], "#frame"),
            box_el([5, 2, 5], [11, 10, 11], "#core", shade=False),
            box_el([4, 10, 4], [12, 12, 12], "#frame"),
            box_el([6, 12, 6], [10, 14, 10], "#frame"),
            box_el([7, 14, 7], [9, 16, 9], "#frame"),
        ],
    })

    # Amethyst Brazier
    write_json(BM_DIR / "deep_sea_amethyst_brazier.json", {
        "textures": {
            "base": "solarion:block/deep_sea_abyssal_stone",
            "trim": "solarion:block/deep_sea_gilded_cornice",
            "core": "solarion:block/deep_sea_brazier_core",
            "particle": "solarion:block/deep_sea_brazier_core",
        },
        "elements": [
            box_el([3, 0, 3], [13, 2, 13], "#base"),
            box_el([5, 2, 5], [11, 6, 11], "#base"),
            box_el([2, 6, 2], [14, 9, 14], "#trim"),
            box_el([5, 9, 5], [11, 14, 11], "#core", shade=False),
            box_el([4, 9, 6], [6, 12, 8], "#core", shade=False),
            box_el([10, 9, 8], [12, 13, 10], "#core", shade=False),
        ],
    })

    # Luminous Violet Coral (branching 3D reef cluster)
    write_json(BM_DIR / "deep_sea_luminous_coral.json", {
        "textures": {
            "coral": "solarion:block/deep_sea_luminous_coral",
            "particle": "solarion:block/deep_sea_luminous_coral",
        },
        "elements": [
            box_el([6, 0, 6], [10, 4, 10], "#coral"),
            box_el([3, 3, 6], [7, 10, 9], "#coral", shade=False),
            box_el([9, 3, 7], [13, 11, 10], "#coral", shade=False),
            box_el([6, 4, 3], [9, 12, 6], "#coral", shade=False),
            box_el([7, 4, 10], [10, 14, 13], "#coral", shade=False),
            box_el([1, 8, 7], [4, 13, 9], "#coral", shade=False),
        ],
    })

    # Abyssal Glow Anemone
    write_json(BM_DIR / "deep_sea_abyss_anemone.json", {
        "textures": {
            "anem": "solarion:block/deep_sea_abyss_anemone",
            "core": "solarion:block/deep_sea_pearl_orb",
            "particle": "solarion:block/deep_sea_abyss_anemone",
        },
        "elements": [
            box_el([4, 0, 4], [12, 4, 12], "#anem"),
            box_el([6, 4, 6], [10, 7, 10], "#core", shade=False),
            box_el([3, 4, 6], [5, 11, 8], "#anem", shade=False),
            box_el([11, 4, 8], [13, 10, 10], "#anem", shade=False),
            box_el([6, 4, 3], [8, 12, 5], "#anem", shade=False),
            box_el([8, 4, 11], [10, 11, 13], "#anem", shade=False),
            box_el([4, 4, 10], [6, 9, 12], "#anem", shade=False),
            box_el([10, 4, 4], [12, 10, 6], "#anem", shade=False),
        ],
    })

    # Abyssal Pearl Beacon
    write_json(BM_DIR / "deep_sea_pearl_orb.json", {
        "textures": {
            "cradle": "solarion:block/deep_sea_gilded_cornice",
            "pearl": "solarion:block/deep_sea_pearl_orb",
            "particle": "solarion:block/deep_sea_pearl_orb",
        },
        "elements": [
            box_el([4, 0, 4], [12, 2, 12], "#cradle"),
            box_el([3, 2, 7], [5, 8, 9], "#cradle"),
            box_el([11, 2, 7], [13, 8, 9], "#cradle"),
            box_el([7, 2, 3], [9, 8, 5], "#cradle"),
            box_el([7, 2, 11], [9, 8, 13], "#cradle"),
            box_el([5, 3, 5], [11, 9, 11], "#pearl", shade=False),
            box_el([4, 4, 6], [12, 8, 10], "#pearl", shade=False),
            box_el([6, 4, 4], [10, 8, 12], "#pearl", shade=False),
            box_el([6, 10, 6], [10, 12, 10], "#cradle"),
        ],
    })

    for bid in (
        "deep_sea_balustrade",
        "deep_sea_violet_lantern",
        "deep_sea_amethyst_brazier",
        "deep_sea_luminous_coral",
        "deep_sea_abyss_anemone",
        "deep_sea_pearl_orb",
    ):
        write_json(BS_DIR / f"{bid}.json", {"variants": {"": {"model": f"solarion:block/{bid}"}}})
        write_json(IM_DIR / f"{bid}.json", {"parent": f"solarion:block/{bid}"})


# ---------------------------------------------------------------------------
# Pure Python Gzipped Minecraft NBT Writer (DataVersion 3465 = 1.20.1)
# ---------------------------------------------------------------------------
def _nbt_str(s: str) -> bytes:
    b = s.encode("utf-8")
    return struct.pack(">H", len(b)) + b


def _nbt_val(tag_type: int, val: Any) -> bytes:
    if tag_type == 3:
        return struct.pack(">i", int(val))
    if tag_type == 8:
        return _nbt_str(str(val))
    if tag_type == 9:
        sub_type, items = val
        out = struct.pack(">Bi", sub_type, len(items))
        for item in items:
            out += _nbt_val(sub_type, item)
        return out
    if tag_type == 10:
        out = b""
        for k, (t, v) in val.items():
            out += struct.pack(">B", t) + _nbt_str(k) + _nbt_val(t, v)
        return out + b"\x00"
    raise ValueError(f"Unsupported NBT tag type {tag_type}")


def write_structure_nbt(path: Path, grid: dict[tuple[int, int, int], tuple[str, dict[str, str]]],
                        sx: int, sy: int, sz: int) -> None:
    palette_map: dict[tuple[str, tuple[tuple[str, str], ...]], int] = {}
    palette_nbt: list[dict[str, Any]] = []
    blocks_nbt: list[dict[str, Any]] = []

    def get_state_idx(name: str, props: dict[str, str]) -> int:
        key = (name, tuple(sorted(props.items())))
        if key not in palette_map:
            palette_map[key] = len(palette_nbt)
            entry: dict[str, Any] = {"Name": (8, name)}
            if props:
                entry["Properties"] = (10, {k: (8, str(v)) for k, v in sorted(props.items())})
            palette_nbt.append(entry)
        return palette_map[key]

    water_idx = get_state_idx("minecraft:water", {"level": "0"})
    for y in range(sy):
        for z in range(sz):
            for x in range(sx):
                name, props = grid.get((x, y, z), ("minecraft:water", {"level": "0"}))
                assert "air" not in name, f"Air block forbidden in deep sea template: {name}"
                idx = water_idx if name == "minecraft:water" else get_state_idx(name, props)
                blocks_nbt.append({
                    "pos": (9, (3, [x, y, z])),
                    "state": (3, idx),
                })

    root = {
        "DataVersion": (3, 3465),
        "size": (9, (3, [sx, sy, sz])),
        "palette": (9, (10, palette_nbt)),
        "blocks": (9, (10, blocks_nbt)),
        "entities": (9, (10, [])),
    }
    raw = struct.pack(">B", 10) + _nbt_str("") + _nbt_val(10, root)
    path.write_bytes(gzip.compress(raw))


# ---------------------------------------------------------------------------
# Structure Builders (100% waterlogged, rich architectural detail)
# ---------------------------------------------------------------------------
W = ("minecraft:water", {"level": "0"})
WATERLOGGED_BLOCKS = {
    "deep_sea_violet_brick_stairs",
    "deep_sea_violet_brick_slab",
    "deep_sea_shell_roof_stairs",
    "deep_sea_shell_roof_slab",
    "deep_sea_balustrade",
    "deep_sea_violet_lantern",
    "deep_sea_amethyst_brazier",
    "deep_sea_luminous_coral",
    "deep_sea_abyss_anemone",
    "deep_sea_pearl_orb",
}


def blk(short: str, **props: str) -> tuple[str, dict[str, str]]:
    if short == "water":
        return W
    p = dict(props)
    if short in WATERLOGGED_BLOCKS:
        p.setdefault("waterlogged", "true")
    return (f"solarion:{short}", p)


def fill(g, x0, y0, z0, x1, y1, z1, state):
    for y in range(y0, y1 + 1):
        for z in range(z0, z1 + 1):
            for x in range(x0, x1 + 1):
                g[(x, y, z)] = state


def brick_or_cracked(x, y, z, chance=0.22):
    return blk("deep_sea_cracked_brick" if h2(x + z * 3, y * 5, 101) < chance else "deep_sea_violet_brick")


def build_grand_triumphal_gate() -> tuple[dict, int, int, int]:
    """9x21x17 vaulted twin-tower submarine entry arch. Open channel z=4..12, y=0..13 (9w x 14h)."""
    sx, sy, sz = 9, 21, 17
    g: dict = {}
    # Underwater channel guide floor pavers across open bay
    for x in range(sx):
        for z in range(4, 13):
            g[(x, 0, z)] = blk("deep_sea_canal_marker") if z in (4, 8, 12) else blk("deep_sea_mosaic_tile")
    # Twin North & South towers (z=0..3 and z=13..16)
    for tz0 in (0, 13):
        fill(g, 0, 0, tz0, sx - 1, 1, tz0 + 3, blk("deep_sea_abyssal_stone"))
        for y in range(2, 16):
            for x in (1, 7):
                for z in (tz0, tz0 + 3):
                    g[(x, y, z)] = blk("deep_sea_pillar", axis="y")
            for x in range(2, 7):
                g[(x, y, tz0)] = brick_or_cracked(x, y, tz0)
                g[(x, y, tz0 + 3)] = brick_or_cracked(x, y, tz0 + 3)
            for z in (tz0 + 1, tz0 + 2):
                g[(1, y, z)] = blk("deep_sea_stained_glass") if 5 <= y <= 11 else brick_or_cracked(1, y, z)
                g[(7, y, z)] = blk("deep_sea_stained_glass") if 5 <= y <= 11 else brick_or_cracked(7, y, z)
        # Mid cornice belt & carved relief medallion
        for x in range(1, 8):
            for z in (tz0, tz0 + 3):
                g[(x, 7, z)] = blk("deep_sea_gilded_cornice")
                g[(x, 15, z)] = blk("deep_sea_gilded_cornice")
        g[(4, 10, tz0)] = blk("deep_sea_carved_relief")
        g[(4, 10, tz0 + 3)] = blk("deep_sea_carved_relief")
        # Tower crown & amethyst brazier beacon
        fill(g, 1, 16, tz0, 7, 16, tz0 + 3, blk("deep_sea_shell_roof"))
        fill(g, 2, 17, tz0 + 1, 6, 17, tz0 + 2, blk("deep_sea_shell_roof"))
        g[(4, 18, tz0 + 1)] = blk("deep_sea_amethyst_brazier")
        g[(4, 18, tz0 + 2)] = blk("deep_sea_amethyst_brazier")
        # Flank lanterns & balustrade accents
        g[(0, 1, tz0 + 1)] = blk("deep_sea_pearl_orb")
        g[(8, 1, tz0 + 2)] = blk("deep_sea_pearl_orb")
        g[(0, 4, tz0)] = blk("deep_sea_violet_lantern")
        g[(8, 4, tz0 + 3)] = blk("deep_sea_violet_lantern")
        g[(2, 2, tz0 + (3 if tz0 == 0 else 0))] = blk("deep_sea_luminous_coral")
        g[(6, 2, tz0 + (3 if tz0 == 0 else 0))] = blk("deep_sea_abyss_anemone")
    # High vaulted arch spanning z=4..12 ABOVE y=14 (clear height = 14 blocks!)
    for x in range(1, 8):
        for z in range(4, 13):
            dist = abs(z - 8)
            arch_y = 14 if dist >= 3 else 15 if dist == 2 else 16
            if x in (1, 7) or z in (4, 12):
                g[(x, arch_y, z)] = blk("deep_sea_gilded_cornice")
            else:
                g[(x, arch_y, z)] = blk("deep_sea_carved_relief") if (x == 4 and z == 8) else blk("deep_sea_violet_brick")
            if arch_y <= 16:
                g[(x, 17, z)] = blk("deep_sea_shell_roof") if x in (2, 3, 4, 5, 6) else blk("deep_sea_balustrade")
    # Crown crest finial over center of arch (y=18..20)
    fill(g, 3, 18, 6, 5, 18, 10, blk("deep_sea_gilded_cornice"))
    g[(4, 19, 8)] = blk("deep_sea_carved_relief")
    g[(4, 20, 8)] = blk("deep_sea_pearl_orb")
    g[(4, 15, 8)] = blk("deep_sea_violet_lantern")
    # Clear submarine channel interior guaranteed
    for x in range(sx):
        for y in range(1, 14):
            for z in range(4, 13):
                g[(x, y, z)] = W
    return g, sx, sy, sz


def build_aqueduct_arch_span() -> tuple[dict, int, int, int]:
    """7x21x17 ceremonial mid-channel viaduct arch. Open channel z=4..12, y=0..13."""
    sx, sy, sz = 7, 21, 17
    g: dict = {}
    for x in range(sx):
        for z in range(4, 13):
            g[(x, 0, z)] = blk("deep_sea_canal_marker") if z == 8 else blk("deep_sea_abyssal_stone")
    for tz0 in (0, 13):
        fill(g, 1, 0, tz0, 5, 1, tz0 + 3, blk("deep_sea_abyssal_stone"))
        for y in range(2, 15):
            for x in (1, 5):
                for z in (tz0, tz0 + 3):
                    g[(x, y, z)] = blk("deep_sea_pillar", axis="y")
            for x in (2, 3, 4):
                g[(x, y, tz0)] = blk("deep_sea_stained_glass") if 5 <= y <= 10 else brick_or_cracked(x, y, tz0)
                g[(x, y, tz0 + 3)] = blk("deep_sea_stained_glass") if 5 <= y <= 10 else brick_or_cracked(x, y, tz0 + 3)
        fill(g, 1, 15, tz0, 5, 15, tz0 + 3, blk("deep_sea_gilded_cornice"))
        g[(3, 16, tz0 + 1)] = blk("deep_sea_amethyst_brazier")
        g[(3, 16, tz0 + 2)] = blk("deep_sea_amethyst_brazier")
        g[(0, 2, tz0 + 1)] = blk("deep_sea_abyss_anemone")
        g[(6, 2, tz0 + 2)] = blk("deep_sea_luminous_coral")
    for x in range(1, 6):
        for z in range(4, 13):
            g[(x, 15, z)] = blk("deep_sea_gilded_cornice") if x in (1, 5) else blk("deep_sea_mosaic_tile")
            g[(x, 16, z)] = blk("deep_sea_balustrade") if x in (1, 5) else W
    g[(3, 14, 6)] = blk("deep_sea_pearl_orb")
    g[(3, 14, 10)] = blk("deep_sea_pearl_orb")
    g[(3, 16, 8)] = blk("deep_sea_pearl_orb")
    g[(3, 17, 8)] = blk("deep_sea_carved_relief")
    g[(3, 18, 8)] = blk("deep_sea_shell_roof")
    g[(3, 19, 8)] = blk("deep_sea_violet_lantern")
    for x in range(sx):
        for y in range(1, 14):
            for z in range(4, 13):
                g[(x, y, z)] = W
    return g, sx, sy, sz


def build_sunken_palace_north() -> tuple[dict, int, int, int]:
    """23x20x17 grand royal sunken palace with colonnade, amethyst lancet windows & shell dome."""
    sx, sy, sz = 23, 20, 17
    g: dict = {}
    # Stepped foundation plinth + mosaic courtyard
    fill(g, 1, 0, 1, 21, 0, 15, blk("deep_sea_abyssal_stone"))
    fill(g, 2, 1, 2, 20, 1, 14, blk("deep_sea_mosaic_tile"))
    # Outer corner garden flora & pearl beacons
    for cx, cz in ((0, 0), (22, 0), (0, 16), (22, 16)):
        g[(cx, 0, cz)] = blk("deep_sea_abyssal_stone")
        g[(cx, 1, cz)] = blk("deep_sea_luminous_coral") if (cx + cz) % 4 == 0 else blk("deep_sea_abyss_anemone")
    for bx in (4, 18):
        g[(bx, 2, 14)] = blk("deep_sea_pearl_orb")
        g[(bx, 2, 2)] = blk("deep_sea_violet_lantern")
    # Main palace shell (x=3..19, z=3..13, y=2..10) with grand south entrance opening
    for y in range(2, 11):
        for x in range(3, 20):
            for z in (3, 13):
                if z == 13 and 9 <= x <= 13 and y <= 7:
                    g[(x, y, z)] = W  # Grand swim-in royal entrance portal
                elif x in (3, 7, 11, 15, 19):
                    g[(x, y, z)] = blk("deep_sea_pillar", axis="y")
                elif x in (5, 9, 13, 17) and 4 <= y <= 8:
                    g[(x, y, z)] = blk("deep_sea_stained_glass")
                elif y == 10:
                    g[(x, y, z)] = blk("deep_sea_gilded_cornice")
                else:
                    g[(x, y, z)] = brick_or_cracked(x, y, z, 0.16)
        for z in range(4, 13):
            for x in (3, 19):
                if z in (6, 8, 10) and 4 <= y <= 8:
                    g[(x, y, z)] = blk("deep_sea_stained_glass")
                elif z in (5, 11):
                    g[(x, y, z)] = blk("deep_sea_pillar", axis="y")
                elif y == 10:
                    g[(x, y, z)] = blk("deep_sea_gilded_cornice")
                else:
                    g[(x, y, z)] = brick_or_cracked(x, y, z, 0.16)
    # Interior royal throne dais & glowing crystal altar
    fill(g, 9, 2, 5, 13, 2, 7, blk("deep_sea_carved_relief"))
    g[(11, 3, 6)] = blk("deep_sea_amethyst_brazier")
    for lx, lz in ((7, 8), (15, 8), (7, 11), (15, 11)):
        g[(lx, 2, lz)] = blk("deep_sea_violet_lantern")
    g[(5, 2, 6)] = blk("deep_sea_luminous_coral")
    g[(17, 2, 6)] = blk("deep_sea_abyss_anemone")
    # South porch balustrades
    for bx in (5, 6, 7, 15, 16, 17):
        g[(bx, 2, 15)] = blk("deep_sea_balustrade")
    # Flat cornice roof terrace
    fill(g, 2, 11, 2, 20, 11, 14, blk("deep_sea_shell_roof"))
    for x in range(2, 21):
        g[(x, 12, 2)] = blk("deep_sea_balustrade") if x % 2 == 0 else blk("deep_sea_violet_brick_slab", type="bottom")
        g[(x, 12, 14)] = blk("deep_sea_balustrade") if x % 2 == 0 else blk("deep_sea_violet_brick_slab", type="bottom")
    for z in range(3, 14):
        g[(2, 12, z)] = blk("deep_sea_balustrade") if z % 2 == 0 else blk("deep_sea_violet_brick_slab", type="bottom")
        g[(20, 12, z)] = blk("deep_sea_balustrade") if z % 2 == 0 else blk("deep_sea_violet_brick_slab", type="bottom")
    for cx, cz in ((2, 2), (20, 2), (2, 14), (20, 14)):
        g[(cx, 12, cz)] = blk("deep_sea_violet_lantern")
    # Tiered royal shell dome centered at (11, 8)
    for dy, r in ((0, 5.2), (1, 4.7), (2, 4.2), (3, 3.5), (4, 2.7), (5, 1.8), (6, 0.9)):
        y = 12 + dy
        for x in range(4, 19):
            for z in range(2, 15):
                d = math.hypot((x - 11) * 0.85, z - 8)
                if r - 0.9 <= d <= r:
                    if dy in (1, 2) and (x + z) % 3 == 0:
                        g[(x, y, z)] = blk("deep_sea_stained_glass")
                    else:
                        g[(x, y, z)] = blk("deep_sea_gilded_cornice" if dy == 0 else "deep_sea_shell_roof")
                elif d < r - 0.9:
                    g[(x, y, z)] = W
    g[(11, 18, 8)] = blk("deep_sea_gilded_cornice")
    g[(11, 19, 8)] = blk("deep_sea_pearl_orb")
    # Twin side turrets on roof flanks
    for tx in (4, 18):
        fill(g, tx - 1, 12, 8 - 1, tx + 1, 14, 8 + 1, blk("deep_sea_violet_brick"))
        g[(tx, 13, 8)] = blk("deep_sea_stained_glass")
        fill(g, tx - 1, 15, 7, tx + 1, 15, 9, blk("deep_sea_shell_roof"))
        g[(tx, 16, 8)] = blk("deep_sea_amethyst_brazier")
    return g, sx, sy, sz


def build_tidal_observatory_south() -> tuple[dict, int, int, int]:
    """21x20x17 circular sunken observatory rotunda with stained-glass cupola & pearl altar."""
    sx, sy, sz = 21, 20, 17
    cx, cz = 10, 8
    g: dict = {}
    for x in range(sx):
        for z in range(sz):
            d = math.hypot((x - cx) * 0.82, z - cz)
            if d <= 7.8:
                g[(x, 0, z)] = blk("deep_sea_abyssal_stone")
                if d <= 6.8:
                    g[(x, 1, z)] = blk("deep_sea_mosaic_tile") if d > 2.2 else blk("deep_sea_carved_relief")
                # Outer ring wall with 4 cardinal swim-through portals
                if 5.9 <= d <= 7.0:
                    cardinal = (abs(x - cx) <= 2) or (abs(z - cz) <= 2)
                    for y in range(2, 10):
                        if cardinal and y <= 6:
                            g[(x, y, z)] = W
                        elif y == 9:
                            g[(x, y, z)] = blk("deep_sea_gilded_cornice")
                        elif 4 <= y <= 7 and (x + z) % 2 == 0:
                            g[(x, y, z)] = blk("deep_sea_stained_glass")
                        elif (x + z) % 3 == 0:
                            g[(x, y, z)] = blk("deep_sea_pillar", axis="y")
                        else:
                            g[(x, y, z)] = brick_or_cracked(x, y, z, 0.2)
    # Interior central pearl astrolabe altar
    fill(g, cx - 1, 2, cz - 1, cx + 1, 2, cz + 1, blk("deep_sea_gilded_cornice"))
    g[(cx, 3, cz)] = blk("deep_sea_pillar", axis="y")
    g[(cx, 4, cz)] = blk("deep_sea_pearl_orb")
    for ox, oz in ((cx - 4, cz - 3), (cx + 4, cz - 3), (cx - 4, cz + 3), (cx + 4, cz + 3)):
        g[(ox, 2, oz)] = blk("deep_sea_luminous_coral") if oz < cz else blk("deep_sea_abyss_anemone")
    # Stepped translucent amethyst dome cupola
    for dy, r in ((0, 6.2), (1, 5.6), (2, 4.9), (3, 4.1), (4, 3.2), (5, 2.2), (6, 1.1)):
        y = 10 + dy
        for x in range(sx):
            for z in range(sz):
                d = math.hypot((x - cx) * 0.82, z - cz)
                if r - 0.85 <= d <= r:
                    if dy >= 2 and (x + z) % 2 == 0:
                        g[(x, y, z)] = blk("deep_sea_stained_glass")
                    else:
                        g[(x, y, z)] = blk("deep_sea_gilded_cornice" if dy == 0 else "deep_sea_shell_roof")
    g[(cx, 17, cz)] = blk("deep_sea_amethyst_brazier")
    g[(cx, 18, cz)] = blk("deep_sea_pearl_orb")
    # Exterior garden lamps
    for lx, lz in ((2, 4), (18, 4), (2, 12), (18, 12)):
        g[(lx, 1, lz)] = blk("deep_sea_violet_lantern")
    return g, sx, sy, sz


def build_submarine_dock_north() -> tuple[dict, int, int, int]:
    """10x13x8 submarine mooring pier & dismount terrace."""
    sx, sy, sz = 10, 13, 8
    g: dict = {}
    fill(g, 0, 0, 0, sx - 1, 0, sz - 1, blk("deep_sea_abyssal_stone"))
    fill(g, 1, 1, 1, sx - 2, 1, sz - 2, blk("deep_sea_mosaic_tile"))
    for x in (1, 4, 8):
        for y in range(2, 9):
            g[(x, y, 1)] = blk("deep_sea_pillar", axis="y")
        g[(x, 9, 1)] = blk("deep_sea_gilded_cornice")
    for x in range(1, 9):
        g[(x, 9, 2)] = blk("deep_sea_shell_roof")
        g[(x, 9, 3)] = blk("deep_sea_shell_roof_slab", type="top")
    # Mooring bollards & bright channel guidance beacons on channel edge (z=sz-1)
    for bx in (1, 8):
        g[(bx, 2, sz - 1)] = blk("deep_sea_carved_relief")
        g[(bx, 3, sz - 1)] = blk("deep_sea_pearl_orb")
        g[(bx, 10, 1)] = blk("deep_sea_amethyst_brazier")
    g[(4, 2, sz - 2)] = blk("deep_sea_violet_lantern")
    g[(2, 2, 2)] = blk("deep_sea_luminous_coral")
    g[(7, 2, 2)] = blk("deep_sea_abyss_anemone")
    for x in (2, 3, 5, 6, 7):
        g[(x, 2, 0)] = blk("deep_sea_balustrade")
    return g, sx, sy, sz


def build_sunken_market_south() -> tuple[dict, int, int, int]:
    """10x14x8 weathered colonnaded sunken arcade with cracked masonry & glowing flora."""
    sx, sy, sz = 10, 14, 8
    g: dict = {}
    fill(g, 0, 0, 0, sx - 1, 0, sz - 1, blk("deep_sea_abyssal_stone"))
    fill(g, 1, 1, 1, sx - 2, 1, sz - 2, blk("deep_sea_mosaic_tile"))
    for x in (1, 5, 8):
        for y in range(2, 10):
            g[(x, y, sz - 2)] = blk("deep_sea_pillar", axis="y")
        g[(x, 10, sz - 2)] = blk("deep_sea_gilded_cornice")
    for x in range(1, 9):
        for z in (sz - 3, sz - 2):
            g[(x, 10, z)] = brick_or_cracked(x, 10, z, 0.35)
        g[(x, 11, sz - 2)] = blk("deep_sea_shell_roof") if x % 2 == 0 else blk("deep_sea_balustrade")
    # Decorative ruined arch stubs on front
    for y in range(2, 6):
        g[(1, y, 1)] = blk("deep_sea_pillar", axis="y")
        g[(8, y, 1)] = blk("deep_sea_pillar", axis="y")
    g[(1, 6, 1)] = blk("deep_sea_pearl_orb")
    g[(8, 6, 1)] = blk("deep_sea_pearl_orb")
    g[(3, 2, 3)] = blk("deep_sea_luminous_coral")
    g[(6, 2, 4)] = blk("deep_sea_abyss_anemone")
    g[(4, 2, 5)] = blk("deep_sea_amethyst_brazier")
    g[(2, 2, 6)] = blk("deep_sea_violet_lantern")
    g[(7, 2, 6)] = blk("deep_sea_violet_lantern")
    return g, sx, sy, sz


def build_arena_sentinel_pylon() -> tuple[dict, int, int, int]:
    """7x19x7 towering Leviathan Gate obelisk framing the East Boss Arena threshold."""
    sx, sy, sz = 7, 19, 7
    g: dict = {}
    fill(g, 0, 0, 0, 6, 1, 6, blk("deep_sea_abyssal_stone"))
    fill(g, 1, 2, 1, 5, 2, 5, blk("deep_sea_mosaic_tile"))
    for y in range(3, 14):
        fill(g, 2, y, 2, 4, y, 4, blk("deep_sea_violet_brick") if y not in (7, 11) else blk("deep_sea_gilded_cornice"))
        if y in (5, 9):
            g[(3, y, 2)] = blk("deep_sea_carved_relief")
            g[(3, y, 4)] = blk("deep_sea_carved_relief")
            g[(2, y, 3)] = blk("deep_sea_carved_relief")
            g[(4, y, 3)] = blk("deep_sea_carved_relief")
    for cx, cz in ((1, 1), (5, 1), (1, 5), (5, 5)):
        for y in range(3, 10):
            g[(cx, y, cz)] = blk("deep_sea_pillar", axis="y")
        g[(cx, 10, cz)] = blk("deep_sea_violet_lantern")
    fill(g, 2, 14, 2, 4, 15, 4, blk("deep_sea_shell_roof"))
    g[(3, 16, 3)] = blk("deep_sea_stained_glass")
    g[(3, 17, 3)] = blk("deep_sea_amethyst_brazier")
    g[(3, 18, 3)] = blk("deep_sea_pearl_orb")
    g[(0, 2, 3)] = blk("deep_sea_luminous_coral")
    g[(6, 2, 3)] = blk("deep_sea_abyss_anemone")
    return g, sx, sy, sz


def build_coral_promenade_garden() -> tuple[dict, int, int, int]:
    """9x11x7 terraced bioluminescent coral & anemone flank garden."""
    sx, sy, sz = 9, 11, 7
    g: dict = {}
    fill(g, 0, 0, 0, 8, 0, 6, blk("deep_sea_abyssal_stone"))
    fill(g, 1, 1, 1, 7, 1, 5, blk("deep_sea_mosaic_tile"))
    for x in (0, 8):
        for z in (0, 6):
            g[(x, 1, z)] = blk("deep_sea_balustrade")
    for x in range(1, 8):
        for z in range(1, 6):
            if (x + z) % 2 == 0 and (x, z) != (4, 3):
                g[(x, 2, z)] = blk("deep_sea_luminous_coral" if (x % 2 == 0) else "deep_sea_abyss_anemone")
    # Central reef shrine column
    for y in range(2, 7):
        g[(4, y, 3)] = blk("deep_sea_pillar", axis="y")
    g[(4, 7, 3)] = blk("deep_sea_gilded_cornice")
    g[(4, 8, 3)] = blk("deep_sea_pearl_orb")
    g[(2, 2, 3)] = blk("deep_sea_violet_lantern")
    g[(6, 2, 3)] = blk("deep_sea_violet_lantern")
    return g, sx, sy, sz


def build_grand_cathedral_nave() -> tuple[dict, int, int, int]:
    """25x21x21 monumental outer-ring abyssal cathedral (ready for expanded cityRadius=76)."""
    sx, sy, sz = 25, 21, 21
    g: dict = {}
    fill(g, 1, 0, 1, 23, 0, 19, blk("deep_sea_abyssal_stone"))
    fill(g, 2, 1, 2, 22, 1, 18, blk("deep_sea_mosaic_tile"))
    for y in range(2, 13):
        for x in range(3, 22):
            for z in (3, 17):
                if x in (3, 7, 12, 17, 21):
                    g[(x, y, z)] = blk("deep_sea_pillar", axis="y")
                elif x in (5, 9, 10, 14, 15, 19) and 4 <= y <= 10:
                    g[(x, y, z)] = blk("deep_sea_stained_glass")
                elif y == 12:
                    g[(x, y, z)] = blk("deep_sea_gilded_cornice")
                else:
                    g[(x, y, z)] = brick_or_cracked(x, y, z, 0.14)
        for z in range(4, 17):
            for x in (3, 21):
                if x == 3 and 8 <= z <= 12 and y <= 8:
                    g[(x, y, z)] = W
                elif 7 <= z <= 13 and 5 <= y <= 10 and z != 10:
                    g[(x, y, z)] = blk("deep_sea_stained_glass")
                else:
                    g[(x, y, z)] = brick_or_cracked(x, y, z, 0.14)
    # Vaulted nave roof, closed rose-window gables, & twin spires
    for z in range(3, 18):
        dz = abs(z - 10)
        ry = 13 + max(0, 5 - dz)
        for x in range(3, 22):
            g[(x, ry, z)] = blk("deep_sea_shell_roof") if x % 4 != 0 else blk("deep_sea_gilded_cornice")
        for gx in (3, 21):
            for gy in range(13, ry):
                rose = abs(z - 10) + abs(gy - 14) <= 2
                g[(gx, gy, z)] = blk("deep_sea_stained_glass") if rose else brick_or_cracked(gx, gy, z, 0.14)
    for sx_pos in (5, 19):
        for y in range(13, 19):
            fill(g, sx_pos - 1, y, 9, sx_pos + 1, y, 11, blk("deep_sea_violet_brick"))
        g[(sx_pos, 19, 10)] = blk("deep_sea_amethyst_brazier")
        g[(sx_pos, 20, 10)] = blk("deep_sea_pearl_orb")
    g[(12, 2, 10)] = blk("deep_sea_carved_relief")
    g[(12, 3, 10)] = blk("deep_sea_pearl_orb")
    return g, sx, sy, sz


def build_sunken_canal_viaduct() -> tuple[dict, int, int, int]:
    """19x19x11 sweeping outer-ring multi-arch submarine highway viaduct."""
    sx, sy, sz = 19, 19, 11
    g: dict = {}
    for x in range(sx):
        g[(x, 0, 5)] = blk("deep_sea_canal_marker")
        for px in (1, 9, 17):
            for pz in (1, 9):
                for y in range(0, 15):
                    g[(px, y, pz)] = blk("deep_sea_pillar", axis="y")
                g[(px, 15, pz)] = blk("deep_sea_gilded_cornice")
                g[(px, 16, pz)] = blk("deep_sea_amethyst_brazier")
    for x in range(sx):
        for z in range(1, 10):
            g[(x, 14, z)] = blk("deep_sea_gilded_cornice") if z in (1, 9) else blk("deep_sea_shell_roof")
            g[(x, 15, z)] = blk("deep_sea_balustrade") if z in (1, 9) else W
    g[(5, 13, 5)] = blk("deep_sea_pearl_orb")
    g[(13, 13, 5)] = blk("deep_sea_pearl_orb")
    return g, sx, sy, sz


# ---------------------------------------------------------------------------
# Placement Manifest & Strict Geometric Auditing
# ---------------------------------------------------------------------------
TEMPLATES = {
    "grand_triumphal_gate": build_grand_triumphal_gate,
    "aqueduct_arch_span": build_aqueduct_arch_span,
    "sunken_palace_north": build_sunken_palace_north,
    "tidal_observatory_south": build_tidal_observatory_south,
    "submarine_dock_north": build_submarine_dock_north,
    "sunken_market_south": build_sunken_market_south,
    "arena_sentinel_pylon": build_arena_sentinel_pylon,
    "coral_promenade_garden": build_coral_promenade_garden,
    "grand_cathedral_nave": build_grand_cathedral_nave,
    "sunken_canal_viaduct": build_sunken_canal_viaduct,
}

# All 10 core instances fit STRICTLY inside cityRadius=38, halfHeight=10
CORE_PLACEMENTS = [
    ("entry_gate", "grand_triumphal_gate", -21, -10, -8),
    ("central_aqueduct", "aqueduct_arch_span", -6, -10, -8),
    ("north_palace", "sunken_palace_north", -15, -10, -30),
    ("south_observatory", "tidal_observatory_south", -14, -10, 14),
    ("west_dock", "submarine_dock_north", -27, -10, -18),
    ("west_market", "sunken_market_south", -27, -10, 11),
    ("arena_pylon_north", "arena_sentinel_pylon", 8, -10, -19),
    ("arena_pylon_south", "arena_sentinel_pylon", 8, -10, 13),
    ("garden_north", "coral_promenade_garden", 15, -10, -28),
    ("garden_south", "coral_promenade_garden", 15, -10, 22),
]


def audit_core_placements(built: dict[str, tuple[dict, int, int, int]]) -> None:
    occupied: dict[tuple[int, int, int], str] = {}
    for pid, tname, ax, ay, az in CORE_PLACEMENTS:
        g, sx, sy, sz = built[tname]
        for (lx, ly, lz), (bname, _) in g.items():
            if bname == "minecraft:water":
                continue
            wx, wy, wz = ax + lx, ay + ly, az + lz
            assert -10 <= wy <= 10, f"{pid} block {(wx, wy, wz)} outside Y [-10..10]"
            assert wx * wx + wz * wz <= 37 * 37, f"{pid} block {(wx, wy, wz)} outside r=37 (d={math.hypot(wx, wz):.2f})"
            trench = ((wx + 30.0) / 5.0) ** 2 + (wz / 9.0) ** 2
            assert trench > 1.0, f"{pid} block {(wx, wy, wz)} enters west trench ({trench:.2f})"
            if -30 <= wx <= 11 and -3 <= wz <= 3 and -9 <= wy <= 2:
                raise AssertionError(f"{pid} block {(wx, wy, wz)} blocks main submarine channel")
            arena_d2 = (wx - 24) ** 2 + wz ** 2
            assert arena_d2 > 13 ** 2, f"{pid} block {(wx, wy, wz)} enters boss arena"
            assert (wx, wy, wz) not in occupied, f"Overlap at {(wx, wy, wz)}: {occupied[(wx, wy, wz)]} vs {pid}"
            occupied[(wx, wy, wz)] = pid


# ---------------------------------------------------------------------------
# Previews (Blocks sheet, Top-down Master Blueprint, 3D Isometric Renders)
# ---------------------------------------------------------------------------
BLOCK_COLORS = {
    "deep_sea_abyssal_stone": (34, 38, 66),
    "deep_sea_violet_brick": (92, 56, 130),
    "deep_sea_cracked_brick": (72, 62, 114),
    "deep_sea_violet_brick_stairs": (98, 60, 138),
    "deep_sea_violet_brick_slab": (98, 60, 138),
    "deep_sea_carved_relief": (146, 98, 198),
    "deep_sea_pillar": (118, 78, 158),
    "deep_sea_gilded_cornice": (212, 180, 112),
    "deep_sea_mosaic_tile": (108, 66, 148),
    "deep_sea_canal_marker": (118, 224, 248),
    "deep_sea_shell_roof": (136, 62, 168),
    "deep_sea_shell_roof_stairs": (148, 72, 180),
    "deep_sea_shell_roof_slab": (148, 72, 180),
    "deep_sea_stained_glass": (162, 92, 232),
    "deep_sea_balustrade": (148, 118, 178),
    "deep_sea_violet_lantern": (218, 164, 255),
    "deep_sea_amethyst_brazier": (244, 112, 232),
    "deep_sea_luminous_coral": (224, 96, 206),
    "deep_sea_abyss_anemone": (112, 232, 238),
    "deep_sea_pearl_orb": (235, 240, 255),
}


def render_blocks_preview(textures: dict[str, Image.Image]) -> None:
    cols, cell = 5, 116
    names = list(textures.keys())
    rows = math.ceil(len(names) / cols)
    canvas = Image.new("RGB", (cols * cell + 20, rows * cell + 28), (16, 14, 28))
    draw = ImageDraw.Draw(canvas)
    draw.text((12, 6), "Deep Sea Sunken City — Original Purple Palette Textures", fill=(230, 210, 255))
    for i, name in enumerate(names):
        r, c = divmod(i, cols)
        x0 = 14 + c * cell
        y0 = 26 + r * cell
        draw.rectangle([x0, y0, x0 + cell - 10, y0 + cell - 10], fill=(28, 24, 46), outline=(92, 64, 132))
        tile = textures[name].convert("RGBA").resize((68, 68), Image.Resampling.NEAREST)
        canvas.paste(tile, (x0 + 19, y0 + 10), tile)
        short = name.replace("deep_sea_", "")
        draw.text((x0 + 6, y0 + 84), short[:16], fill=(225, 215, 245))
    canvas.save(PREVIEW_DIR / "deep_sea_blocks_preview.png")


def render_city_map(built: dict[str, tuple[dict, int, int, int]]) -> None:
    size, scale, mid = 760, 8.8, 380
    img = Image.new("RGB", (size, size), (12, 10, 24))
    draw = ImageDraw.Draw(img)

    # Outer r=38 city boundary
    rr = 38 * scale
    draw.ellipse([mid - rr, mid - rr, mid + rr, mid + rr], fill=(24, 22, 48), outline=(146, 98, 214), width=3)
    # Submarine main channel (z=-3..+3, x=-30..+24)
    draw.rectangle([mid - 30 * scale, mid - 3.5 * scale, mid + 24 * scale, mid + 3.5 * scale],
                   fill=(26, 62, 92), outline=(96, 224, 246), width=2)
    # West Trench elliptical drop shaft
    draw.ellipse([mid + (-30 - 5) * scale, mid - 9 * scale, mid + (-30 + 5) * scale, mid + 9 * scale],
                 fill=(34, 88, 128), outline=(136, 244, 255), width=2)
    # East Boss Arena (x=+24, r=13)
    ar = 13 * scale
    draw.ellipse([mid + 24 * scale - ar, mid - ar, mid + 24 * scale + ar, mid + ar],
                 fill=(48, 20, 62), outline=(235, 118, 255), width=3)

    # Footprint of every actual structural block
    for pid, tname, ax, ay, az in CORE_PLACEMENTS:
        g, sx, sy, sz = built[tname]
        for (lx, ly, lz), (bname, _) in g.items():
            if bname == "minecraft:water" or ly == 0:
                continue
            wx, wz = ax + lx, az + lz
            px, pz = mid + wx * scale, mid + wz * scale
            short = bname.split(":")[1]
            col = BLOCK_COLORS.get(short, (130, 88, 180))
            draw.rectangle([px - 3, pz - 3, px + 3, pz + 3], fill=col)
        draw.text((mid + ax * scale + 2, mid + az * scale - 10), pid, fill=(255, 242, 200))

    draw.text((16, 12), "Deep Sea Sunken City Master Blueprint (r=38 | West Trench | Main Channel | East Boss Arena r=13)", fill=(238, 222, 255))
    draw.text((mid - 30 * scale - 24, mid - 12), "TRENCH", fill=(180, 248, 255))
    draw.text((mid + 24 * scale - 32, mid - 6), "BOSS ARENA", fill=(255, 185, 255))
    img.save(PREVIEW_DIR / "deep_sea_city_map.png")


def render_iso_voxels(blocks: dict[tuple[int, int, int], str], title: str, size=(640, 420), zoom=6.2, cx_off=0, cy_off=20) -> Image.Image:
    w, h = size
    img = Image.new("RGB", (w, h), (16, 14, 30))
    draw = ImageDraw.Draw(img)
    if not blocks:
        return img
    xs = [p[0] for p in blocks]
    ys = [p[1] for p in blocks]
    zs = [p[2] for p in blocks]
    mx = (min(xs) + max(xs)) * 0.5
    my = (min(ys) + max(ys)) * 0.5
    mz = (min(zs) + max(zs)) * 0.5

    # Isometric sort back-to-front
    order = sorted(blocks.items(), key=lambda kv: (kv[0][0] + kv[0][2], kv[0][1]))
    cx, cy = w * 0.5 + cx_off, h * 0.56 + cy_off
    dx = zoom * 0.866
    dy = zoom * 0.5
    dz = zoom * 0.96

    for (x, y, z), short in order:
        if (x + 1, y, z) in blocks and (x, y + 1, z) in blocks and (x, y, z + 1) in blocks:
            continue
        base = BLOCK_COLORS.get(short, (120, 76, 168))
        rx, ry, rz = x - mx, y - my, z - mz
        px = cx + (rx - rz) * dx
        py = cy + (rx + rz) * dy - ry * dz
        top = [(px, py - dz), (px + dx, py - dz + dy), (px, py - dz + 2 * dy), (px - dx, py - dz + dy)]
        left = [(px - dx, py - dz + dy), (px, py - dz + 2 * dy), (px, py + 2 * dy), (px - dx, py + dy)]
        right = [(px + dx, py - dz + dy), (px, py - dz + 2 * dy), (px, py + 2 * dy), (px + dx, py + dy)]
        c_top = tuple(min(255, int(c * 1.15)) for c in base)
        c_left = tuple(min(255, int(c * 0.78)) for c in base)
        c_right = tuple(min(255, int(c * 0.94)) for c in base)
        draw.polygon(left, fill=c_left)
        draw.polygon(right, fill=c_right)
        draw.polygon(top, fill=c_top)

    draw.rectangle([8, 8, min(w - 8, len(title) * 7 + 20), 28], fill=(12, 10, 22))
    draw.text((14, 12), title, fill=(242, 226, 255))
    return img


def render_3d_preview(built: dict[str, tuple[dict, int, int, int]]) -> None:
    # Full assembled core city + close-ups of hero buildings
    assembled: dict[tuple[int, int, int], str] = {}
    for _, tname, ax, ay, az in CORE_PLACEMENTS:
        g, _, _, _ = built[tname]
        for (lx, ly, lz), (bname, _) in g.items():
            if bname != "minecraft:water":
                assembled[(ax + lx, ay + ly, az + lz)] = bname.split(":")[1]

    sheet = Image.new("RGB", (1300, 860), (12, 10, 22))
    sheet.paste(render_iso_voxels(assembled, "Full Sunken City (10 Core Placements, r=38)", (640, 420), zoom=6.2), (6, 6))
    for i, (label, tname, zm) in enumerate([
        ("Sunken Palace North (23x20x17)", "sunken_palace_north", 11.2),
        ("Tidal Observatory South (21x20x17)", "tidal_observatory_south", 11.5),
        ("Grand Cathedral Nave — Outer Expansion (25x21x21)", "grand_cathedral_nave", 10.2),
    ]):
        g, _, _, _ = built[tname]
        vox = {pos: bn.split(":")[1] for pos, (bn, _) in g.items() if bn != "minecraft:water"}
        px = 654 if i == 0 else 6 if i == 1 else 654
        py = 6 if i == 0 else 434
        sheet.paste(render_iso_voxels(vox, label, (640, 420), zoom=zm), (px, py))
    sheet.save(PREVIEW_DIR / "deep_sea_city_3d_preview.png")


def main() -> None:
    textures = generate_textures()
    generate_models()
    built: dict[str, tuple[dict, int, int, int]] = {}
    for name, builder in TEMPLATES.items():
        g, sx, sy, sz = builder()
        built[name] = (g, sx, sy, sz)
        write_structure_nbt(STRUCT_DIR / f"{name}.nbt", g, sx, sy, sz)
        non_water = sum(1 for bn, _ in g.values() if bn != "minecraft:water")
        print(f"Wrote {name}.nbt ({sx}x{sy}x{sz}, {non_water} structural blocks)")

    audit_core_placements(built)
    print("Audit PASSED: All 10 core placements stay inside r=38, clear trench, submarine channel & boss arena!")

    render_blocks_preview(textures)
    render_city_map(built)
    render_3d_preview(built)
    print(f"Wrote previews to {PREVIEW_DIR}")


if __name__ == "__main__":
    main()
