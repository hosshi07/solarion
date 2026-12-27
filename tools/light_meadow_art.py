#!/usr/bin/env python3
"""Generate sculpted 3D models, dot-art textures, blockstates, item icons, and 3 preview sheets
for Light Meadow plants & items:
  - light_bloom (mature / immature — keeps existing registry ID)
  - healing_bellflower (mature / immature)
  - rainbow_berry_bush (mature / immature)
  - butterfly_grass (mature / immature)
  - starlight_lantern (standing / hanging)
  - 2D icons: flower_nectar, nectar_vial, starlight_pollen, rainbow_berry, rainbow_berry_jam

Does NOT touch Flower Guardian, Petal Vault, Butterfly Wand, Red Flower Blade, or existing NPCs/bosses.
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
TEX_ITEM = ASSETS / "textures/item"
BS_DIR = ASSETS / "blockstates"
MOD_BLK = ASSETS / "models/block"
MOD_ITEM = ASSETS / "models/item"

PREV_BUILD = ROOT / "build/light_meadow_previews"
PREV_ART = Path(r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc\light_meadow_previews")

for d in (TEX_BLK, TEX_ITEM, BS_DIR, MOD_BLK, MOD_ITEM, PREV_BUILD, PREV_ART):
    d.mkdir(parents=True, exist_ok=True)


def clamp(v: float, lo: float = 0.0, hi: float = 255.0) -> int:
    return int(max(lo, min(hi, round(v))))


def lerp_rgb(a: tuple[int, int, int], b: tuple[int, int, int], t: float) -> tuple[int, int, int]:
    t = max(0.0, min(1.0, t))
    return (
        clamp(a[0] + (b[0] - a[0]) * t),
        clamp(a[1] + (b[1] - a[1]) * t),
        clamp(a[2] + (b[2] - a[2]) * t),
    )


def rgba(c: tuple[int, int, int], a: int = 255) -> tuple[int, int, int, int]:
    return (c[0], c[1], c[2], clamp(a))


def load_font(size: int) -> ImageFont.ImageFont:
    for fp in (
        "C:/Windows/Fonts/meiryo.ttc",
        "C:/Windows/Fonts/YuGothM.ttc",
        "C:/Windows/Fonts/msgothic.ttc",
        "C:/Windows/Fonts/arial.ttf",
    ):
        if Path(fp).exists():
            try:
                return ImageFont.truetype(fp, size)
            except OSError:
                pass
    return ImageFont.load_default()


def write_json(path: Path, obj: Any) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def noise2d(x: float, y: float, seed: int = 0) -> float:
    return (
        math.sin(x * 0.85 + y * 0.45 + seed * 1.7) * 0.45
        + math.cos(x * 0.42 - y * 0.91 + seed * 2.1) * 0.35
        + math.sin((x + y) * 1.15 + seed * 0.6) * 0.20
    ) * 0.5 + 0.5


# Dot-art material swatches
def make_swatch(name: str, c_dark: tuple[int, int, int], c_mid: tuple[int, int, int], c_hi: tuple[int, int, int], seed: int, alpha: int = 255) -> Image.Image:
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            n = noise2d(x, y, seed)
            edge = x in (0, 15) or y in (0, 15)
            if edge:
                c = lerp_rgb(c_dark, c_mid, 0.3)
            elif y == 1 or x == 1:
                c = lerp_rgb(c_mid, c_hi, 0.65)
            else:
                c = lerp_rgb(c_dark, c_hi, 0.22 + n * 0.72)
            im.putpixel((x, y), rgba(c, alpha))
    im.save(TEX_BLK / f"{name}.png")
    return im


def make_textures() -> dict[str, Image.Image]:
    tex: dict[str, Image.Image] = {}
    tex["stem"] = make_swatch("meadow_stem", (24, 72, 46), (48, 128, 72), (104, 186, 98), 1)
    tex["leaf"] = make_swatch("meadow_leaf", (30, 88, 48), (64, 150, 78), (132, 212, 108), 2)
    tex["bush_wood"] = make_swatch("meadow_wood", (58, 36, 26), (92, 60, 42), (128, 88, 60), 3)
    tex["sky_petal"] = make_swatch("meadow_sky_petal", (58, 148, 224), (118, 212, 250), (222, 248, 255), 4)
    tex["sky_bud"] = make_swatch("meadow_sky_bud", (68, 122, 188), (108, 174, 228), (176, 224, 248), 5)
    tex["star_core"] = make_swatch("meadow_star_core", (242, 158, 36), (255, 224, 96), (255, 252, 228), 6)
    tex["bell_white"] = make_swatch("meadow_bell_white", (186, 178, 198), (238, 232, 244), (255, 252, 255), 7)
    tex["bell_pink"] = make_swatch("meadow_bell_pink", (196, 118, 148), (244, 174, 202), (255, 222, 236), 8)
    tex["nectar_gold"] = make_swatch("meadow_nectar_gold", (214, 152, 34), (252, 208, 84), (255, 246, 178), 9)
    tex["grass_violet"] = make_swatch("meadow_grass_violet", (54, 42, 124), (96, 78, 188), (156, 134, 232), 10)
    tex["grass_plume"] = make_swatch("meadow_grass_plume", (92, 74, 178), (144, 124, 242), (222, 210, 255), 11)
    tex["bronze"] = make_swatch("meadow_bronze", (78, 56, 36), (138, 102, 58), (218, 178, 96), 12)
    tex["glass"] = make_swatch("meadow_lantern_glass", (128, 198, 232), (188, 232, 252), (242, 252, 255), 13, alpha=52)
    # 5 rainbow berry swatches
    tex["berry_ruby"] = make_swatch("meadow_berry_ruby", (142, 20, 48), (224, 48, 82), (255, 142, 162), 14)
    tex["berry_gold"] = make_swatch("meadow_berry_gold", (184, 112, 16), (252, 192, 42), (255, 244, 158), 15)
    tex["berry_sky"] = make_swatch("meadow_berry_sky", (28, 102, 196), (72, 184, 252), (192, 242, 255), 16)
    tex["berry_lilac"] = make_swatch("meadow_berry_lilac", (112, 42, 168), (178, 98, 236), (234, 196, 255), 17)
    tex["berry_mint"] = make_swatch("meadow_berry_mint", (26, 138, 108), (72, 224, 178), (192, 255, 234), 18)

    # Also crisp dot-art starlight flower sprite for item/fallback? Keep existing light_bloom.png untouched if we want,
    # Wait: let's check light_bloom.json item model uses 3D model so existing light_bloom.png stays intact!
    return tex


# ---------------------------------------------------------------------------
# Multi-element 3D JSON Block Model Helpers
# ---------------------------------------------------------------------------
def box(a: list[float], b: list[float], key: str, rot: dict[str, Any] | None = None, glow: int = 0) -> dict[str, Any]:
    e: dict[str, Any] = {
        "from": a, "to": b,
        "faces": {f: {"texture": f"#{key}"} for f in ("up", "down", "north", "south", "east", "west")},
    }
    if rot:
        e["rotation"] = rot
    if glow > 0:
        e["forge_data"] = {"block_light": glow, "sky_light": glow}
    return e


def rot(orig: list[float], axis: str, angle: float) -> dict[str, Any]:
    return {"origin": orig, "axis": axis, "angle": angle}


def save_block_model(name: str, tex_keys: dict[str, str], elements: list[dict[str, Any]], render_type: str = "minecraft:cutout") -> dict[str, Any]:
    m = {
        "parent": "minecraft:block/block",
        "render_type": render_type,
        "textures": {**{k: f"solarion:block/{v}" for k, v in tex_keys.items()}, "particle": f"#{next(iter(tex_keys))}"},
        "elements": elements,
    }
    write_json(MOD_BLK / f"{name}.json", m)
    return m


def make_plants() -> dict[str, dict[str, Any]]:
    models: dict[str, dict[str, Any]] = {}

    # 1. light_bloom (星灯花) — keeps registry ID, upgrades to mature/immature 3D models
    lb_tkeys = {"stem": "meadow_stem", "leaf": "meadow_leaf", "petal": "meadow_sky_petal", "bud": "meadow_sky_bud", "core": "meadow_star_core"}
    lb_base = [
        box([7.3, 0.0, 7.3], [8.7, 9.5, 8.7], "stem"),
        box([3.2, 1.4, 7.0], [7.6, 2.5, 9.0], "leaf", rot([7.6, 2.0, 8.0], "z", -22.5)),
        box([8.4, 1.4, 7.0], [12.8, 2.5, 9.0], "leaf", rot([8.4, 2.0, 8.0], "z", 22.5)),
        box([7.0, 1.8, 3.2], [9.0, 2.9, 7.6], "leaf", rot([8.0, 2.4, 7.6], "x", 22.5)),
        box([7.0, 1.8, 8.4], [9.0, 2.9, 12.8], "leaf", rot([8.0, 2.4, 8.4], "x", -22.5)),
    ]
    lb_mature = lb_base + [
        # Layered glowing starlight flower cup
        box([5.6, 9.2, 5.6], [10.4, 11.2, 10.4], "petal"),
        box([2.2, 10.6, 5.8], [6.2, 12.0, 10.2], "petal", rot([6.2, 10.8, 8.0], "z", -22.5)),
        box([9.8, 10.6, 5.8], [13.8, 12.0, 10.2], "petal", rot([9.8, 10.8, 8.0], "z", 22.5)),
        box([5.8, 10.6, 2.2], [10.2, 12.0, 6.2], "petal", rot([8.0, 10.8, 6.2], "x", 22.5)),
        box([5.8, 10.6, 9.8], [10.2, 12.0, 13.8], "petal", rot([8.0, 10.8, 9.8], "x", -22.5)),
        # Bright golden-white glowing starlight center!
        box([6.2, 11.0, 6.2], [9.8, 14.2, 9.8], "core", glow=14),
        box([7.0, 14.0, 7.0], [9.0, 15.6, 9.0], "core", glow=15),
    ]
    lb_immature = lb_base + [
        # Harvested closed pale-blue buds w/ subtle soft glow
        box([6.2, 9.0, 6.2], [9.8, 12.0, 9.8], "bud"),
        box([6.8, 11.8, 6.8], [9.2, 13.4, 9.2], "bud"),
        box([7.2, 10.2, 7.2], [8.8, 11.8, 8.8], "core", glow=6),
    ]
    models["light_bloom_mature"] = save_block_model("light_bloom_mature", lb_tkeys, lb_mature)
    models["light_bloom_immature"] = save_block_model("light_bloom_immature", lb_tkeys, lb_immature)
    write_json(BS_DIR / "light_bloom.json", {"variants": {
        "mature=true": {"model": "solarion:block/light_bloom_mature"},
        "mature=false": {"model": "solarion:block/light_bloom_immature"},
    }})
    write_json(MOD_ITEM / "light_bloom.json", {"parent": "solarion:block/light_bloom_mature"})

    # 2. healing_bellflower (癒しの鈴花 — white & pale-pink drooping bell blossoms!)
    hb_tkeys = {"stem": "meadow_stem", "leaf": "meadow_leaf", "white": "meadow_bell_white", "pink": "meadow_bell_pink", "nectar": "meadow_nectar_gold"}
    hb_base = [
        # Base foliage & gracefully arched twin stems
        box([3.0, 0.8, 6.8], [7.8, 1.8, 9.2], "leaf", rot([7.8, 1.2, 8.0], "z", -22.5)),
        box([8.2, 0.8, 6.8], [13.0, 1.8, 9.2], "leaf", rot([8.2, 1.2, 8.0], "z", 22.5)),
        box([6.8, 0.8, 3.0], [9.2, 1.8, 7.8], "leaf", rot([8.0, 1.2, 7.8], "x", 22.5)),
        box([7.3, 0.0, 7.3], [8.7, 13.5, 8.7], "stem"),
        box([4.2, 11.8, 7.4], [8.4, 13.0, 8.6], "stem", rot([8.0, 12.4, 8.0], "z", 22.5)),
        box([7.6, 13.2, 7.4], [12.0, 14.4, 8.6], "stem", rot([8.0, 13.8, 8.0], "z", -22.5)),
        box([7.4, 10.6, 3.8], [8.6, 11.8, 8.0], "stem", rot([8.0, 11.2, 8.0], "x", -22.5)),
    ]
    hb_mature = hb_base + [
        # 3 drooping sculpted white & pale-pink bell blossoms + golden nectar stamens
        box([2.2, 9.2, 6.0], [6.2, 12.6, 10.0], "white"),
        box([1.8, 8.0, 5.6], [6.6, 9.6, 10.4], "pink"),
        box([3.4, 6.8, 7.2], [5.0, 8.4, 8.8], "nectar", glow=8),

        box([10.0, 10.4, 6.0], [14.0, 13.8, 10.0], "pink"),
        box([9.6, 9.2, 5.6], [14.4, 10.8, 10.4], "white"),
        box([11.2, 8.0, 7.2], [12.8, 9.6, 8.8], "nectar", glow=8),

        box([6.0, 7.8, 2.0], [10.0, 11.2, 6.0], "white"),
        box([5.6, 6.6, 1.6], [10.4, 8.2, 6.4], "pink"),
        box([7.2, 5.4, 3.2], [8.8, 7.0, 4.8], "nectar", glow=8),
    ]
    hb_immature = hb_base + [
        # Tiny closed pale-pink buds (clearly unripe!)
        box([3.4, 10.8, 7.2], [5.2, 12.8, 9.0], "pink"),
        box([10.8, 11.8, 7.2], [12.6, 13.8, 9.0], "pink"),
        box([7.2, 9.4, 3.2], [9.0, 11.4, 5.0], "white"),
    ]
    models["healing_bellflower_mature"] = save_block_model("healing_bellflower_mature", hb_tkeys, hb_mature)
    models["healing_bellflower_immature"] = save_block_model("healing_bellflower_immature", hb_tkeys, hb_immature)
    write_json(BS_DIR / "healing_bellflower.json", {"variants": {
        "mature=true": {"model": "solarion:block/healing_bellflower_mature"},
        "mature=false": {"model": "solarion:block/healing_bellflower_immature"},
    }})
    write_json(MOD_ITEM / "healing_bellflower.json", {"parent": "solarion:block/healing_bellflower_mature"})

    # 3. rainbow_berry_bush (虹実の低木 — lush shrub studded with protruding multicolored 3D berries!)
    rb_tkeys = {
        "wood": "meadow_wood", "leaf": "meadow_leaf",
        "ruby": "meadow_berry_ruby", "gold": "meadow_berry_gold",
        "sky": "meadow_berry_sky", "lilac": "meadow_berry_lilac", "mint": "meadow_berry_mint",
        "bud": "meadow_bell_white",
    }
    rb_base = [
        # Woody forked base stems
        box([6.8, 0.0, 6.8], [9.2, 5.0, 9.2], "wood"),
        box([4.2, 3.2, 4.6], [6.4, 7.2, 6.8], "wood"),
        box([9.6, 3.2, 9.2], [11.8, 7.2, 11.4], "wood"),
        # Layered lush shrub crown
        box([2.0, 3.6, 2.0], [14.0, 10.6, 14.0], "leaf"),
        box([3.2, 10.0, 3.2], [12.8, 13.8, 12.8], "leaf"),
        box([4.8, 13.2, 4.8], [11.2, 15.2, 11.2], "leaf"),
        box([1.0, 5.4, 5.2], [3.2, 9.2, 10.8], "leaf"),
        box([12.8, 5.4, 5.2], [15.0, 9.2, 10.8], "leaf"),
    ]
    berries = [
        # North, South, East, West, Top protruding multicolored 3D berries!
        ([3.8, 7.2, 0.8], [5.8, 9.2, 2.6], "ruby"),
        ([10.0, 5.4, 0.8], [12.0, 7.4, 2.6], "gold"),
        ([6.8, 10.6, 2.0], [8.8, 12.6, 3.8], "sky"),
        ([3.4, 5.4, 13.4], [5.4, 7.4, 15.2], "lilac"),
        ([9.8, 7.8, 13.4], [11.8, 9.8, 15.2], "mint"),
        ([6.2, 11.2, 12.2], [8.2, 13.2, 14.0], "ruby"),
        ([0.2, 6.6, 7.2], [2.0, 8.6, 9.2], "gold"),
        ([14.0, 6.6, 7.2], [15.8, 8.6, 9.2], "sky"),
        ([4.0, 12.8, 6.2], [6.0, 14.8, 8.2], "mint"),
        ([10.2, 12.2, 8.0], [12.2, 14.2, 10.0], "lilac"),
        ([7.2, 14.8, 6.8], [9.2, 16.6, 8.8], "gold"),
    ]
    rb_mature = rb_base + [box(a, b, k) for a, b, k in berries]
    rb_immature = rb_base + [
        # Small unripe pale-white blossom buds
        box([4.2, 7.6, 1.4], [5.4, 8.8, 2.4], "bud"),
        box([10.2, 8.2, 13.6], [11.4, 9.4, 14.6], "bud"),
        box([7.4, 14.8, 7.4], [8.6, 15.9, 8.6], "bud"),
    ]
    models["rainbow_berry_bush_mature"] = save_block_model("rainbow_berry_bush_mature", rb_tkeys, rb_mature)
    models["rainbow_berry_bush_immature"] = save_block_model("rainbow_berry_bush_immature", rb_tkeys, rb_immature)
    write_json(BS_DIR / "rainbow_berry_bush.json", {"variants": {
        "mature=true": {"model": "solarion:block/rainbow_berry_bush_mature"},
        "mature=false": {"model": "solarion:block/rainbow_berry_bush_immature"},
    }})
    write_json(MOD_ITEM / "rainbow_berry_bush.json", {"parent": "solarion:block/rainbow_berry_bush_mature"})

    # 4. butterfly_grass (蝶寄せ草 — tall multi-angled blue-violet grass blades w/ periwinkle nectar plumes!)
    bg_tkeys = {"grass": "meadow_grass_violet", "plume": "meadow_grass_plume", "leaf": "meadow_leaf"}
    bg_blades_short = [
        # Emerald base collar + fanned blue-violet grass blades
        box([5.5, 0.0, 5.5], [10.5, 2.2, 10.5], "leaf"),
        box([4.0, 0.0, 7.4], [5.6, 12.2, 8.8], "grass", rot([4.8, 0.0, 8.0], "z", -22.5)),
        box([10.4, 0.0, 7.4], [12.0, 12.2, 8.8], "grass", rot([11.2, 0.0, 8.0], "z", 22.5)),
        box([7.4, 0.0, 4.0], [8.8, 13.0, 5.6], "grass", rot([8.0, 0.0, 4.8], "x", -22.5)),
        box([7.4, 0.0, 10.4], [8.8, 13.0, 12.0], "grass", rot([8.0, 0.0, 11.2], "x", 22.5)),
        box([7.1, 0.0, 7.1], [8.9, 14.5, 8.9], "grass"),
    ]
    bg_mature = [
        box([5.5, 0.0, 5.5], [10.5, 2.4, 10.5], "leaf"),
        # Tall swaying fanned blades + plumes attached directly to each blade's rotated pivot!
        box([3.2, 0.0, 7.2], [4.9, 19.5, 8.8], "grass", rot([4.0, 0.0, 8.0], "z", -22.5)),
        box([2.8, 17.8, 6.8], [5.3, 22.8, 9.2], "plume", rot([4.0, 0.0, 8.0], "z", -22.5), glow=6),

        box([11.1, 0.0, 7.2], [12.8, 19.5, 8.8], "grass", rot([12.0, 0.0, 8.0], "z", 22.5)),
        box([10.7, 17.8, 6.8], [13.2, 22.8, 9.2], "plume", rot([12.0, 0.0, 8.0], "z", 22.5), glow=6),

        box([7.2, 0.0, 3.2], [8.8, 20.5, 4.9], "grass", rot([8.0, 0.0, 4.0], "x", -22.5)),
        box([6.8, 18.8, 2.8], [9.2, 23.6, 5.3], "plume", rot([8.0, 0.0, 4.0], "x", -22.5), glow=6),

        box([7.2, 0.0, 11.1], [8.8, 20.5, 12.8], "grass", rot([8.0, 0.0, 12.0], "x", 22.5)),
        box([6.8, 18.8, 10.7], [9.2, 23.6, 13.2], "plume", rot([8.0, 0.0, 12.0], "x", 22.5), glow=6),

        box([6.8, 0.0, 6.8], [9.2, 21.8, 9.2], "grass"),
        box([6.2, 20.6, 6.2], [9.8, 25.0, 9.8], "plume", glow=8),
    ]
    models["butterfly_grass_mature"] = save_block_model("butterfly_grass_mature", bg_tkeys, bg_mature)
    models["butterfly_grass_immature"] = save_block_model("butterfly_grass_immature", bg_tkeys, bg_blades_short)
    write_json(BS_DIR / "butterfly_grass.json", {"variants": {
        "mature=true": {"model": "solarion:block/butterfly_grass_mature"},
        "mature=false": {"model": "solarion:block/butterfly_grass_immature"},
    }})
    write_json(MOD_ITEM / "butterfly_grass.json", {"parent": "solarion:block/butterfly_grass_mature"})

    return models


def make_lantern() -> dict[str, dict[str, Any]]:
    tkeys = {"bronze": "meadow_bronze", "glass": "meadow_lantern_glass", "core": "meadow_star_core", "petal": "meadow_sky_petal"}
    base_elems = [
        # Heavy bronze base plate
        box([4.0, 0.0, 4.0], [12.0, 1.8, 12.0], "bronze"),
        box([4.8, 1.8, 4.8], [11.2, 2.6, 11.2], "bronze"),
        # 4 corner filigree ribs
        box([4.4, 2.4, 4.4], [5.4, 10.6, 5.4], "bronze"),
        box([10.6, 2.4, 4.4], [11.6, 10.6, 5.4], "bronze"),
        box([4.4, 2.4, 10.6], [5.4, 10.6, 11.6], "bronze"),
        box([10.6, 2.4, 10.6], [11.6, 10.6, 11.6], "bronze"),
        # Translucent pale-sky glass chamber
        box([5.0, 2.6, 5.0], [11.0, 10.2, 11.0], "glass"),
        # Glowing golden-white starlight core suspended inside!
        box([6.6, 4.4, 6.6], [9.4, 8.6, 9.4], "core", glow=15),
        box([7.3, 3.8, 7.3], [8.7, 9.2, 8.7], "core", glow=15),
        # Layered domed roof & floral finial
        box([3.6, 10.2, 3.6], [12.4, 11.8, 12.4], "bronze"),
        box([5.0, 11.8, 5.0], [11.0, 13.0, 11.0], "bronze"),
        box([6.6, 13.0, 6.6], [9.4, 14.0, 9.4], "petal"),
        box([7.2, 14.0, 7.2], [8.8, 15.2, 8.8], "bronze"),
    ]
    hanging_elems = base_elems + [
        box([7.3, 15.0, 7.3], [8.7, 16.0, 8.7], "bronze"),
    ]
    standing = save_block_model("starlight_lantern", tkeys, base_elems, render_type="minecraft:translucent")
    hanging = save_block_model("starlight_lantern_hanging", tkeys, hanging_elems, render_type="minecraft:translucent")
    write_json(BS_DIR / "starlight_lantern.json", {"variants": {
        "hanging=false": {"model": "solarion:block/starlight_lantern"},
        "hanging=true": {"model": "solarion:block/starlight_lantern_hanging"},
    }})
    # Item model with crisp tuned 1P/3P/GUI/ground display transforms
    item_m = {
        "parent": "solarion:block/starlight_lantern",
        "display": {
            "gui": {"rotation": [22, 42, 0], "translation": [0, 0.5, 0], "scale": [0.78, 0.78, 0.78]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 3.0, 0], "scale": [0.55, 0.55, 0.55]},
            "firstperson_righthand": {"rotation": [0, 38, 0], "translation": [1.5, 2.5, -1.5], "scale": [0.55, 0.55, 0.55]},
            "thirdperson_righthand": {"rotation": [12, 45, 0], "translation": [0, 2.5, 1.0], "scale": [0.58, 0.58, 0.58]},
            "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.72, 0.72, 0.72]},
        },
    }
    write_json(MOD_ITEM / "starlight_lantern.json", item_m)
    return {"standing": standing, "hanging": hanging}


# ---------------------------------------------------------------------------
# 5 Rich 32x32 2D Item Icons
# ---------------------------------------------------------------------------
def make_items() -> dict[str, Image.Image]:
    icons: dict[str, Image.Image] = {}

    def save_icon(name: str, im: Image.Image) -> None:
        im.save(TEX_ITEM / f"{name}.png")
        write_json(MOD_ITEM / f"{name}.json", {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": f"solarion:item/{name}"},
        })
        icons[name] = im

    # 1. flower_nectar (花蜜 — glowing amber-pink droplet w/ petal highlight)
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.polygon([(16, 4), (24, 15), (25, 22), (20, 28), (12, 28), (7, 22), (8, 15)], fill=rgba((246, 178, 56)), outline=rgba((112, 58, 22)))
    d.polygon([(16, 7), (21, 16), (20, 25), (13, 25), (10, 17)], fill=rgba((255, 218, 96)))
    d.polygon([(13, 14), (16, 9), (16, 20), (12, 20)], fill=rgba((255, 246, 198)))
    # Tiny pink bell petal glint
    d.ellipse((19, 17, 23, 22), fill=rgba((255, 192, 214)))
    d.point((12, 16), fill=(255, 255, 255, 255))
    save_icon("flower_nectar", im)

    # 2. nectar_vial (花蜜の小瓶 — glass bottle filled w/ warm peach-gold healing nectar)
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.rectangle((12, 3, 19, 7), fill=rgba((158, 112, 68)), outline=rgba((72, 46, 28)))
    d.rectangle((11, 7, 20, 10), fill=rgba((214, 232, 248)), outline=rgba((96, 128, 156)))
    d.ellipse((6, 11, 25, 29), fill=rgba((224, 238, 252)), outline=rgba((96, 124, 152)), width=2)
    # Warm golden-pink healing nectar inside
    for y in range(16, 28):
        for x in range(8, 24):
            if math.hypot(x - 15.5, y - 20) <= 8.0:
                t = (28 - y) / 12.0
                c = lerp_rgb((246, 156, 86), (255, 224, 156), t)
                if y == 16:
                    c = (255, 198, 220)
                im.putpixel((x, y), rgba(c))
    # Tiny white cross glint on label / ribbon
    d.rectangle((10, 13, 11, 18), fill=(255, 255, 255, 230))
    d.rectangle((14, 19, 17, 24), fill=rgba((255, 248, 226)))
    d.rectangle((13, 21, 18, 22), fill=rgba((255, 248, 226)))
    save_icon("nectar_vial", im)

    # 3. starlight_pollen (星灯花粉 — luminous golden-white & sky-blue twinkling pollen pouch/cluster)
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.ellipse((6, 12, 25, 26), fill=rgba((246, 198, 66), 190))
    for cx, cy, col, r in [
        (16, 19, (255, 232, 112), 5), (11, 21, (148, 224, 255), 3),
        (21, 20, (255, 246, 186), 3), (16, 12, (255, 252, 222), 2),
        (9, 14, (132, 218, 255), 2), (23, 13, (255, 224, 108), 2),
    ]:
        d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=rgba(col), outline=rgba((148, 108, 36)))
    # Sparkle crosses
    for sx, sy in ((16, 7), (25, 8), (6, 9)):
        d.line((sx - 2, sy, sx + 2, sy), fill=(255, 255, 240, 255), width=1)
        d.line((sx, sy - 2, sx, sy + 2), fill=(255, 255, 240, 255), width=1)
    save_icon("starlight_pollen", im)

    # 4. rainbow_berry (虹実 — cluster of 5 juicy multicolored berries on leafy sprig)
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.polygon([(7, 8), (15, 4), (17, 10), (10, 12)], fill=rgba((78, 178, 86)), outline=rgba((28, 78, 44)))
    d.polygon([(16, 8), (25, 5), (23, 12), (17, 12)], fill=rgba((62, 156, 78)), outline=rgba((28, 78, 44)))
    for bx, by, base_c, hi_c, dk_c in [
        (10, 16, (232, 56, 88), (255, 168, 184), (124, 22, 42)),
        (21, 16, (72, 188, 252), (196, 244, 255), (28, 88, 162)),
        (16, 22, (252, 198, 46), (255, 246, 172), (168, 102, 18)),
        (11, 24, (186, 98, 238), (236, 200, 255), (96, 38, 148)),
        (22, 23, (72, 224, 176), (198, 255, 236), (24, 124, 96)),
    ]:
        d.ellipse((bx - 5, by - 5, bx + 5, by + 5), fill=rgba(base_c), outline=rgba(dk_c))
        d.ellipse((bx - 3, by - 3, bx - 1, by - 1), fill=rgba(hi_c))
    save_icon("rainbow_berry", im)

    # 5. rainbow_berry_jam (虹実ジャム — round glass jar layered w/ shimmering rainbow jam & checkered cloth lid)
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.rounded_rectangle((6, 10, 25, 29), radius=5, fill=rgba((224, 238, 252)), outline=rgba((96, 118, 148)), width=2)
    # Layered rainbow jam fill
    jam_rows = [
        (13, (234, 62, 96)), (15, (252, 146, 66)), (17, (252, 208, 64)),
        (19, (92, 224, 178)), (21, (82, 178, 248)), (23, (172, 98, 232)), (25, (148, 52, 152)),
    ]
    for jy, jc in jam_rows:
        d.rectangle((8, jy, 23, jy + 2), fill=rgba(jc))
    # Specular glass strip
    d.line((9, 13, 9, 25), fill=(255, 255, 255, 205), width=2)
    # Cute pink/cream cloth jar lid + golden ribbon tie
    d.rounded_rectangle((8, 4, 23, 10), radius=2, fill=rgba((252, 224, 232)), outline=rgba((186, 112, 138)))
    for lx in (10, 14, 18):
        d.rectangle((lx, 5, lx + 2, 8), fill=rgba((244, 168, 192)))
    d.rectangle((8, 9, 23, 11), fill=rgba((248, 202, 72)), outline=rgba((158, 104, 26)))
    save_icon("rainbow_berry_jam", im)

    return icons


# ---------------------------------------------------------------------------
# UV-Textured 3D Software Renderer for Real JSON Block/Item Models
# ---------------------------------------------------------------------------
def rot_axis(p: tuple[float, float, float], piv: tuple[float, float, float], axis: str, deg: float) -> tuple[float, float, float]:
    if abs(deg) < 1e-6:
        return p
    a = math.radians(deg)
    ca, sa = math.cos(a), math.sin(a)
    x, y, z = p[0] - piv[0], p[1] - piv[1], p[2] - piv[2]
    if axis == "x":
        return (x + piv[0], y * ca - z * sa + piv[1], y * sa + z * ca + piv[2])
    if axis == "y":
        return (x * ca + z * sa + piv[0], y + piv[1], -x * sa + z * ca + piv[2])
    return (x * ca - y * sa + piv[0], x * sa + y * ca + piv[1], z + piv[2])


def model_to_quads(model: dict[str, Any], tex_map: dict[str, Image.Image], shift: tuple[float, float, float] = (0.0, 0.0, 0.0)) -> list[tuple[list[tuple[float, float, float]], Image.Image, bool]]:
    quads = []
    for e in model["elements"]:
        x0, y0, z0 = e["from"]
        x1, y1, z1 = e["to"]
        r = e.get("rotation")
        glow = bool(e.get("forge_data", {}).get("block_light", 0) >= 8)

        def xf(pt: tuple[float, float, float]) -> tuple[float, float, float]:
            if r:
                pt = rot_axis(pt, tuple(r["origin"]), r["axis"], float(r["angle"]))
            return (pt[0] - 8.0 + shift[0], -(pt[1] - 8.0) + shift[1], pt[2] - 8.0 + shift[2])

        fdefs = [
            ("north", [(x0, y1, z0), (x1, y1, z0), (x1, y0, z0), (x0, y0, z0)]),
            ("south", [(x1, y1, z1), (x0, y1, z1), (x0, y0, z1), (x1, y0, z1)]),
            ("west",  [(x0, y1, z1), (x0, y1, z0), (x0, y0, z0), (x0, y0, z1)]),
            ("east",  [(x1, y1, z0), (x1, y1, z1), (x1, y0, z1), (x1, y0, z0)]),
            ("up",    [(x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0)]),
            ("down",  [(x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1)]),
        ]
        for fname, pts in fdefs:
            if fname not in e["faces"]:
                continue
            tref = e["faces"][fname]["texture"].lstrip("#")
            tpath = model["textures"][tref].split("/")[-1]
            patch = tex_map[tpath]
            quads.append(([xf(pt) for pt in pts], patch, glow))
    return quads


def render_quads(canvas: Image.Image, quads, cx: float, cy: float, scale: float, yaw_deg: float, pitch_deg: float = 16.0, ambient: float = 0.62) -> None:
    yaw, pitch = math.radians(yaw_deg), math.radians(pitch_deg)
    cyw, syw = math.cos(yaw), math.sin(yaw)
    cp, sp = math.cos(pitch), math.sin(pitch)

    def proj(p):
        x, y, z = p
        xr = x * cyw + z * syw
        zr = -x * syw + z * cyw
        yr = y * cp - zr * sp
        zf = y * sp + zr * cp
        return (cx + xr * scale, cy + yr * scale, zf)

    lx, ly, lz = -0.35, -0.78, -0.52
    ll = math.sqrt(lx * lx + ly * ly + lz * lz)
    lx, ly, lz = lx / ll, ly / ll, lz / ll

    items = []
    for pts3, patch, is_glow in quads:
        pts2 = [proj(p) for p in pts3]
        depth = sum(p[2] for p in pts2) / 4.0
        ax, ay, az = pts3[1][0] - pts3[0][0], pts3[1][1] - pts3[0][1], pts3[1][2] - pts3[0][2]
        bx, by, bz = pts3[2][0] - pts3[0][0], pts3[2][1] - pts3[0][1], pts3[2][2] - pts3[0][2]
        nx, ny, nz = ay * bz - az * by, az * bx - ax * bz, ax * by - ay * bx
        nl = math.sqrt(nx * nx + ny * ny + nz * nz)
        if nl > 1e-6:
            nx, ny, nz = nx / nl, ny / nl, nz / nl
        dot = abs(nx * lx + ny * ly + nz * lz)
        shade = 1.12 if is_glow else (ambient + (1.0 - ambient + 0.1) * dot)
        items.append((depth, pts2, patch, shade, is_glow))

    items.sort(key=lambda t: -t[0])
    d = ImageDraw.Draw(canvas, "RGBA")
    for _, pts2, patch, shade, is_glow in items:
        p0, p1, p2, p3 = pts2
        avg = patch.getpixel((patch.width // 2, patch.height // 2))
        fc = (clamp(avg[0] * shade), clamp(avg[1] * shade), clamp(avg[2] * shade), avg[3])
        ec = (255, 236, 168, 130) if is_glow else (16, 22, 18, 140)
        d.polygon([(p[0], p[1]) for p in pts2], fill=fc, outline=ec)


def draw_butterfly(d: ImageDraw.ImageDraw, x: float, y: float, col: tuple[int, int, int], s: float = 1.0) -> None:
    d.polygon([(x, y), (x - 5 * s, y - 4 * s), (x - 6 * s, y + 1 * s)], fill=rgba(col, 230))
    d.polygon([(x, y), (x + 5 * s, y - 4 * s), (x + 6 * s, y + 1 * s)], fill=rgba(col, 230))
    d.polygon([(x, y), (x - 3 * s, y + 4 * s), (x - 1 * s, y + 1 * s)], fill=rgba(lerp_rgb(col, (255, 255, 255), 0.35), 220))
    d.polygon([(x, y), (x + 3 * s, y + 4 * s), (x + 1 * s, y + 1 * s)], fill=rgba(lerp_rgb(col, (255, 255, 255), 0.35), 220))


def save_preview(img: Image.Image, name: str) -> None:
    for out in (PREV_BUILD, PREV_ART):
        img.save(out / name)


def render_previews(tex_by_name: dict[str, Image.Image], plants: dict[str, Any], lantern: dict[str, Any], icons: dict[str, Image.Image]) -> None:
    tex_map = {f"meadow_{k}" if not k.startswith("meadow_") else k: v for k, v in tex_by_name.items()}
    # Ensure exact file stem lookup
    for p in TEX_BLK.glob("meadow_*.png"):
        tex_map[p.stem] = Image.open(p).convert("RGBA")

    f_title = load_font(22)
    f_sec = load_font(15)
    f_sm = load_font(12)

    # 1. light_meadow_plants_preview.png (All 4 plants: Mature & Immature, Front / Side / Back)
    c1 = Image.new("RGBA", (1420, 880), (18, 24, 22, 255))
    d1 = ImageDraw.Draw(c1)
    d1.rectangle((0, 0, 1420, 56), fill=(26, 38, 32))
    d1.line((0, 56, 1420, 56), fill=(124, 206, 142), width=2)
    d1.text((20, 12), "光の花畑 植物4種 3Dモデル（成熟 / 未成熟 × 正面 / 横 / 背面）", font=f_title, fill=(232, 252, 236))

    plant_rows = [
        ("light_bloom", "星灯花 (light_bloom) — 星灯花粉"),
        ("healing_bellflower", "癒しの鈴花 (healing_bellflower) — 花蜜"),
        ("rainbow_berry_bush", "虹実の低木 (rainbow_berry_bush) — 虹実"),
        ("butterfly_grass", "蝶寄せ草 (butterfly_grass) — 蝶演出・星灯花粉"),
    ]
    for r, (key, title) in enumerate(plant_rows):
        y0 = 72 + r * 200
        d1.rounded_rectangle((20, y0, 1400, y0 + 188), radius=8, fill=(26, 36, 32), outline=(92, 148, 108), width=2)
        d1.text((34, y0 + 8), title, font=f_sec, fill=(232, 252, 224))
        qm = model_to_quads(plants[f"{key}_mature"], tex_map)
        qi = model_to_quads(plants[f"{key}_immature"], tex_map)
        sc = 4.6 if key != "butterfly_grass" else 3.8
        for i, (lbl, yaw) in enumerate([("正面 Front", 10.0), ("横 Side", -86.0), ("背面 Back", 172.0)]):
            mx = 155 + i * 205
            render_quads(c1, qm, mx, y0 + 106, sc, yaw, 16.0)
            d1.text((mx - 34, y0 + 162), f"成熟 {lbl}", font=f_sm, fill=(252, 236, 162))
            ix = 825 + i * 205
            render_quads(c1, qi, ix, y0 + 106, sc, yaw, 16.0)
            d1.text((ix - 38, y0 + 162), f"未成熟 {lbl}", font=f_sm, fill=(162, 198, 178))
        d1.line((700, y0 + 30, 700, y0 + 178), fill=(86, 118, 98), width=2)
    save_preview(c1, "light_meadow_plants_preview.png")

    # 2. light_meadow_items_and_lantern_preview.png
    c2 = Image.new("RGBA", (1420, 680), (18, 22, 28, 255))
    d2 = ImageDraw.Draw(c2)
    d2.rectangle((0, 0, 1420, 56), fill=(26, 32, 42))
    d2.line((0, 56, 1420, 56), fill=(242, 206, 112), width=2)
    d2.text((20, 12), "光の花畑 アイテム & 星灯ランタン（インベントリ / 一人称 / 三人称 / 地面 / 設置後）", font=f_title, fill=(252, 246, 212))

    # Top row: 5 2D item icons + info
    d2.rounded_rectangle((20, 72, 1400, 290), radius=8, fill=(24, 30, 38), outline=(188, 160, 96), width=2)
    d2.text((34, 82), "素材・消耗品 2Dアイコン（32×32）— MP回復なし（HP回復・食料・照明素材のみ）", font=f_sec, fill=(252, 238, 182))
    item_specs = [
        ("flower_nectar", "花蜜", "癒しの鈴花から収穫"),
        ("nectar_vial", "花蜜の小瓶", "HP回復のみ / MP回復なし"),
        ("starlight_pollen", "星灯花粉", "星灯花・蝶寄せ草から収穫"),
        ("rainbow_berry", "虹実", "軽い序盤食料"),
        ("rainbow_berry_jam", "虹実ジャム", "少し良い食料＋微回復"),
    ]
    for i, (k, jp, desc) in enumerate(item_specs):
        ix = 64 + i * 268
        iy = 122
        d2.rounded_rectangle((ix - 4, iy - 4, ix + 100, iy + 100), radius=6, fill=(14, 18, 24), outline=(156, 134, 82), width=2)
        c2.alpha_composite(icons[k].resize((96, 96), Image.Resampling.NEAREST), (ix, iy))
        d2.text((ix + 112, iy + 16), jp, font=f_sec, fill=(252, 244, 212))
        d2.text((ix + 112, iy + 42), k, font=f_sm, fill=(156, 178, 198))
        d2.text((ix + 112, iy + 64), desc, font=f_sm, fill=(214, 224, 188))

    # Bottom row: Starlight Lantern (Inventory, 1P, 3P, Ground, Placed Standing, Placed Hanging)
    d2.rounded_rectangle((20, 308, 1400, 660), radius=8, fill=(24, 30, 38), outline=(188, 160, 96), width=2)
    d2.text((34, 318), "星灯ランタン 3Dモデル（インベントリ / 一人称 / 三人称 / 地面 / 設置[置き] / 設置[吊り]）", font=f_sec, fill=(252, 238, 182))
    ql_stand = model_to_quads(lantern["standing"], tex_map)
    ql_hang = model_to_quads(lantern["hanging"], tex_map)

    # Inventory
    d2.rounded_rectangle((56, 382, 206, 532), radius=8, fill=(38, 44, 52), outline=(232, 196, 108), width=2)
    render_quads(c2, ql_stand, 131, 462, 6.2, 40.0, 22.0)
    d2.text((82, 560), "インベントリ GUI", font=f_sm, fill=(224, 232, 240))

    # 1P mockup
    d2.rectangle((240, 366, 490, 548), fill=(18, 22, 34), outline=(128, 148, 172), width=2)
    d2.rectangle((242, 468, 488, 546), fill=(26, 40, 32))
    d2.line((357, 457, 373, 457), fill=(255, 255, 255, 200))
    d2.line((365, 449, 365, 465), fill=(255, 255, 255, 200))
    render_quads(c2, ql_stand, 434, 492, 5.2, 36.0, 14.0)
    d2.text((315, 560), "一人称 First-Person", font=f_sm, fill=(224, 232, 240))

    # 3P mockup
    d2.rectangle((520, 366, 700, 548), fill=(18, 22, 34), outline=(128, 148, 172), width=1)
    d2.rectangle((592, 396, 628, 432), fill=(214, 172, 140), outline=(42, 32, 24))
    d2.rectangle((590, 432, 630, 480), fill=(62, 108, 132), outline=(28, 38, 48))
    d2.rectangle((578, 434, 590, 476), fill=(186, 146, 118))
    d2.rectangle((630, 434, 642, 476), fill=(186, 146, 118))
    d2.rectangle((592, 480, 608, 528), fill=(48, 58, 76))
    d2.rectangle((612, 480, 628, 528), fill=(48, 58, 76))
    render_quads(c2, ql_stand, 574, 474, 3.6, 32.0, 14.0)
    d2.text((552, 560), "三人称 Third-Person", font=f_sm, fill=(224, 232, 240))

    # Ground drop
    d2.ellipse((748, 502, 858, 534), fill=(10, 12, 18, 180))
    render_quads(c2, ql_stand, 803, 472, 5.0, 28.0, 18.0)
    d2.text((768, 560), "地面 Ground", font=f_sm, fill=(224, 232, 240))

    # Placed Standing
    d2.polygon([(948, 522), (1052, 486), (1120, 514), (1016, 550)], fill=(68, 124, 72), outline=(34, 68, 38))
    render_quads(c2, ql_stand, 1034, 456, 7.2, 34.0, 18.0)
    d2.text((986, 560), "設置（置き）Standing", font=f_sm, fill=(224, 232, 240))

    # Placed Hanging
    d2.line((1268, 368, 1268, 412), fill=(156, 126, 76), width=4)
    d2.rectangle((1198, 360, 1338, 376), fill=(76, 54, 38), outline=(42, 28, 18))
    render_quads(c2, ql_hang, 1268, 466, 7.2, 34.0, 16.0)
    d2.text((1210, 560), "設置（吊り）Hanging", font=f_sm, fill=(224, 232, 240))
    save_preview(c2, "light_meadow_items_and_lantern_preview.png")

    # 3. light_meadow_day_night_preview.png (Day & Night diorama showing clustering + butterfly grass + central glow)
    c3 = Image.new("RGBA", (1420, 620), (14, 18, 24, 255))
    d3 = ImageDraw.Draw(c3)
    d3.rectangle((0, 0, 1420, 56), fill=(24, 32, 38))
    d3.line((0, 56, 1420, 56), fill=(142, 212, 248), width=2)
    d3.text((20, 12), "光の花畑 群生イメージ（昼 Day / 夜 Night）— 蝶寄せ草と中心発光", font=f_title, fill=(236, 248, 255))

    def draw_diorama(x0: int, title: str, is_night: bool) -> None:
        w, h = 670, 520
        y0 = 76
        sky = (16, 22, 48) if is_night else (136, 198, 242)
        grass = (46, 84, 56) if is_night else (112, 186, 94)
        amb = 0.28 if is_night else 0.70
        d3.rounded_rectangle((x0, y0, x0 + w, y0 + h), radius=10, fill=sky, outline=(128, 174, 208) if is_night else (168, 222, 172), width=2)
        d3.rectangle((x0 + 2, y0 + 270, x0 + w - 2, y0 + h - 2), fill=grass)
        d3.text((x0 + 18, y0 + 12), title, font=f_sec, fill=(252, 244, 204) if is_night else (24, 42, 32))

        if is_night:
            # Soft alpha-composited golden pools ONLY around Starlight Bloom & Starlight Lantern centers!
            glow_layer = Image.new("RGBA", c3.size, (0, 0, 0, 0))
            gd = ImageDraw.Draw(glow_layer, "RGBA")
            for gx, gy, rad in [(x0 + 220, y0 + 328, 108), (x0 + 490, y0 + 318, 134)]:
                for rr in range(rad, 6, -12):
                    alpha = int(28 * (1.0 - rr / rad) ** 1.35)
                    gd.ellipse((gx - rr, gy - rr, gx + rr, gy + rr), fill=(255, 222, 118, alpha))
            c3.alpha_composite(glow_layer)

        # Place organic mixed clusters (NOT a uniform single-color grid!)
        placements = [
            (plants["butterfly_grass_mature"], x0 + 96,  y0 + 316, 3.6, 18),
            (plants["butterfly_grass_mature"], x0 + 148, y0 + 344, 3.3, -40),
            (plants["healing_bellflower_mature"], x0 + 332, y0 + 324, 4.1, 14),
            (plants["healing_bellflower_immature"], x0 + 382, y0 + 356, 3.9, 65),
            (plants["light_bloom_mature"], x0 + 220, y0 + 340, 4.2, 22),
            (plants["light_bloom_immature"], x0 + 268, y0 + 382, 3.9, -28),
            (plants["rainbow_berry_bush_mature"], x0 + 560, y0 + 362, 4.2, 28),
            (plants["rainbow_berry_bush_immature"], x0 + 422, y0 + 420, 3.8, -15),
            (lantern["standing"], x0 + 490, y0 + 320, 4.8, 36),
        ]
        for mod, px, py, sc, yaw in placements:
            q = model_to_quads(mod, tex_map)
            render_quads(c3, q, px, py, sc, yaw, 16.0, ambient=amb)

        # Butterflies gathered around butterfly_grass!
        for bx, by, col in [
            (x0 + 82, y0 + 240, (148, 226, 255)), (x0 + 132, y0 + 226, (214, 178, 255)),
            (x0 + 168, y0 + 264, (255, 228, 138)), (x0 + 114, y0 + 278, (162, 242, 255)),
            (x0 + 226, y0 + 268, (255, 236, 164)),
        ]:
            draw_butterfly(d3, bx, by, col, 1.35)

    draw_diorama(24, "昼（Day）— 群生・多色構成・蝶寄せ草に集まる蝶", False)
    draw_diorama(726, "夜（Night）— 星灯花と星灯ランタンの中心発光", True)
    save_preview(c3, "light_meadow_day_night_preview.png")


def main() -> None:
    tex = make_textures()
    plants = make_plants()
    lantern = make_lantern()
    icons = make_items()
    render_previews(tex, plants, lantern, icons)
    print(f"Generated Light Meadow 3D plants, Starlight Lantern, 5 2D icons, and 3 previews at {PREV_BUILD}")


if __name__ == "__main__":
    main()
