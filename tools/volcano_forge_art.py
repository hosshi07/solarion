#!/usr/bin/env python3
"""Generate all Volcano Forge textures, .mcmeta animations, 3D .geo.json models,
3D block/weapon JSON models, armor, upgrade workbench + 2x GUI theme, boss bar art,
and real UV-textured multi-angle preview sheets (Front/Side/Back, 1P, 3P, GUI, Ground).

Does NOT touch world generation, progression saving, networking, drop logic, or numeric rules.
"""
from __future__ import annotations

import json
import math
import random
from pathlib import Path
from typing import Any, Callable

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/solarion"
TEX_BLK = ASSETS / "textures/block"
TEX_ITEM = ASSETS / "textures/item"
TEX_ENT = ASSETS / "textures/entity"
TEX_ARMOR = ASSETS / "textures/models/armor"
TEX_GUI_UPG = ASSETS / "textures/gui/forge_upgrade"
TEX_BOSS_FORGE = ASSETS / "textures/gui/boss/forge"
TEX_BOSS_FURN = ASSETS / "textures/gui/boss/furnace"
BS_DIR = ASSETS / "blockstates"
MOD_BLK = ASSETS / "models/block"
MOD_ITEM = ASSETS / "models/item"
MOD_ENT = ASSETS / "models/entity"
MOD_ARMOR = ASSETS / "models/armor"

PREV_BUILD = ROOT / "build/volcano_forge_previews"
PREV_ART = Path(r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc\volcano_forge_previews")

for d in (
    TEX_BLK, TEX_ITEM, TEX_ENT, TEX_ARMOR, TEX_GUI_UPG, TEX_BOSS_FORGE, TEX_BOSS_FURN,
    BS_DIR, MOD_BLK, MOD_ITEM, MOD_ENT, MOD_ARMOR, PREV_BUILD, PREV_ART,
):
    d.mkdir(parents=True, exist_ok=True)


# ---------------------------------------------------------------------------
# Color & Font Helpers
# ---------------------------------------------------------------------------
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


# Volcanic material palettes (deep shadow, mid, highlight, accent)
PAL = {
    "basalt":      ((22, 20, 26),   (44, 40, 48),   (76, 70, 82),   (112, 98, 96)),
    "basalt_ash":  ((34, 30, 34),   (66, 58, 62),   (108, 96, 98),  (154, 138, 128)),
    "obsidian":    ((12, 10, 18),   (28, 22, 42),   (56, 44, 78),   (104, 78, 128)),
    "iron":        ((30, 28, 34),   (66, 62, 72),   (118, 114, 126),(164, 158, 168)),
    "iron_rust":   ((42, 26, 22),   (86, 52, 40),   (138, 86, 60),  (178, 116, 74)),
    "brass":       ((76, 48, 22),   (148, 102, 40), (218, 166, 76), (252, 226, 132)),
    "magma":       ((108, 22, 14),  (214, 74, 18),  (255, 168, 42), (255, 242, 174)),
    "ember_dim":   ((82, 20, 12),   (168, 56, 16),  (234, 114, 34), (255, 186, 92)),
    "white_hot":   ((186, 54, 18),  (255, 142, 32), (255, 222, 110),(255, 252, 232)),
    "spirit":      ((22, 68, 78),   (54, 156, 170), (126, 232, 228),(236, 255, 252)),
    "crimson":     ((68, 10, 18),   (156, 22, 36),  (238, 58, 62),  (255, 176, 154)),
    "leather":     ((36, 20, 18),   (72, 40, 32),   (112, 66, 48),  (148, 92, 66)),
    "horn":        ((26, 20, 22),   (58, 48, 46),   (98, 84, 76),   (146, 126, 108)),
    "cloth_soot":  ((20, 18, 22),   (42, 36, 42),   (72, 58, 62),   (186, 74, 28)),
    "skin_player": ((178, 134, 106),(214, 172, 140),(238, 204, 176),(120, 82, 64)),
}


def crack_noise(x: float, y: float, seed: int = 0) -> float:
    """Warped organic crack field (zero repetitive diagonal stripes!)."""
    wx = x + 1.85 * math.sin(y * 0.58 + seed * 1.9) + 0.9 * math.cos(x * 0.44 - seed * 0.7)
    wy = y + 1.85 * math.cos(x * 0.53 - seed * 2.3) + 0.9 * math.sin(y * 0.47 + seed * 1.3)
    # Worley-like cellular ridge distance using deterministic hashed cell points
    ix, iy = int(math.floor(wx / 4.5)), int(math.floor(wy / 4.5))
    d1, d2 = 99.0, 99.0
    for dy in (-1, 0, 1):
        for dx in (-1, 0, 1):
            cx, cy = ix + dx, iy + dy
            h1 = math.sin(cx * 12.9898 + cy * 78.233 + seed * 37.719) * 43758.5453
            h2 = math.sin(cx * 39.3468 + cy * 11.135 + seed * 17.311) * 24634.6345
            fx = cx * 4.5 + (h1 - math.floor(h1)) * 4.5
            fy = cy * 4.5 + (h2 - math.floor(h2)) * 4.5
            dist = math.hypot(wx - fx, wy - fy)
            if dist < d1:
                d2, d1 = d1, dist
            elif dist < d2:
                d2 = dist
    return d2 - d1  # Small values (~0..0.65) form sharp organic glowing magma fissures!


def noise2d(x: float, y: float, seed: int = 0) -> float:
    return (
        math.sin(x * 0.73 + y * 0.41 + seed * 1.7) * 0.45
        + math.cos(x * 0.37 - y * 0.89 + seed * 2.3) * 0.35
        + math.sin((x + y) * 1.29 + seed * 0.9) * 0.20
    ) * 0.5 + 0.5


# ---------------------------------------------------------------------------
# 1A. Volcano Architecture, Spiral Walkway, Central Furnace & Lava Assets
# ---------------------------------------------------------------------------
def make_blocks_and_fluids() -> dict[str, Image.Image]:
    """Generate 10 high-contrast volcanic architectural blocks + animated lava."""
    previews: dict[str, Image.Image] = {}

    def cube_all_files(name: str, render_type: str | None = None) -> None:
        write_json(BS_DIR / f"{name}.json", {"variants": {"": {"model": f"solarion:block/{name}"}}})
        m: dict[str, Any] = {"parent": "minecraft:block/cube_all", "textures": {"all": f"solarion:block/{name}"}}
        if render_type:
            m["render_type"] = render_type
        write_json(MOD_BLK / f"{name}.json", m)
        write_json(MOD_ITEM / f"{name}.json", {"parent": f"solarion:block/{name}"})

    # 1. volcano_basalt (16x16 columnar basalt with crevices & warm ash flecks)
    im = Image.new("RGBA", (16, 16))
    rng = random.Random(101)
    for y in range(16):
        for x in range(16):
            col_seam = (x in (0, 5, 10, 15)) or (y == 7 and x < 10) or (y == 12 and x >= 5)
            n = noise2d(x, y, 3)
            if col_seam:
                c = lerp_rgb(PAL["basalt"][0], PAL["basalt"][1], n * 0.35)
            elif x in (1, 6, 11) and y % 2 == 0:
                c = lerp_rgb(PAL["basalt"][1], PAL["basalt"][2], 0.55 + n * 0.45)
            else:
                c = lerp_rgb(PAL["basalt"][0], PAL["basalt"][2], n * 0.85)
                if rng.random() < 0.08:
                    c = lerp_rgb(c, PAL["basalt_ash"][3], 0.45)
            im.putpixel((x, y), rgba(c))
    im.save(TEX_BLK / "volcano_basalt.png")
    previews["volcano_basalt"] = im
    cube_all_files("volcano_basalt")

    # 2. volcano_scoria (16x128, 8 frames animated glowing magma cracks)
    frames = 8
    sheet = Image.new("RGBA", (16, 16 * frames))
    cracks = {
        (2, 1), (3, 1), (3, 2), (4, 3), (4, 4), (5, 4), (6, 4), (7, 5), (8, 5),
        (9, 6), (10, 6), (11, 7), (12, 8), (12, 9), (13, 10), (14, 11),
        (8, 6), (8, 7), (7, 8), (7, 9), (6, 10), (5, 11), (4, 12), (3, 13), (2, 14),
        (10, 5), (11, 4), (12, 3), (13, 2),
    }
    for fi in range(frames):
        pulse = 0.5 + 0.5 * math.sin(fi * math.tau / frames)
        fr = Image.new("RGBA", (16, 16))
        for y in range(16):
            for x in range(16):
                n = noise2d(x, y, 7)
                if (x, y) in cracks:
                    t = 0.35 + 0.65 * pulse * (0.6 + 0.4 * n)
                    c = lerp_rgb(PAL["magma"][1], PAL["magma"][3], t)
                else:
                    pit = ((x * 5 + y * 7) % 11 == 0)
                    c = PAL["obsidian"][0] if pit else lerp_rgb(PAL["basalt"][0], PAL["basalt"][2], n * 0.72)
                    if any((x + dx, y + dy) in cracks for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                        c = lerp_rgb(c, PAL["magma"][0], 0.45 + 0.25 * pulse)
                fr.putpixel((x, y), rgba(c))
        sheet.paste(fr, (0, fi * 16))
        if fi == 2:
            previews["volcano_scoria"] = fr
    sheet.save(TEX_BLK / "volcano_scoria.png")
    write_json(TEX_BLK / "volcano_scoria.png.mcmeta", {"animation": {"frametime": 4, "interpolate": True}})
    cube_all_files("volcano_scoria")

    # 3. volcano_spiral_brick (forged blackstone masonry w/ brass corner studs)
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        row = y // 8
        off = 4 if row % 2 else 0
        for x in range(16):
            bx = (x + off) % 8
            by = y % 8
            n = noise2d(x, y, 11)
            if by == 0 or bx == 0:
                c = PAL["obsidian"][0]
            elif by == 1 or bx == 1:
                c = lerp_rgb(PAL["iron"][1], PAL["iron"][2], 0.55 + n * 0.35)
            elif by == 7 or bx == 7:
                c = lerp_rgb(PAL["basalt"][0], PAL["iron"][0], 0.5)
            else:
                c = lerp_rgb(PAL["basalt"][1], PAL["iron"][1], 0.25 + n * 0.65)
            # Subtle riveted brass studs in masonry joints
            if (x in (2, 10) and y in (2, 10)) or (x in (6, 14) and y in (6, 14)):
                c = PAL["brass"][2] if (x + y) % 4 == 0 else PAL["brass"][1]
            im.putpixel((x, y), rgba(c))
    im.save(TEX_BLK / "volcano_spiral_brick.png")
    previews["volcano_spiral_brick"] = im
    cube_all_files("volcano_spiral_brick")

    # 4. volcano_spiral_curb (multi-element curb with molten slag channel)
    top = Image.new("RGBA", (16, 16))
    side = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            n = noise2d(x, y, 13)
            if 6 <= y <= 9:
                c = lerp_rgb(PAL["magma"][1], PAL["magma"][3], 0.45 + 0.55 * math.sin(x * 0.8 + y * 0.4))
                if y in (6, 9):
                    c = lerp_rgb(PAL["magma"][0], PAL["brass"][1], 0.5)
            elif y in (0, 15, 5, 10):
                c = PAL["brass"][1] if (x % 4 == 0) else PAL["iron"][0]
            else:
                c = lerp_rgb(PAL["iron"][0], PAL["iron"][2], 0.3 + n * 0.6)
            top.putpixel((x, y), rgba(c))

            if y < 3:
                sc = lerp_rgb(PAL["brass"][0], PAL["brass"][2], 0.4 + 0.4 * (x % 4 == 1))
            elif y in (6, 7):
                sc = lerp_rgb(PAL["magma"][0], PAL["magma"][2], 0.45 + 0.55 * n)
            elif y in (3, 15):
                sc = PAL["obsidian"][0]
            else:
                sc = lerp_rgb(PAL["basalt"][0], PAL["iron"][1], 0.35 + n * 0.55)
            side.putpixel((x, y), rgba(sc))
    top.save(TEX_BLK / "volcano_spiral_curb_top.png")
    side.save(TEX_BLK / "volcano_spiral_curb_side.png")
    previews["volcano_spiral_curb"] = top
    curb_model = {
        "parent": "minecraft:block/block",
        "textures": {
            "top": "solarion:block/volcano_spiral_curb_top",
            "side": "solarion:block/volcano_spiral_curb_side",
            "particle": "#side",
        },
        "elements": [
            {"from": [0, 0, 0], "to": [16, 10, 16], "faces": {
                "down": {"texture": "#side"}, "up": {"texture": "#top"},
                "north": {"texture": "#side"}, "south": {"texture": "#side"},
                "west": {"texture": "#side"}, "east": {"texture": "#side"},
            }},
            {"from": [1, 10, 1], "to": [15, 13, 15], "faces": {
                "up": {"texture": "#top"}, "north": {"texture": "#side"},
                "south": {"texture": "#side"}, "west": {"texture": "#side"},
                "east": {"texture": "#side"},
            }},
        ],
    }
    write_json(BS_DIR / "volcano_spiral_curb.json", {"variants": {"": {"model": "solarion:block/volcano_spiral_curb"}}})
    write_json(MOD_BLK / "volcano_spiral_curb.json", curb_model)
    write_json(MOD_ITEM / "volcano_spiral_curb.json", {"parent": "solarion:block/volcano_spiral_curb"})

    # 5. volcano_anchor_pedestal (rune-carved forge spawn plinth)
    ptop = Image.new("RGBA", (16, 16))
    pside = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            d = max(abs(x - 7.5), abs(y - 7.5))
            r = math.hypot(x - 7.5, y - 7.5)
            n = noise2d(x, y, 19)
            if d > 6.6:
                c = PAL["brass"][1] if (x + y) % 2 == 0 else PAL["brass"][2]
            elif abs(r - 4.6) < 0.72:
                c = lerp_rgb(PAL["magma"][1], PAL["magma"][3], 0.5 + 0.5 * math.cos(math.atan2(y - 7.5, x - 7.5) * 4))
            elif r < 1.9:
                c = PAL["white_hot"][2] if r < 1.0 else PAL["magma"][2]
            elif d < 2.8 and (x in (7, 8) or y in (7, 8)):
                c = PAL["brass"][2]
            else:
                c = lerp_rgb(PAL["obsidian"][0], PAL["iron"][1], 0.25 + n * 0.65)
            ptop.putpixel((x, y), rgba(c))

            if y in (0, 15):
                sc = PAL["brass"][2] if x % 3 == 0 else PAL["brass"][0]
            elif y in (5, 10) and 3 <= x <= 12:
                sc = PAL["magma"][2] if (x in (5, 6, 9, 10)) else PAL["magma"][0]
            elif x in (1, 14):
                sc = PAL["iron"][2]
            else:
                sc = lerp_rgb(PAL["obsidian"][0], PAL["basalt"][2], n * 0.72)
            pside.putpixel((x, y), rgba(sc))
    ptop.save(TEX_BLK / "volcano_anchor_pedestal_top.png")
    pside.save(TEX_BLK / "volcano_anchor_pedestal_side.png")
    previews["volcano_anchor_pedestal"] = ptop
    write_json(BS_DIR / "volcano_anchor_pedestal.json", {"variants": {"": {"model": "solarion:block/volcano_anchor_pedestal"}}})
    write_json(MOD_BLK / "volcano_anchor_pedestal.json", {
        "parent": "minecraft:block/cube_column",
        "textures": {"end": "solarion:block/volcano_anchor_pedestal_top", "side": "solarion:block/volcano_anchor_pedestal_side"},
    })
    write_json(MOD_ITEM / "volcano_anchor_pedestal.json", {"parent": "solarion:block/volcano_anchor_pedestal"})

    # 6. furnace_casing (riveted iron & brass forge plating)
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            n = noise2d(x, y, 23)
            border = x in (0, 15) or y in (0, 15)
            trim = x in (1, 14) or y in (1, 14)
            rivet = (x in (2, 13) and y in (2, 13)) or (x in (2, 13) and y == 8) or (y in (2, 13) and x == 8)
            seam = (y == 7) or (x == 7 and y > 7)
            if border:
                c = PAL["obsidian"][0]
            elif trim:
                c = PAL["brass"][1] if (x + y) % 2 else PAL["brass"][2]
            elif rivet:
                c = PAL["brass"][3]
            elif seam:
                c = PAL["basalt"][0]
            else:
                c = lerp_rgb(PAL["iron"][0], PAL["iron"][2], 0.25 + n * 0.65)
                if y == 8 or (x == 8 and y > 7):
                    c = lerp_rgb(c, PAL["iron"][3], 0.4)
            im.putpixel((x, y), rgba(c))
    im.save(TEX_BLK / "furnace_casing.png")
    previews["furnace_casing"] = im
    cube_all_files("furnace_casing")

    # 7. furnace_grate (multi-element 3D iron grate over glowing animated magma)
    frame_tex = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            n = noise2d(x, y, 29)
            if x in (0, 1, 14, 15) or y in (0, 1, 14, 15):
                c = PAL["brass"][2] if (x == 1 or y == 1) else PAL["iron"][0]
            else:
                c = lerp_rgb(PAL["iron"][0], PAL["iron"][2], 0.3 + n * 0.55)
            frame_tex.putpixel((x, y), rgba(c))
    frame_tex.save(TEX_BLK / "furnace_grate_frame.png")

    g_magma = Image.new("RGBA", (16, 16 * 8))
    for fi in range(8):
        p = fi * math.tau / 8
        fr = Image.new("RGBA", (16, 16))
        for y in range(16):
            for x in range(16):
                w = 0.5 + 0.5 * math.sin(x * 0.55 + y * 0.42 + p)
                c = lerp_rgb(PAL["magma"][1], PAL["white_hot"][2], w * 0.85)
                fr.putpixel((x, y), rgba(c))
        g_magma.paste(fr, (0, fi * 16))
    g_magma.save(TEX_BLK / "furnace_grate_magma.png")
    write_json(TEX_BLK / "furnace_grate_magma.png.mcmeta", {"animation": {"frametime": 3, "interpolate": True}})

    # Preview composite
    gprev = g_magma.crop((0, 0, 16, 16)).copy()
    gd = ImageDraw.Draw(gprev)
    gd.rectangle((0, 0, 15, 15), outline=rgba(PAL["brass"][1]), width=1)
    for bx in (4, 8, 12):
        gd.line((bx, 0, bx, 15), fill=rgba(PAL["iron"][0]), width=2)
    gd.line((0, 8, 15, 8), fill=rgba(PAL["iron"][1]), width=2)
    previews["furnace_grate"] = gprev

    grate_elems = [
        {"from": [1, 1, 1], "to": [15, 15, 15], "faces": {f: {"texture": "#magma"} for f in ("north", "south", "east", "west", "up", "down")},
         "forge_data": {"block_light": 14, "sky_light": 14}},
        # Outer frame posts
        {"from": [0, 0, 0], "to": [2, 16, 2], "faces": {f: {"texture": "#frame"} for f in ("north", "south", "east", "west", "up", "down")}},
        {"from": [14, 0, 0], "to": [16, 16, 2], "faces": {f: {"texture": "#frame"} for f in ("north", "south", "east", "west", "up", "down")}},
        {"from": [0, 0, 14], "to": [2, 16, 16], "faces": {f: {"texture": "#frame"} for f in ("north", "south", "east", "west", "up", "down")}},
        {"from": [14, 0, 14], "to": [16, 16, 16], "faces": {f: {"texture": "#frame"} for f in ("north", "south", "east", "west", "up", "down")}},
        # Cross iron bars on all 4 vertical faces
        {"from": [0, 7, 0], "to": [16, 9, 1], "faces": {f: {"texture": "#frame"} for f in ("north", "south", "east", "west", "up", "down")}},
        {"from": [0, 7, 15], "to": [16, 9, 16], "faces": {f: {"texture": "#frame"} for f in ("north", "south", "east", "west", "up", "down")}},
        {"from": [5, 0, 0], "to": [7, 16, 1], "faces": {f: {"texture": "#frame"} for f in ("north", "south", "east", "west", "up", "down")}},
        {"from": [9, 0, 0], "to": [11, 16, 1], "faces": {f: {"texture": "#frame"} for f in ("north", "south", "east", "west", "up", "down")}},
        {"from": [5, 0, 15], "to": [7, 16, 16], "faces": {f: {"texture": "#frame"} for f in ("north", "south", "east", "west", "up", "down")}},
        {"from": [9, 0, 15], "to": [11, 16, 16], "faces": {f: {"texture": "#frame"} for f in ("north", "south", "east", "west", "up", "down")}},
    ]
    write_json(BS_DIR / "furnace_grate.json", {"variants": {"": {"model": "solarion:block/furnace_grate"}}})
    write_json(MOD_BLK / "furnace_grate.json", {
        "parent": "minecraft:block/block",
        "textures": {"frame": "solarion:block/furnace_grate_frame", "magma": "solarion:block/furnace_grate_magma", "particle": "#frame"},
        "elements": grate_elems,
    })
    write_json(MOD_ITEM / "furnace_grate.json", {"parent": "solarion:block/furnace_grate"})

    # 8. furnace_core_block (16x128 8-frame pulsing caged heart crystal block)
    core_sheet = Image.new("RGBA", (16, 16 * 8))
    for fi in range(8):
        pulse = 0.5 + 0.5 * math.sin(fi * math.tau / 8)
        fr = Image.new("RGBA", (16, 16))
        for y in range(16):
            for x in range(16):
                dx, dy = abs(x - 7.5), abs(y - 7.5)
                diam = dx + dy
                if dx > 6.4 or dy > 6.4:
                    c = PAL["obsidian"][0] if (x in (0, 15) or y in (0, 15)) else PAL["brass"][2] if (x + y) % 3 == 0 else PAL["iron"][0]
                elif abs(diam - 6.8) < 0.85:
                    c = lerp_rgb(PAL["brass"][1], PAL["brass"][3], pulse)
                elif diam < 3.0:
                    c = lerp_rgb(PAL["magma"][2], PAL["white_hot"][3], 0.45 + 0.55 * pulse)
                elif diam < 5.6:
                    c = lerp_rgb(PAL["crimson"][1], PAL["magma"][2], 0.35 + 0.65 * (1.0 - diam / 6.0) * (0.65 + 0.35 * pulse))
                else:
                    c = lerp_rgb(PAL["obsidian"][1], PAL["crimson"][0], 0.5)
                fr.putpixel((x, y), rgba(c))
        core_sheet.paste(fr, (0, fi * 16))
        if fi == 2:
            previews["furnace_core_block"] = fr
    core_sheet.save(TEX_BLK / "furnace_core_block.png")
    write_json(TEX_BLK / "furnace_core_block.png.mcmeta", {"animation": {"frametime": 2, "interpolate": True}})
    cube_all_files("furnace_core_block")

    # 9. volcano_glass (translucent smoked volcanic glass with leaded copper-brass lattice)
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            border = x in (0, 15) or y in (0, 15)
            diag = abs((x - 7.5) + (y - 7.5)) < 0.7 or abs((x - 7.5) - (y - 7.5)) < 0.7
            if border:
                im.putpixel((x, y), rgba(PAL["brass"][1] if (x + y) % 2 else PAL["iron"][0], 255))
            elif diag and (x in (3, 4, 11, 12) or y in (3, 4, 11, 12)):
                im.putpixel((x, y), rgba(PAL["brass"][0], 220))
            elif (x + y) in (6, 7) and x < 10 and y < 10:
                im.putpixel((x, y), rgba(PAL["magma"][2], 115))
            else:
                im.putpixel((x, y), (42, 24, 24, 82))
    im.save(TEX_BLK / "volcano_glass.png")
    previews["volcano_glass"] = im
    cube_all_files("volcano_glass", render_type="translucent")

    # 10. volcano_lava_still (16x256, 16 frames) & volcano_lava_flow (32x512, 16 frames)
    still = Image.new("RGBA", (16, 16 * 16))
    for fi in range(16):
        ph = fi * math.tau / 16
        fr = Image.new("RGBA", (16, 16))
        for y in range(16):
            for x in range(16):
                # Tileable warped organic slag islands drifting over bright molten rivers
                u = (x / 16.0) * math.tau
                v_a = (y / 16.0) * math.tau
                wx = math.sin(u + 0.45 * math.cos(v_a + ph))
                wy = math.cos(v_a + 0.45 * math.sin(u - ph))
                w2 = math.sin(u * 2 - v_a + ph) * 0.35 + math.cos(v_a * 2 + u - ph) * 0.25
                val = (wx * 0.42 + wy * 0.42 + w2 * 0.35) * 0.5 + 0.5
                if val < 0.24:
                    c = lerp_rgb(PAL["basalt"][0], PAL["obsidian"][1], val / 0.24)
                elif val < 0.42:
                    c = lerp_rgb(PAL["magma"][0], PAL["magma"][1], (val - 0.24) / 0.18)
                elif val < 0.74:
                    c = lerp_rgb(PAL["magma"][1], PAL["magma"][2], (val - 0.42) / 0.32)
                else:
                    c = lerp_rgb(PAL["magma"][2], PAL["white_hot"][3], (val - 0.74) / 0.26)
                fr.putpixel((x, y), rgba(c))
        still.paste(fr, (0, fi * 16))
        if fi == 4:
            previews["volcano_lava_still"] = fr
    still.save(TEX_BLK / "volcano_lava_still.png")
    write_json(TEX_BLK / "volcano_lava_still.png.mcmeta", {"animation": {"frametime": 3, "interpolate": True}})
    cube_all_files("volcano_lava_still")

    flow = Image.new("RGBA", (32, 32 * 16))
    for fi in range(16):
        ph = fi * math.tau / 16
        fr = Image.new("RGBA", (32, 32))
        for y in range(32):
            for x in range(32):
                v = (
                    math.sin((x / 32.0) * math.tau * 3) * 0.32
                    + math.cos(((y / 32.0) * math.tau * 2) - ph) * 0.46
                    + math.sin(((x - y) / 32.0) * math.tau * 2 - ph) * 0.22
                ) * 0.5 + 0.5
                if v < 0.28:
                    c = lerp_rgb(PAL["basalt"][0], PAL["magma"][0], v / 0.28)
                elif v < 0.72:
                    c = lerp_rgb(PAL["magma"][1], PAL["magma"][2], (v - 0.28) / 0.44)
                else:
                    c = lerp_rgb(PAL["magma"][2], PAL["white_hot"][3], (v - 0.72) / 0.28)
                fr.putpixel((x, y), rgba(c))
        flow.paste(fr, (0, fi * 32))
    flow.save(TEX_BLK / "volcano_lava_flow.png")
    write_json(TEX_BLK / "volcano_lava_flow.png.mcmeta", {"animation": {"frametime": 2, "interpolate": True}})

    return previews


# ---------------------------------------------------------------------------
# 1B. Six Richly Shaded 32x32 Volcano Material Icons
# ---------------------------------------------------------------------------
def make_materials() -> dict[str, Image.Image]:
    out: dict[str, Image.Image] = {}

    def item_model(name: str) -> None:
        write_json(MOD_ITEM / f"{name}.json", {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": f"solarion:item/{name}"},
        })

    # 1. volcano_slag_shard
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    shard = [(8, 28), (5, 19), (10, 8), (18, 3), (25, 9), (27, 18), (22, 26), (14, 29)]
    d.polygon(shard, fill=rgba(PAL["basalt"][1]), outline=rgba(PAL["obsidian"][0]))
    d.polygon([(10, 8), (18, 3), (18, 17), (9, 20)], fill=rgba(PAL["basalt"][2]))
    d.polygon([(18, 3), (25, 9), (27, 18), (18, 17)], fill=rgba(PAL["basalt"][0]))
    d.polygon([(9, 20), (18, 17), (22, 26), (14, 29), (8, 28)], fill=rgba(PAL["iron"][0]))
    veins = [[(18, 5), (15, 12), (17, 18), (12, 26)], [(15, 12), (22, 16), (25, 18)], [(12, 16), (8, 20)]]
    for v in veins:
        d.line(v, fill=rgba(PAL["magma"][1]), width=2)
        d.line(v, fill=rgba(PAL["white_hot"][2]), width=1)
    d.point((17, 17), fill=rgba(PAL["white_hot"][3]))
    im.save(TEX_ITEM / "volcano_slag_shard.png")
    item_model("volcano_slag_shard")
    out["volcano_slag_shard"] = im

    # 2. forged_ember_ingot
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.polygon([(4, 21), (11, 10), (27, 8), (28, 15), (20, 26), (4, 25)], fill=rgba(PAL["iron"][0]), outline=rgba(PAL["obsidian"][0]))
    d.polygon([(5, 20), (12, 11), (26, 9), (19, 19)], fill=rgba(PAL["iron"][2]))
    d.polygon([(5, 20), (19, 19), (20, 25), (5, 24)], fill=rgba(PAL["iron"][1]))
    d.polygon([(19, 19), (26, 9), (27, 14), (20, 25)], fill=rgba(PAL["obsidian"][1]))
    # Molten core groove down the middle of the ingot
    d.line([(9, 17), (22, 12)], fill=rgba(PAL["magma"][0]), width=4)
    d.line([(10, 17), (21, 13)], fill=rgba(PAL["magma"][2]), width=2)
    d.line([(11, 16), (20, 13)], fill=rgba(PAL["white_hot"][3]), width=1)
    # Bevel brass edge highlight
    d.line([(12, 11), (26, 9)], fill=rgba(PAL["brass"][2]), width=1)
    im.save(TEX_ITEM / "forged_ember_ingot.png")
    item_model("forged_ember_ingot")
    out["forged_ember_ingot"] = im

    # 3. magma_beast_fang
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    fang = [(9, 6), (16, 4), (22, 10), (24, 18), (23, 27), (18, 22), (14, 15), (8, 13)]
    d.polygon(fang, fill=rgba(PAL["horn"][1]), outline=rgba(PAL["obsidian"][0]))
    d.polygon([(10, 6), (16, 5), (21, 11), (17, 14), (11, 11)], fill=rgba(PAL["horn"][2]))
    d.polygon([(18, 13), (22, 10), (24, 18), (23, 27), (19, 21)], fill=rgba(PAL["magma"][1]))
    d.line([(14, 9), (20, 16), (23, 26)], fill=rgba(PAL["magma"][2]), width=2)
    d.line([(18, 15), (22, 24)], fill=rgba(PAL["white_hot"][3]), width=1)
    # Falling molten droplets
    d.ellipse((14, 24, 17, 27), fill=rgba(PAL["magma"][2]), outline=rgba(PAL["magma"][0]))
    d.point((15, 25), fill=rgba(PAL["white_hot"][3]))
    d.ellipse((25, 21, 27, 24), fill=rgba(PAL["magma"][3]))
    im.save(TEX_ITEM / "magma_beast_fang.png")
    item_model("magma_beast_fang")
    out["magma_beast_fang"] = im

    # 4. smith_spirit_ember (animated 8-frame spectral cyan-gold flame in forged rune ring)
    frames = 8
    sheet = Image.new("RGBA", (32, 32 * frames), (0, 0, 0, 0))
    for fi in range(frames):
        ph = fi * math.tau / frames
        fr = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        fd = ImageDraw.Draw(fr)
        # Outer forged iron & brass ring
        fd.ellipse((5, 5, 26, 26), outline=rgba(PAL["iron"][0]), width=4)
        fd.ellipse((6, 6, 25, 25), outline=rgba(PAL["brass"][1]), width=2)
        for k in range(4):
            a = k * math.pi / 2 + ph * 0.25
            rx, ry = int(round(15.5 + math.cos(a) * 10)), int(round(15.5 + math.sin(a) * 10))
            fd.ellipse((rx - 2, ry - 2, rx + 2, ry + 2), fill=rgba(PAL["spirit"][2]), outline=rgba(PAL["iron"][0]))
        # Swirling spirit flame inside
        sway = math.sin(ph) * 1.8
        fd.polygon([(15.5 + sway, 6), (22, 16), (19, 23), (12, 23), (9, 16)], fill=rgba(PAL["spirit"][1]))
        fd.polygon([(15.5 + sway * 1.3, 9), (19, 17), (17, 22), (14, 22), (12, 17)], fill=rgba(PAL["spirit"][2]))
        fd.polygon([(15.5, 13), (17.5, 18), (15.5, 21), (13.5, 18)], fill=rgba(PAL["white_hot"][3]))
        sheet.paste(fr, (0, fi * 32))
        if fi == 2:
            out["smith_spirit_ember"] = fr
    sheet.save(TEX_ITEM / "smith_spirit_ember.png")
    write_json(TEX_ITEM / "smith_spirit_ember.png.mcmeta", {"animation": {"frametime": 3, "interpolate": True}})
    item_model("smith_spirit_ember")

    # 5. furnace_heart_core (animated 8-frame faceted white-gold/crimson heart crystal in iron cage)
    sheet = Image.new("RGBA", (32, 32 * frames), (0, 0, 0, 0))
    for fi in range(frames):
        pulse = 0.5 + 0.5 * math.sin(fi * math.tau / frames)
        fr = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        fd = ImageDraw.Draw(fr)
        # Radiant aura
        r_glow = 10 + pulse * 3
        fd.ellipse((16 - r_glow, 16 - r_glow, 16 + r_glow, 16 + r_glow), fill=rgba(PAL["magma"][1], int(75 + 65 * pulse)))
        # Heart crystal polygon
        heart = [(16, 27), (6, 17), (6, 10), (11, 6), (16, 10), (21, 6), (26, 10), (26, 17)]
        fd.polygon(heart, fill=rgba(PAL["crimson"][1]), outline=rgba(PAL["obsidian"][0]))
        fd.polygon([(16, 25), (8, 16), (9, 10), (12, 8), (16, 12)], fill=rgba(lerp_rgb(PAL["magma"][1], PAL["magma"][2], pulse)))
        fd.polygon([(16, 23), (11, 16), (16, 11), (21, 16)], fill=rgba(lerp_rgb(PAL["white_hot"][1], PAL["white_hot"][3], pulse)))
        # Blackened iron cage ribs & brass studs
        fd.line([(16, 5), (16, 28)], fill=rgba(PAL["iron"][0]), width=2)
        fd.line([(6, 15), (26, 15)], fill=rgba(PAL["iron"][0]), width=2)
        fd.point((16, 15), fill=rgba(PAL["brass"][3]))
        fd.point((12, 11), fill=rgba(PAL["white_hot"][3]))
        sheet.paste(fr, (0, fi * 32))
        if fi == 2:
            out["furnace_heart_core"] = fr
    sheet.save(TEX_ITEM / "furnace_heart_core.png")
    write_json(TEX_ITEM / "furnace_heart_core.png.mcmeta", {"animation": {"frametime": 2, "interpolate": True}})
    item_model("furnace_heart_core")

    # 6. tempering_catalyst (animated 8-frame brass-bound crucible vial of swirling liquid gold)
    sheet = Image.new("RGBA", (32, 32 * frames), (0, 0, 0, 0))
    for fi in range(frames):
        ph = fi * math.tau / frames
        fr = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        fd = ImageDraw.Draw(fr)
        # Neck & stopper
        fd.rectangle((12, 3, 19, 8), fill=rgba(PAL["brass"][2]), outline=rgba(PAL["obsidian"][0]))
        fd.rectangle((13, 8, 18, 12), fill=rgba(PAL["iron"][1]), outline=rgba(PAL["obsidian"][0]))
        # Vial body
        fd.ellipse((6, 11, 25, 29), fill=rgba((44, 28, 36)), outline=rgba(PAL["obsidian"][0]), width=2)
        # Swirling liquid gold inside
        for y in range(15, 28):
            for x in range(8, 24):
                if math.hypot(x - 15.5, y - 20) <= 8.2:
                    w = 0.5 + 0.5 * math.sin(x * 0.6 + y * 0.4 + ph)
                    c = lerp_rgb(PAL["magma"][1], PAL["white_hot"][3], 0.35 + 0.65 * w)
                    fr.putpixel((x, y), rgba(c))
        # Brass cage straps
        fd.arc((6, 11, 25, 29), 160, 20, fill=rgba(PAL["brass"][2]), width=2)
        fd.line((7, 20, 24, 20), fill=rgba(PAL["brass"][2]), width=2)
        fd.ellipse((14, 18, 17, 21), fill=rgba(PAL["white_hot"][3]), outline=rgba(PAL["obsidian"][0]))
        # Glass specular glint
        fd.line((10, 14, 10, 18), fill=(255, 255, 255, 210), width=1)
        # Floating spark
        sx = int(round(16 + math.cos(ph) * 4))
        sy = int(round(10 - (fi % 4) * 1.4))
        if 0 <= sx < 32 and 0 <= sy < 32:
            fd.point((sx, sy), fill=rgba(PAL["white_hot"][2]))
        sheet.paste(fr, (0, fi * 32))
        if fi == 2:
            out["tempering_catalyst"] = fr
    sheet.save(TEX_ITEM / "tempering_catalyst.png")
    write_json(TEX_ITEM / "tempering_catalyst.png.mcmeta", {"animation": {"frametime": 3, "interpolate": True}})
    item_model("tempering_catalyst")

    return out


# ---------------------------------------------------------------------------
# UV Packer + Box Builder for .geo.json (Standard MC Box UV Unwrap!)
# ---------------------------------------------------------------------------
class UVPacker:
    def __init__(self, width: int = 256, height: int = 256):
        self.w = width
        self.h = height
        self.x = 1
        self.y = 1
        self.row_h = 0

    def alloc(self, bw: float, bh: float, bd: float) -> tuple[int, int]:
        wi = max(1, int(math.ceil(bw)))
        hi = max(1, int(math.ceil(bh)))
        di = max(1, int(math.ceil(bd)))
        rw = 2 * (wi + di)
        rh = hi + di
        if self.x + rw + 1 > self.w:
            self.x = 1
            self.y += self.row_h + 1
            self.row_h = 0
        if self.y + rh + 1 > self.h:
            raise RuntimeError(f"UV atlas overflow ({self.w}x{self.h}) while packing {rw}x{rh}")
        u, v = self.x, self.y
        self.x += rw + 1
        self.row_h = max(self.row_h, rh)
        return u, v


def paint_box_faces(
    base: Image.Image,
    glow: Image.Image,
    u: int,
    v: int,
    w: float,
    h: float,
    d_len: float,
    tone: str,
    seed: int = 0,
    glow_mode: str = "none",
    custom_fn: Callable[[str, int, int, int, int], tuple[tuple[int, int, int], tuple[int, int, int, int] | None]] | None = None,
) -> None:
    """Paint all 6 Minecraft box UV faces with rich shading, bevels, rivets, and emissive veins."""
    wi, hi, di = max(1, int(math.ceil(w))), max(1, int(math.ceil(h))), max(1, int(math.ceil(d_len)))
    p0, p1, p2, p3 = PAL[tone]
    faces = [
        ("up",    u + di,          v,      wi, di, 1.08),
        ("down",  u + di + wi,     v,      wi, di, 0.72),
        ("right", u,               v + di, di, hi, 0.88),
        ("front", u + di,          v + di, wi, hi, 1.02),
        ("left",  u + di + wi,     v + di, di, hi, 0.92),
        ("back",  u + 2 * di + wi, v + di, wi, hi, 0.80),
    ]
    for fname, x0, y0, fw, fh, shade in faces:
        for ly in range(fh):
            for lx in range(fw):
                px, py = x0 + lx, y0 + ly
                if px >= base.width or py >= base.height:
                    continue
                if custom_fn is not None:
                    c, gc = custom_fn(fname, lx, ly, fw, fh)
                    base.putpixel((px, py), rgba(c))
                    if gc is not None:
                        glow.putpixel((px, py), gc)
                    continue

                n = noise2d(lx + seed * 0.7, ly + seed * 1.1, seed)
                edge = (lx == 0 or ly == 0 or lx == fw - 1 or ly == fh - 1)
                top_rim = (ly == 0 and fh >= 3)
                bot_rim = (ly == fh - 1 and fh >= 3)
                c = lerp_rgb(p0, p2, 0.22 + n * 0.65)
                if top_rim:
                    c = lerp_rgb(c, p3, 0.35)
                elif bot_rim:
                    c = lerp_rgb(c, p0, 0.45)
                elif edge and fw >= 4 and fh >= 4:
                    c = lerp_rgb(c, p0, 0.30)
                c = (clamp(c[0] * shade), clamp(c[1] * shade), clamp(c[2] * shade))

                gc = None
                if glow_mode == "full":
                    gc = rgba(lerp_rgb(p1, p3, 0.35 + n * 0.65))
                elif glow_mode == "veins":
                    cd = crack_noise(lx, ly, seed + (13 if fname in ("front", "up") else 29))
                    if cd < 0.42 and not (edge and fw >= 6 and fh >= 6):
                        vcol = lerp_rgb(PAL["white_hot"][2], PAL["magma"][1], cd / 0.42)
                        c = vcol
                        gc = rgba(vcol)
                    elif cd < 0.78 and not edge:
                        c = lerp_rgb(c, PAL["magma"][0], 0.42 * (1.0 - (cd - 0.42) / 0.36))
                elif glow_mode == "ember_rim":
                    if bot_rim or (ly == fh - 2 and (lx + seed) % 3 == 0):
                        vcol = lerp_rgb(PAL["magma"][1], PAL["magma"][2], n)
                        c = vcol
                        gc = rgba(vcol)
                elif glow_mode == "rivets":
                    if (lx in (1, fw - 2) and ly in (1, fh - 2)) and fw >= 4 and fh >= 4:
                        c = PAL["brass"][2]
                elif glow_mode == "grate":
                    if 1 <= lx <= fw - 2 and 1 <= ly <= fh - 2:
                        if (lx % 2 == 0) and (ly % 3 != 0):
                            vcol = lerp_rgb(PAL["magma"][1], PAL["white_hot"][2], n)
                            c = vcol
                            gc = rgba(vcol)
                        else:
                            c = PAL["iron"][0]
                elif glow_mode == "spirit_veins":
                    cd = crack_noise(lx, ly, seed + (7 if fname in ("front", "back") else 41))
                    if cd < 0.46 and not (edge and fw >= 6):
                        vcol = lerp_rgb(PAL["spirit"][3], PAL["spirit"][1], cd / 0.46)
                        c = vcol
                        gc = rgba(vcol)
                    elif cd < 0.85 and not edge:
                        c = lerp_rgb(c, PAL["spirit"][0], 0.40)
                elif glow_mode == "core":
                    c = lerp_rgb(PAL["white_hot"][1], PAL["white_hot"][3], 0.35 + 0.65 * n)
                    gc = rgba(c)
                elif glow_mode == "eyes":
                    if fname == "front" and fw >= 6 and fh >= 6:
                        ey = fh // 2
                        if ly == ey and (lx in (1, 2, fw - 3, fw - 2)):
                            c = PAL["white_hot"][2]
                            gc = rgba(PAL["magma"][2])
                        elif ly == ey - 1 and (lx in (1, 2, fw - 3, fw - 2)):
                            c = PAL["obsidian"][0]
                base.putpixel((px, py), rgba(c))
                if gc is not None:
                    glow.putpixel((px, py), gc)


class GeoBuilder:
    def __init__(self, tex_w: int = 256, tex_h: int = 256):
        self.tex_w = tex_w
        self.tex_h = tex_h
        self.packer = UVPacker(tex_w, tex_h)
        self.base = Image.new("RGBA", (tex_w, tex_h), (0, 0, 0, 0))
        self.glow = Image.new("RGBA", (tex_w, tex_h), (0, 0, 0, 0))
        self.parts: list[dict[str, Any]] = []
        self._part_map: dict[str, dict[str, Any]] = {}
        self._seed = 1

    def part(self, name: str, pivot: tuple[float, float, float], parent: str | None = None) -> "GeoBuilder":
        p: dict[str, Any] = {"name": name, "pivot": [round(pivot[0], 3), round(pivot[1], 3), round(pivot[2], 3)], "boxes": []}
        if parent:
            p["parent"] = parent
        self.parts.append(p)
        self._part_map[name] = p
        return self

    def box(
        self,
        part_name: str,
        origin: tuple[float, float, float],
        size: tuple[float, float, float],
        tone: str,
        glow_mode: str = "none",
        rotation: tuple[tuple[float, float, float], str, float] | None = None,
        custom_fn: Callable[[str, int, int, int, int], tuple[tuple[int, int, int], tuple[int, int, int, int] | None]] | None = None,
    ) -> "GeoBuilder":
        ox, oy, oz = origin
        sx, sy, sz = size
        u, v = self.packer.alloc(sx, sy, sz)
        paint_box_faces(self.base, self.glow, u, v, sx, sy, sz, tone, seed=self._seed, glow_mode=glow_mode, custom_fn=custom_fn)
        self._seed += 1
        bx: dict[str, Any] = {
            "origin": [round(ox, 3), round(oy, 3), round(oz, 3)],
            "size": [round(sx, 3), round(sy, 3), round(sz, 3)],
            "uv": [u, v],
            "tone": tone,
        }
        if rotation is not None:
            rp, axis, deg = rotation
            bx["rotation"] = [[round(rp[0], 3), round(rp[1], 3), round(rp[2], 3)], axis, round(deg, 2)]
        self._part_map[part_name]["boxes"].append(bx)
        return self

    def save(self, geo_path: Path, tex_path: Path, glow_path: Path) -> dict[str, Any]:
        geo = {"texture_size": [self.tex_w, self.tex_h], "parts": self.parts}
        write_json(geo_path, geo)
        self.base.save(tex_path)
        self.glow.save(glow_path)
        return geo


# ---------------------------------------------------------------------------
# 1C. Six Sculpted 3D Entity Models (Standard MC Space: Y=24 feet, -Y up, -Z forward)
# ---------------------------------------------------------------------------
def build_forge_upper() -> dict[str, Any]:
    """Layer 1: Ash-crusted basalt forge laborer with slag poker & flickering chest slit."""
    g = GeoBuilder()
    g.part("body", (0, 12, 0))
    g.part("head", (0, -12, -0.8), "body")
    g.part("right_arm", (-4.8, -10.2, 0), "body")
    g.part("left_arm", (4.8, -10.2, 0), "body")
    g.part("right_leg", (-2.2, 12, 0))
    g.part("left_leg", (2.2, 12, 0))

    # Hunched basalt torso + glowing ember chest crack + iron belt + dorsal ash hump
    g.box("body", (-4.0, -12.0, -2.5), (8.0, 12.0, 5.0), "basalt_ash", "veins")
    g.box("body", (-1.5, -10.0, -2.9), (3.0, 6.0, 0.8), "ember_dim", "core")
    g.box("body", (-4.4, -2.2, -2.8), (8.8, 2.2, 5.6), "leather", "rivets")
    g.box("body", (-3.2, -11.4, 2.2), (6.4, 6.2, 2.4), "basalt", "ember_rim")

    # Head with scorched ash hood & glowing orange eye slit
    g.box("head", (-3.8, -7.6, -3.8), (7.6, 7.6, 7.6), "basalt_ash", "eyes")
    g.box("head", (-4.1, -8.1, -4.1), (8.2, 2.8, 8.2), "cloth_soot", "none")
    g.box("head", (-4.1, -5.3, 0.2), (8.2, 5.5, 4.1), "cloth_soot", "none")
    # Small jaw mask
    g.box("head", (-3.2, -2.8, -4.15), (6.4, 2.6, 1.0), "iron_rust", "rivets")

    # Right arm w/ single rusted iron pauldron & jagged iron slag poker
    g.box("right_arm", (-3.4, -1.2, -1.8), (3.4, 11.4, 3.6), "basalt_ash", "ember_rim")
    g.box("right_arm", (-4.2, -2.4, -2.4), (4.6, 3.8, 4.8), "iron_rust", "rivets")
    g.box("right_arm", (-2.4, 8.6, -15.5), (1.2, 1.2, 19.5), "iron", "none")
    g.box("right_arm", (-2.7, 7.8, -17.5), (1.8, 2.8, 3.2), "ember_dim", "core")
    g.box("right_arm", (-3.2, 8.6, -19.5), (0.8, 1.2, 2.5), "iron_rust", "none")
    g.box("right_arm", (-1.0, 8.6, -19.5), (0.8, 1.2, 2.5), "iron_rust", "none")

    # Left arm wrapped in soot cloth
    g.box("left_arm", (0.0, -1.2, -1.8), (3.4, 11.4, 3.6), "basalt_ash", "none")
    g.box("left_arm", (-0.2, 4.8, -2.0), (3.8, 4.4, 4.0), "leather", "rivets")

    # Legs
    g.box("right_leg", (-1.9, 0.0, -1.9), (3.8, 12.0, 3.8), "basalt", "ember_rim")
    g.box("right_leg", (-2.1, 8.5, -2.3), (4.2, 3.5, 4.4), "iron_rust", "none")
    g.box("left_leg", (-1.9, 0.0, -1.9), (3.8, 12.0, 3.8), "basalt", "ember_rim")
    g.box("left_leg", (-2.1, 8.5, -2.3), (4.2, 3.5, 4.4), "iron_rust", "none")

    return g.save(MOD_ENT / "forge_upper.geo.json", TEX_ENT / "forge_upper.png", TEX_ENT / "forge_upper_glow.png")


def build_forge_middle() -> dict[str, Any]:
    """Layer 2: Armored molten-iron brute with bellows pack, horned visor helm & glowing warhammer."""
    g = GeoBuilder()
    g.part("body", (0, 10.5, 0))
    g.part("head", (0, -13.0, -0.4), "body")
    g.part("right_arm", (-6.0, -11.0, 0), "body")
    g.part("left_arm", (6.0, -11.0, 0), "body")
    g.part("right_leg", (-2.8, 10.5, 0))
    g.part("left_leg", (2.8, 10.5, 0))

    # Broad riveted iron cuirass + furnace grate belly + brass trim + waist tassets
    g.box("body", (-5.5, -13.0, -3.2), (11.0, 13.0, 6.4), "iron", "rivets")
    g.box("body", (-3.4, -10.4, -3.7), (6.8, 6.4, 0.9), "iron", "grate")
    g.box("body", (-6.0, -2.0, -3.6), (12.0, 3.0, 7.2), "brass", "rivets")
    g.box("body", (-5.8, 0.8, -3.5), (4.8, 4.2, 7.0), "iron", "ember_rim")
    g.box("body", (1.0, 0.8, -3.5), (4.8, 4.2, 7.0), "iron", "ember_rim")
    # Back bellows / slag boiler tank
    g.box("body", (-4.2, -12.0, 3.2), (8.4, 9.2, 3.6), "iron_rust", "veins")
    g.box("body", (-3.0, -14.8, 3.8), (2.2, 3.2, 2.2), "iron", "ember_rim")
    g.box("body", (0.8, -14.8, 3.8), (2.2, 3.2, 2.2), "iron", "ember_rim")

    # Horned iron visor helm
    g.box("head", (-4.2, -8.4, -4.2), (8.4, 8.4, 8.4), "iron", "rivets")
    g.box("head", (-3.5, -5.0, -4.55), (7.0, 1.8, 0.8), "magma", "core")
    g.box("head", (-4.4, -6.2, -4.65), (8.8, 1.2, 0.7), "brass", "none")
    g.box("head", (-6.2, -10.2, -1.6), (2.2, 4.2, 2.2), "horn", "none", ((-5.1, -8.0, -0.5), "z", -22))
    g.box("head", (4.0, -10.2, -1.6), (2.2, 4.2, 2.2), "horn", "none", ((5.1, -8.0, -0.5), "z", 22))
    g.box("head", (-1.0, -10.2, -3.6), (2.0, 2.0, 7.6), "brass", "none")

    # Right arm w/ vented flame pauldron + Forge Warhammer
    g.box("right_arm", (-4.4, -1.5, -2.3), (4.4, 13.0, 4.6), "basalt", "veins")
    g.box("right_arm", (-5.6, -3.2, -3.2), (6.0, 4.8, 6.4), "iron", "rivets")
    g.box("right_arm", (-4.8, -5.2, -2.0), (2.8, 2.4, 4.0), "magma", "core")
    # Heavy Warhammer extending forward (-Z)
    g.box("right_arm", (-3.0, 9.6, -20.5), (1.6, 1.6, 25.0), "iron", "none")
    g.box("right_arm", (-5.6, 6.8, -23.5), (6.8, 7.2, 5.2), "obsidian", "veins")
    g.box("right_arm", (-6.0, 7.5, -22.5), (7.6, 5.8, 3.2), "magma", "core")
    g.box("right_arm", (-5.8, 6.4, -24.0), (7.2, 1.2, 6.2), "brass", "rivets")

    # Left arm w/ vented pauldron & heavy chained gauntlet
    g.box("left_arm", (0.0, -1.5, -2.3), (4.4, 13.0, 4.6), "basalt", "veins")
    g.box("left_arm", (-0.4, -3.2, -3.2), (6.0, 4.8, 6.4), "iron", "rivets")
    g.box("left_arm", (2.0, -5.2, -2.0), (2.8, 2.4, 4.0), "magma", "core")
    g.box("left_arm", (-0.4, 6.5, -2.7), (5.2, 5.5, 5.4), "iron", "rivets")

    # Heavy plated legs
    g.box("right_leg", (-2.4, 0.0, -2.4), (4.8, 13.5, 4.8), "basalt", "none")
    g.box("right_leg", (-2.6, 6.5, -2.8), (5.2, 7.0, 5.4), "iron", "rivets")
    g.box("left_leg", (-2.4, 0.0, -2.4), (4.8, 13.5, 4.8), "basalt", "none")
    g.box("left_leg", (-2.6, 6.5, -2.8), (5.2, 7.0, 5.4), "iron", "rivets")

    return g.save(MOD_ENT / "forge_middle.geo.json", TEX_ENT / "forge_middle.png", TEX_ENT / "forge_middle_glow.png")


def build_forge_deep() -> dict[str, Any]:
    """Layer 3: Towering obsidian-brass juggernaut knight with twin exhaust chimneys & magma greatsword."""
    g = GeoBuilder()
    g.part("body", (0, 9.0, 0))
    g.part("head", (0, -15.0, 0), "body")
    g.part("right_arm", (-7.5, -12.5, 0), "body")
    g.part("left_arm", (7.5, -12.5, 0), "body")
    g.part("right_leg", (-3.5, 9.0, 0))
    g.part("left_leg", (3.5, 9.0, 0))

    # Colossal obsidian cuirass with white-hot core ribcage + layered tassets + twin chimneys on back
    g.box("body", (-7.0, -15.0, -4.0), (14.0, 15.0, 8.0), "obsidian", "veins")
    g.box("body", (-4.2, -12.8, -4.6), (8.4, 8.2, 1.0), "white_hot", "core")
    for ry in (-11.8, -9.2, -6.6):
        g.box("body", (-5.0, ry, -4.95), (10.0, 1.1, 0.9), "brass", "none")
    g.box("body", (-7.6, -1.6, -4.4), (15.2, 3.2, 8.8), "brass", "rivets")
    g.box("body", (-7.4, 1.5, -4.2), (6.0, 5.6, 8.4), "obsidian", "ember_rim")
    g.box("body", (1.4, 1.5, -4.2), (6.0, 5.6, 8.4), "obsidian", "ember_rim")
    # Twin dorsal exhaust chimneys
    g.box("body", (-5.8, -21.5, 3.8), (3.4, 14.5, 3.4), "iron", "rivets")
    g.box("body", (-6.2, -23.0, 3.4), (4.2, 2.0, 4.2), "white_hot", "core")
    g.box("body", (2.4, -21.5, 3.8), (3.4, 14.5, 3.4), "iron", "rivets")
    g.box("body", (2.0, -23.0, 3.4), (4.2, 2.0, 4.2), "white_hot", "core")
    g.box("body", (-2.2, -13.0, 4.0), (4.4, 10.5, 2.2), "obsidian", "veins")

    # Volcanic crown great helm
    g.box("head", (-4.8, -9.6, -4.8), (9.6, 9.6, 9.6), "obsidian", "veins")
    g.box("head", (-3.8, -5.8, -5.15), (7.6, 2.2, 0.9), "white_hot", "core")
    g.box("head", (-5.2, -10.8, -5.2), (10.4, 1.8, 10.4), "brass", "rivets")
    # Crown spikes
    for cx, cz, ch in ((-4.2, -4.2, 4.2), (0, -4.4, 5.6), (4.2, -4.2, 4.2), (-4.2, 3.6, 3.6), (4.2, 3.6, 3.6)):
        g.box("head", (cx - 0.9, -10.8 - ch, cz - 0.9), (1.8, ch, 1.8), "magma" if cx == 0 else "brass", "core" if cx == 0 else "none")

    # Right arm w/ layered winged pauldron & colossal obsidian-magma greatsword
    g.box("right_arm", (-5.5, -2.0, -3.0), (5.5, 15.0, 6.0), "obsidian", "veins")
    g.box("right_arm", (-7.6, -4.2, -4.2), (8.2, 5.6, 8.4), "obsidian", "rivets")
    g.box("right_arm", (-6.8, -6.2, -3.0), (5.6, 2.4, 6.0), "brass", "none")
    g.box("right_arm", (-8.8, -8.5, -1.6), (2.2, 4.8, 3.2), "white_hot", "core", ((-7.5, -4.5, 0), "z", -25))
    # Colossal serrated greatsword
    g.box("right_arm", (-4.2, 11.4, -5.0), (2.2, 2.2, 11.0), "brass", "none")
    g.box("right_arm", (-8.6, 10.0, -7.8), (11.0, 5.0, 3.0), "brass", "rivets")
    g.box("right_arm", (-5.4, 11.3, -34.0), (4.6, 2.4, 26.5), "obsidian", "veins")
    g.box("right_arm", (-3.8, 10.9, -35.5), (1.4, 3.2, 28.0), "white_hot", "core")
    g.box("right_arm", (-4.6, 11.5, -41.5), (3.0, 2.0, 7.5), "obsidian", "core")

    # Left arm w/ heavy shield-gauntlet
    g.box("left_arm", (0.0, -2.0, -3.0), (5.5, 15.0, 6.0), "obsidian", "veins")
    g.box("left_arm", (-0.6, -4.2, -4.2), (8.2, 5.6, 8.4), "obsidian", "rivets")
    g.box("left_arm", (1.2, -6.2, -3.0), (5.6, 2.4, 6.0), "brass", "none")
    g.box("left_arm", (6.6, -8.5, -1.6), (2.2, 4.8, 3.2), "white_hot", "core", ((7.5, -4.5, 0), "z", 25))
    g.box("left_arm", (4.5, 4.5, -4.6), (2.2, 9.5, 9.2), "iron", "grate")

    # Towering spiked greaves
    g.box("right_leg", (-3.0, 0.0, -3.0), (6.0, 15.0, 6.0), "obsidian", "veins")
    g.box("right_leg", (-3.4, 8.5, -3.5), (6.8, 6.5, 7.0), "brass", "rivets")
    g.box("left_leg", (-3.0, 0.0, -3.0), (6.0, 15.0, 6.0), "obsidian", "veins")
    g.box("left_leg", (-3.4, 8.5, -3.5), (6.8, 6.5, 7.0), "brass", "rivets")

    return g.save(MOD_ENT / "forge_deep.geo.json", TEX_ENT / "forge_deep.png", TEX_ENT / "forge_deep_glow.png")


def build_guardian_one() -> dict[str, Any]:
    """Guardian 1: Magma Beast (溶岩獣) — Hulking quadrupedal magma behemoth w/ hinged jaw & tail."""
    g = GeoBuilder()
    g.part("body", (0, 11.5, 0))
    g.part("neck", (0, -2.5, -9.5), "body")
    g.part("head", (0, -1.8, -5.0), "neck")
    g.part("jaw", (0, 2.4, -0.5), "head")
    g.part("front_right_leg", (-6.8, 12.0, -6.5))
    g.part("front_left_leg", (6.8, 12.0, -6.5))
    g.part("back_right_leg", (-6.0, 12.5, 7.2))
    g.part("back_left_leg", (6.0, 12.5, 7.2))
    g.part("tail_base", (0, -1.0, 10.5), "body")
    g.part("tail_mid", (0, 0.0, 6.5), "tail_base")
    g.part("tail_tip", (0, 0.0, 6.0), "tail_mid")

    # Massive arched basalt carapace + magma spine fissure + dorsal obsidian spikes
    g.box("body", (-7.0, -6.2, -10.0), (14.0, 10.5, 11.0), "basalt", "veins")
    g.box("body", (-5.5, -4.8, 0.5), (11.0, 8.6, 10.5), "basalt", "veins")
    g.box("body", (-4.8, -7.0, -9.2), (9.6, 1.8, 10.0), "magma", "core")
    for idx, (zpos, sh, sw) in enumerate([(-8.0, 5.2, 2.8), (-3.5, 6.8, 3.2), (1.5, 5.0, 2.6), (6.0, 4.0, 2.2)]):
        g.box("body", (-sw / 2, -6.8 - sh, zpos), (sw, sh + 1.0, 3.0), "obsidian", "ember_rim" if idx % 2 else "none")
    # Armored shoulder & flank magma vents
    g.box("body", (-8.6, -5.2, -9.2), (2.2, 6.4, 8.2), "obsidian", "grate")
    g.box("body", (6.4, -5.2, -9.2), (2.2, 6.4, 8.2), "obsidian", "grate")

    # Muscular neck
    g.box("neck", (-4.5, -4.2, -5.5), (9.0, 7.4, 6.5), "basalt", "veins")
    g.box("neck", (-2.0, -5.6, -4.0), (4.0, 2.0, 4.5), "magma", "core")

    # Horned draconic-hound skull
    g.box("head", (-5.0, -4.8, -7.8), (10.0, 6.6, 8.2), "obsidian", "eyes")
    g.box("head", (-3.8, -3.2, -12.6), (7.6, 4.4, 5.4), "basalt", "veins")
    # Glowing nostrils & cheek ridges
    g.box("head", (-2.8, -2.6, -12.9), (1.4, 1.2, 0.8), "white_hot", "core")
    g.box("head", (1.4, -2.6, -12.9), (1.4, 1.2, 0.8), "white_hot", "core")
    # Swept obsidian horns
    g.box("head", (-6.2, -7.8, -2.5), (2.4, 4.2, 6.2), "horn", "ember_rim", ((-5.0, -4.0, -1.5), "x", 24))
    g.box("head", (3.8, -7.8, -2.5), (2.4, 4.2, 6.2), "horn", "ember_rim", ((5.0, -4.0, -1.5), "x", 24))

    # Hinged lower jaw glowing white-hot inside
    g.box("jaw", (-3.6, -0.4, -11.4), (7.2, 2.8, 11.4), "basalt", "none")
    g.box("jaw", (-2.8, -1.0, -10.5), (5.6, 1.0, 8.8), "white_hot", "core")
    for tx in (-2.9, -1.0, 1.5):
        g.box("jaw", (tx, -2.1, -10.6), (1.1, 1.6, 1.1), "horn", "none")

    # 4 muscular quadrupedal legs with jagged obsidian claws
    for pname, lw, lh in [
        ("front_right_leg", 4.6, 12.0), ("front_left_leg", 4.6, 12.0),
        ("back_right_leg", 4.2, 11.5), ("back_left_leg", 4.2, 11.5),
    ]:
        g.box(pname, (-lw / 2, -1.0, -lw / 2), (lw, lh - 1.5, lw), "basalt", "veins")
        g.box(pname, (-lw / 2 - 0.3, lh - 4.2, -lw / 2 - 0.4), (lw + 0.6, 4.2, lw + 0.6), "obsidian", "ember_rim")
        # Front claws
        for cx in (-lw * 0.34, 0.0, lw * 0.34):
            g.box(pname, (cx - 0.45, lh - 1.8, -lw / 2 - 2.0), (0.9, 1.8, 2.0), "magma", "core")

    # Segmented molten-veined spiky tail
    g.box("tail_base", (-3.0, -2.8, 0.0), (6.0, 5.2, 7.0), "basalt", "veins")
    g.box("tail_base", (-1.0, -4.6, 1.8), (2.0, 2.2, 3.2), "magma", "core")
    g.box("tail_mid", (-2.2, -2.1, 0.0), (4.4, 4.0, 6.5), "obsidian", "veins")
    g.box("tail_mid", (-0.8, -3.9, 1.8), (1.6, 2.0, 2.8), "magma", "core")
    g.box("tail_tip", (-1.6, -1.6, 0.0), (3.2, 3.2, 5.8), "magma", "core")
    g.box("tail_tip", (-2.6, -0.8, 3.2), (5.2, 1.6, 3.2), "obsidian", "ember_rim")

    return g.save(MOD_ENT / "forge_guardian_one.geo.json", TEX_ENT / "forge_guardian_one.png", TEX_ENT / "forge_guardian_one_glow.png")


def build_guardian_two() -> dict[str, Any]:
    """Guardian 2: Ancient Blacksmith Spirit (古代の鍛冶師の霊) — Hovering smith specter w/ halo & sledge."""
    g = GeoBuilder()
    g.part("body", (0, 8.0, 0))
    g.part("head", (0, -14.5, 0), "body")
    g.part("mantle_front", (0, 0.0, -3.4), "body")
    g.part("mantle_back", (0, 0.0, 3.4), "body")
    g.part("mantle_left", (5.2, 0.0, 0), "body")
    g.part("mantle_right", (-5.2, 0.0, 0), "body")
    g.part("right_arm", (-6.8, -12.0, 0), "body")
    g.part("left_arm", (6.8, -12.0, 0), "body")

    # Soot-dark forge apron & exposed cyan-gold spirit furnace chest
    g.box("body", (-5.8, -14.5, -3.6), (11.6, 14.5, 7.2), "cloth_soot", "spirit_veins")
    g.box("body", (-3.6, -12.2, -4.1), (7.2, 7.6, 0.9), "spirit", "core")
    g.box("body", (-4.4, -12.8, -4.45), (8.8, 1.2, 0.8), "brass", "rivets")
    g.box("body", (-4.4, -5.6, -4.45), (8.8, 1.2, 0.8), "brass", "rivets")
    g.box("body", (-6.4, -1.5, -4.0), (12.8, 2.8, 8.0), "brass", "rivets")

    # Floating tattered ember-hemmed cloak ribbons (no legs)
    g.box("mantle_front", (-4.8, 0.0, -0.6), (9.6, 11.5, 1.2), "leather", "ember_rim")
    g.box("mantle_front", (-3.2, 11.0, -0.5), (6.4, 4.2, 1.0), "cloth_soot", "ember_rim")
    g.box("mantle_back", (-6.0, 0.0, -0.6), (12.0, 14.0, 1.4), "cloth_soot", "spirit_veins")
    g.box("mantle_left", (-0.6, 0.0, -3.4), (1.4, 12.2, 6.8), "cloth_soot", "ember_rim")
    g.box("mantle_right", (-0.8, 0.0, -3.4), (1.4, 12.2, 6.8), "cloth_soot", "ember_rim")

    # Hooded horned iron smith mask with blazing cyan-gold eyes
    g.box("head", (-4.4, -8.8, -4.4), (8.8, 8.8, 8.8), "cloth_soot", "spirit_veins")
    g.box("head", (-3.8, -7.8, -4.85), (7.6, 7.6, 1.2), "iron", "rivets")
    g.box("head", (-2.6, -5.2, -5.15), (2.0, 1.4, 0.6), "spirit", "core")
    g.box("head", (0.6, -5.2, -5.15), (2.0, 1.4, 0.6), "spirit", "core")
    # Master-smith crown horns
    g.box("head", (-6.4, -12.6, -1.2), (2.4, 5.2, 2.4), "brass", "none", ((-5.2, -8.5, 0), "z", -20))
    g.box("head", (4.0, -12.6, -1.2), (2.4, 5.2, 2.4), "brass", "none", ((5.2, -8.5, 0), "z", 20))

    # Right arm w/ colossal rune-etched Spectral Forge Sledgehammer
    g.box("right_arm", (-4.4, -1.6, -2.4), (4.4, 13.2, 4.8), "cloth_soot", "spirit_veins")
    g.box("right_arm", (-6.2, -3.8, -3.6), (6.6, 5.2, 7.2), "iron", "rivets")
    g.box("right_arm", (-3.2, 10.2, -23.5), (1.8, 1.8, 30.0), "iron", "spirit_veins")
    g.box("right_arm", (-6.6, 6.2, -27.5), (8.6, 9.2, 6.8), "obsidian", "spirit_veins")
    g.box("right_arm", (-7.1, 7.0, -26.2), (9.6, 7.6, 4.2), "spirit", "core")
    g.box("right_arm", (-7.0, 5.8, -28.0), (9.4, 1.4, 7.8), "brass", "rivets")

    # Left arm w/ massive anvil-plate pauldron & floating spectral forge flame orb
    g.box("left_arm", (0.0, -1.6, -2.4), (4.4, 13.2, 4.8), "cloth_soot", "spirit_veins")
    g.box("left_arm", (-0.6, -4.4, -4.4), (8.6, 5.8, 8.8), "iron", "rivets")
    g.box("left_arm", (1.2, -6.2, -3.0), (6.0, 2.0, 6.0), "brass", "none")
    g.box("left_arm", (1.2, 11.4, -4.2), (3.8, 3.8, 3.8), "spirit", "core")

    # Floating forged-iron & cyan-gold rune wheel halo framed ABOVE the smith's horned head
    g.part("halo", (0, -21.5, 5.8), "body")
    for i in range(12):
        a = i * math.tau / 12
        hx, hy = math.cos(a) * 11.8, math.sin(a) * 11.8
        g.box("halo", (hx - 1.4, hy - 1.4, -0.7), (2.8, 2.8, 1.4), "brass" if i % 2 == 0 else "spirit", "core" if i % 2 else "none")
    for i in range(4):
        a = i * math.tau / 4
        hx, hy = math.cos(a) * 11.8, math.sin(a) * 11.8
        g.box("halo", (hx - 1.8, hy - 1.8, -0.9), (3.6, 3.6, 1.8), "white_hot", "core")
    g.box("halo", (-11.6, -0.8, -0.5), (23.2, 1.6, 1.0), "iron", "none")
    g.box("halo", (-0.8, -11.6, -0.5), (1.6, 23.2, 1.0), "iron", "none")

    return g.save(MOD_ENT / "forge_guardian_two.geo.json", TEX_ENT / "forge_guardian_two.png", TEX_ENT / "forge_guardian_two_glow.png")


def build_furnace_heart() -> dict[str, Any]:
    """Final Boss: Heart of the Furnace (炉の心臓) — Pulsing living furnace w/ 2 rings & 4 orbiting weapons."""
    g = GeoBuilder()
    g.part("crucible", (0, 6.0, 0))
    g.part("core", (0, 0.0, 0), "crucible")
    g.part("ring_outer", (0, 0.0, 0), "crucible")
    g.part("ring_inner", (0, 0.0, 0), "crucible")
    g.part("weapon_1", (-18.0, -2.0, -10.0), "crucible")
    g.part("weapon_2", (18.0, -2.0, -10.0), "crucible")
    g.part("weapon_3", (-16.0, 6.0, 11.0), "crucible")
    g.part("weapon_4", (16.0, 6.0, 11.0), "crucible")

    # Ribbed obsidian-iron-brass furnace cage, upper crown chimney, lower magma funnel
    for sx in (-8.5, 6.5):
        for sz in (-8.5, 6.5):
            g.box("crucible", (sx, -11.0, sz), (2.4, 22.0, 2.4), "iron", "rivets")
    g.box("crucible", (-10.0, -12.0, -10.0), (20.0, 3.2, 20.0), "obsidian", "rivets")
    g.box("crucible", (-10.8, -12.8, -10.8), (21.6, 1.4, 21.6), "brass", "none")
    g.box("crucible", (-9.0, 9.0, -9.0), (18.0, 3.4, 18.0), "obsidian", "rivets")
    g.box("crucible", (-5.5, 12.2, -5.5), (11.0, 4.6, 11.0), "iron", "ember_rim")
    g.box("crucible", (-2.6, 16.5, -2.6), (5.2, 4.0, 5.2), "magma", "core")
    # Upper chimney crown + 4 towering exhaust spires
    g.box("crucible", (-6.2, -17.5, -6.2), (12.4, 5.8, 12.4), "iron", "grate")
    for cx in (-7.2, 4.8):
        for cz in (-7.2, 4.8):
            g.box("crucible", (cx, -24.0, cz), (2.4, 12.5, 2.4), "brass", "none")
            g.box("crucible", (cx - 0.3, -25.6, cz - 0.3), (3.0, 2.0, 3.0), "white_hot", "core")
    # Dorsal bellows fins
    for sx in (-12.5, 9.5):
        g.box("crucible", (sx, -7.5, 2.0), (3.0, 14.0, 6.2), "obsidian", "veins")

    # Beating faceted white-gold & crimson Heart Core inside the cage
    g.box("core", (-5.6, -5.6, -5.6), (11.2, 11.2, 11.2), "crimson", "core")
    g.box("core", (-4.0, -7.4, -4.0), (8.0, 14.8, 8.0), "white_hot", "core")
    g.box("core", (-7.4, -3.6, -3.6), (14.8, 7.2, 7.2), "magma", "core")
    g.box("core", (-3.6, -3.6, -7.4), (7.2, 7.2, 14.8), "magma", "core")

    # Outer obsidian-brass rune ring (12 segments)
    for i in range(12):
        a = i * math.tau / 12
        rx, rz = math.cos(a) * 16.5, math.sin(a) * 16.5
        g.box("ring_outer", (rx - 2.2, -1.2, rz - 2.2), (4.4, 2.4, 4.4), "brass" if i % 3 == 0 else "obsidian", "ember_rim" if i % 2 else "none")
    # Inner ember ring (8 segments)
    for i in range(8):
        a = i * math.tau / 8
        rx, rz = math.cos(a) * 12.2, math.sin(a) * 12.2
        g.box("ring_inner", (rx - 1.4, -1.0, rz - 1.4), (2.8, 2.0, 2.8), "magma", "core")

    # 4 distinct forged weapons orbiting the furnace
    # weapon_1 & weapon_2: Greatswords
    for wn in ("weapon_1", "weapon_2"):
        g.box(wn, (-0.9, -12.0, -0.9), (1.8, 7.0, 1.8), "brass", "none")
        g.box(wn, (-3.8, -5.2, -1.2), (7.6, 2.0, 2.4), "brass", "rivets")
        g.box(wn, (-1.8, -3.4, -0.9), (3.6, 16.0, 1.8), "obsidian", "veins")
        g.box(wn, (-0.7, -3.0, -1.1), (1.4, 17.5, 2.2), "white_hot", "core")
    # weapon_3: Forge Warhammer
    g.box("weapon_3", (-0.9, -10.0, -0.9), (1.8, 18.0, 1.8), "iron", "none")
    g.box("weapon_3", (-4.4, 7.5, -3.0), (8.8, 6.0, 6.0), "obsidian", "veins")
    g.box("weapon_3", (-4.8, 8.2, -1.8), (9.6, 4.6, 3.6), "magma", "core")
    # weapon_4: Molten Spear
    g.box("weapon_4", (-0.7, -14.0, -0.7), (1.4, 24.0, 1.4), "iron", "none")
    g.box("weapon_4", (-2.0, 8.5, -1.4), (4.0, 6.5, 2.8), "brass", "rivets")
    g.box("weapon_4", (-1.1, 14.5, -0.9), (2.2, 7.5, 1.8), "white_hot", "core")

    return g.save(MOD_ENT / "furnace_heart.geo.json", TEX_ENT / "furnace_heart.png", TEX_ENT / "furnace_heart_glow.png")


# ---------------------------------------------------------------------------
# 1D. Two 3D Volcanic Weapons + 3D Volcanic Armor
# ---------------------------------------------------------------------------
def make_weapons() -> tuple[dict[str, Any], dict[str, Any]]:
    """Generate 64x64 weapon atlases + animated ember strips + full 3D item JSONs."""

    def make_weapon_atlas(name: str, seed: int) -> None:
        mat = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
        # Quadrant tiles (each 16x16 in atlas, mapped 0..16 in MC item UV space via *0.25)
        tiles = [
            (0, 0, "obsidian", "veins"),
            (16, 0, "basalt", "rivets"),
            (32, 0, "brass", "none"),
            (48, 0, "leather", "none"),
            (0, 16, "iron", "rivets"),
            (16, 16, "obsidian", "none"),
            (32, 16, "magma", "core"),
            (48, 16, "white_hot", "core"),
        ]
        for tx, ty, tone, mode in tiles:
            p0, p1, p2, p3 = PAL[tone]
            for y in range(16):
                for x in range(16):
                    n = noise2d(x, y, seed + tx + ty)
                    c = lerp_rgb(p0, p2, 0.25 + n * 0.65)
                    if mode == "veins":
                        cd = crack_noise(x, y, seed + tx * 3 + ty)
                        if cd < 0.42:
                            c = lerp_rgb(PAL["white_hot"][2], PAL["magma"][1], cd / 0.42)
                        elif cd < 0.78:
                            c = lerp_rgb(c, PAL["magma"][0], 0.45)
                    elif mode == "rivets" and (x in (2, 13) and y in (2, 13)):
                        c = PAL["brass"][2]
                    elif mode == "core":
                        c = lerp_rgb(p1, p3, 0.35 + n * 0.65)
                    elif x in (0, 15) or y in (0, 15):
                        c = lerp_rgb(c, p0, 0.4)
                    mat.putpixel((tx + x, ty + y), rgba(c))
        mat.save(TEX_ITEM / f"{name}.png")

        fx = Image.new("RGBA", (32, 32 * 8), (0, 0, 0, 0))
        for fi in range(8):
            ph = fi * math.tau / 8
            fr = Image.new("RGBA", (32, 32))
            for y in range(32):
                for x in range(32):
                    # Organic molten plasma flow (no candy-cane stripes!)
                    u = (x / 32.0) * math.tau
                    v_a = (y / 32.0) * math.tau
                    w = (
                        math.sin(u + 0.6 * math.cos(v_a - ph)) * 0.4
                        + math.cos(v_a * 2 + 0.5 * math.sin(u + ph) - ph) * 0.35
                        + math.sin(u * 2 + v_a + ph * 2) * 0.25
                    ) * 0.5 + 0.5
                    # Brighter incandescent heart near center horizontally
                    core_bias = max(0.0, 1.0 - abs(x - 15.5) / 16.0) * 0.45
                    c = lerp_rgb(PAL["magma"][1], PAL["white_hot"][3], min(1.0, w * 0.72 + core_bias))
                    fr.putpixel((x, y), rgba(c))
            fx.paste(fr, (0, fi * 32))
        fx.save(TEX_ITEM / f"{name}_anim.png")
        write_json(TEX_ITEM / f"{name}_anim.png.mcmeta", {"animation": {"frametime": 2, "interpolate": True}})

    make_weapon_atlas("volcano_greathammer", 701)
    make_weapon_atlas("volcano_magma_blade", 709)

    def elem(a: list[float], b: list[float], tex: str, uv: list[float], rot: dict[str, Any] | None = None, glow: bool = False) -> dict[str, Any]:
        e: dict[str, Any] = {
            "from": a, "to": b,
            "faces": {f: {"uv": uv, "texture": tex} for f in ("up", "down", "north", "south", "east", "west")},
        }
        if rot:
            e["rotation"] = rot
        if glow:
            e["forge_data"] = {"block_light": 13, "sky_light": 13}
        return e

    # Tile UVs in 0..16 coordinate space matching the 64x64 quadrants (4x4 grid of 16x16 tiles)
    UV_OBS_V = [0.2, 0.2, 3.8, 3.8]
    UV_BAS = [4.2, 0.2, 7.8, 3.8]
    UV_BRASS = [8.2, 0.2, 11.8, 3.8]
    UV_LEATH = [12.2, 0.2, 15.8, 3.8]
    UV_IRON = [0.2, 4.2, 3.8, 7.8]
    UV_FX = [0.2, 0.2, 15.8, 15.8]

    # 1. Volcano Greathammer (Cataclysm-style twin-faced molten anvil hammer)
    hammer = {
        "parent": "minecraft:block/block",
        "textures": {
            "mat": "solarion:item/volcano_greathammer",
            "fx": "solarion:item/volcano_greathammer_anim",
            "particle": "#mat",
        },
        "display": {
            "gui": {"rotation": [12, -20, -40], "translation": [-0.5, -1.2, 0], "scale": [0.35, 0.35, 0.35]},
            "ground": {"rotation": [0, 0, 12], "translation": [0, 6.2, 0], "scale": [0.40, 0.40, 0.40]},
            "fixed": {"rotation": [0, 180, 0], "translation": [0, -1.2, 0], "scale": [0.42, 0.42, 0.42]},
            "firstperson_righthand": {"rotation": [-8, -95, 6], "translation": [2.2, 2.2, -4.0], "scale": [0.54, 0.54, 0.54]},
            "firstperson_lefthand": {"rotation": [-8, -95, 6], "translation": [2.2, 2.2, -4.0], "scale": [0.54, 0.54, 0.54]},
            "thirdperson_righthand": {"rotation": [0, -90, 0], "translation": [0, 9.5, 1.2], "scale": [0.85, 0.85, 0.85]},
            "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 9.5, 1.2], "scale": [0.85, 0.85, 0.85]},
        },
        "elements": [
            # Spiked pommel + molten gem
            elem([6.6, -12.8, 6.6], [9.4, -10.8, 9.4], "#mat", UV_BRASS),
            elem([7.2, -14.6, 7.2], [8.8, -12.8, 8.8], "#fx", UV_FX, glow=True),
            # Wrapped leather & brass-banded haft
            elem([7.1, -10.8, 7.1], [8.9, 12.2, 8.9], "#mat", UV_LEATH),
            elem([6.7, -5.0, 6.7], [9.3, -3.8, 9.3], "#mat", UV_BRASS),
            elem([6.7, 2.4, 6.7], [9.3, 3.6, 9.3], "#mat", UV_BRASS),
            elem([6.5, 9.4, 6.5], [9.5, 11.2, 9.5], "#mat", UV_IRON),
            # Horned collar & anvil cheek guards
            elem([5.6, 11.0, 5.2], [10.4, 13.8, 10.8], "#mat", UV_BRASS),
            elem([6.4, 13.2, 3.8], [9.6, 22.8, 12.2], "#mat", UV_IRON),
            # Inner incandescent molten hammer core
            elem([2.8, 14.2, 4.8], [13.2, 21.8, 11.2], "#fx", UV_FX, glow=True),
            # Twin heavy basalt-obsidian anvil strike blocks (left & right)
            elem([-1.8, 13.0, 3.6], [4.6, 23.0, 12.4], "#mat", UV_OBS_V),
            elem([11.4, 13.0, 3.6], [17.8, 23.0, 12.4], "#mat", UV_OBS_V),
            # Recessed striking faces w/ brass rims
            elem([-2.6, 14.0, 4.6], [-1.6, 22.0, 11.4], "#mat", UV_BRASS),
            elem([17.6, 14.0, 4.6], [18.6, 22.0, 11.4], "#mat", UV_BRASS),
            # Molten vein rings bridging across the faces
            elem([-2.8, 17.2, 5.8], [18.8, 18.8, 10.2], "#fx", UV_FX, glow=True),
            # Crown ridge & angled obsidian horns
            elem([5.8, 22.8, 5.2], [10.2, 25.4, 10.8], "#mat", UV_BAS),
            elem([6.8, 25.2, 6.6], [9.2, 29.0, 9.4], "#fx", UV_FX, glow=True),
            elem([2.0, 22.0, 6.4], [5.8, 25.0, 9.6], "#mat", UV_BRASS, {"origin": [5.8, 23.0, 8.0], "axis": "z", "angle": 22.5}),
            elem([10.2, 22.0, 6.4], [14.0, 25.0, 9.6], "#mat", UV_BRASS, {"origin": [10.2, 23.0, 8.0], "axis": "z", "angle": -22.5}),
        ],
    }
    write_json(MOD_ITEM / "volcano_greathammer.json", hammer)

    # 2. Volcano Magma Blade (serrated obsidian-brass greatsword with blazing heat fuller)
    blade = {
        "parent": "minecraft:block/block",
        "textures": {
            "mat": "solarion:item/volcano_magma_blade",
            "fx": "solarion:item/volcano_magma_blade_anim",
            "particle": "#mat",
        },
        "display": {
            "gui": {"rotation": [10, -18, -42], "translation": [-0.6, -0.8, 0], "scale": [0.32, 0.32, 0.32]},
            "ground": {"rotation": [0, 0, 10], "translation": [0, 6.8, 0], "scale": [0.38, 0.38, 0.38]},
            "fixed": {"rotation": [0, 180, 0], "translation": [0, -1.6, 0], "scale": [0.42, 0.42, 0.42]},
            "firstperson_righthand": {"rotation": [-4, -98, 3], "translation": [2.0, 3.0, -4.4], "scale": [0.56, 0.56, 0.56]},
            "firstperson_lefthand": {"rotation": [-4, -98, 3], "translation": [2.0, 3.0, -4.4], "scale": [0.56, 0.56, 0.56]},
            "thirdperson_righthand": {"rotation": [0, -90, 0], "translation": [0, 10.2, 1.0], "scale": [0.88, 0.88, 0.88]},
            "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 10.2, 1.0], "scale": [0.88, 0.88, 0.88]},
        },
        "elements": [
            # Pommel + glowing ember jewel
            elem([6.6, -12.2, 6.6], [9.4, -9.8, 9.4], "#mat", UV_BRASS),
            elem([7.2, -13.6, 7.2], [8.8, -12.0, 8.8], "#fx", UV_FX, glow=True),
            # Grip + brass ribs
            elem([7.0, -9.8, 7.0], [9.0, 1.0, 9.0], "#mat", UV_LEATH),
            elem([6.7, -6.5, 6.7], [9.3, -5.6, 9.3], "#mat", UV_BRASS),
            elem([6.7, -2.5, 6.7], [9.3, -1.6, 9.3], "#mat", UV_BRASS),
            # Furnace-grate crossguard + swept horns
            elem([4.2, 1.0, 5.8], [11.8, 5.8, 10.2], "#mat", UV_IRON),
            elem([5.8, 1.8, 5.5], [10.2, 5.0, 10.5], "#fx", UV_FX, glow=True),
            elem([0.2, 2.2, 6.6], [4.6, 5.0, 9.4], "#mat", UV_BRASS, {"origin": [4.6, 3.6, 8.0], "axis": "z", "angle": -22.5}),
            elem([11.4, 2.2, 6.6], [15.8, 5.0, 9.4], "#mat", UV_BRASS, {"origin": [11.4, 3.6, 8.0], "axis": "z", "angle": 22.5}),
            # Broad obsidian greatsword body
            elem([4.6, 5.8, 7.2], [11.4, 21.8, 8.8], "#mat", UV_OBS_V),
            elem([5.6, 21.6, 7.3], [10.4, 27.6, 8.7], "#mat", UV_OBS_V),
            elem([6.8, 27.4, 7.5], [9.2, 31.2, 8.5], "#fx", UV_FX, glow=True),
            # Blazing central fuller core
            elem([6.9, 5.6, 6.95], [9.1, 27.2, 9.05], "#fx", UV_FX, glow=True),
            # Serrated brass-iron side edge teeth
            elem([3.6, 8.0, 7.55], [4.8, 10.4, 8.45], "#mat", UV_BRASS),
            elem([11.2, 8.0, 7.55], [12.4, 10.4, 8.45], "#mat", UV_BRASS),
            elem([3.8, 13.5, 7.55], [4.8, 16.0, 8.45], "#mat", UV_BRASS),
            elem([11.2, 13.5, 7.55], [12.2, 16.0, 8.45], "#mat", UV_BRASS),
            elem([4.0, 19.0, 7.55], [4.9, 21.0, 8.45], "#fx", UV_FX, glow=True),
            elem([11.1, 19.0, 7.55], [12.0, 21.0, 8.45], "#fx", UV_FX, glow=True),
        ],
    }
    write_json(MOD_ITEM / "volcano_magma_blade.json", blade)

    return hammer, blade


def make_armor() -> dict[str, Any]:
    """Generate 3D Volcano Armor .geo.json, 256x256 base+glow, fallback layer_1/2, and 4 32x32 icons."""
    g = GeoBuilder()
    g.part("head", (0, 0, 0))
    g.part("body", (0, 0, 0))
    g.part("right_arm", (-5, 2, 0))
    g.part("left_arm", (5, 2, 0))
    g.part("right_leg", (-1.9, 12, 0))
    g.part("left_leg", (1.9, 12, 0))

    # Horned basalt-steel great helm w/ recessed forge-slit visor & stepped flame crest
    g.box("head", (-4.6, -8.8, -4.6), (9.2, 9.2, 9.2), "obsidian", "rivets")
    g.box("head", (-4.8, -8.9, -4.8), (9.6, 1.8, 9.6), "brass", "none")
    g.box("head", (-3.8, -5.2, -5.0), (7.6, 1.8, 0.8), "magma", "core")
    g.box("head", (-1.1, -11.4, -4.2), (2.2, 3.0, 8.6), "magma", "core")
    g.box("head", (-0.8, -13.2, -2.0), (1.6, 2.2, 6.2), "white_hot", "core")
    # Anchored swept obsidian horns emerging cleanly from helmet temples
    g.box("head", (-6.0, -9.8, -1.2), (2.4, 3.6, 2.4), "horn", "none", ((-4.4, -7.2, 0), "z", -24))
    g.box("head", (-7.1, -12.4, -0.4), (1.6, 3.2, 1.6), "horn", "ember_rim", ((-5.4, -9.2, 0.4), "z", -14))
    g.box("head", (3.6, -9.8, -1.2), (2.4, 3.6, 2.4), "horn", "none", ((4.4, -7.2, 0), "z", 24))
    g.box("head", (5.5, -12.4, -0.4), (1.6, 3.2, 1.6), "horn", "ember_rim", ((5.4, -9.2, 0.4), "z", 14))

    # Layered obsidian-iron cuirass w/ furnace-grate chest core & twin dorsal exhaust vents
    g.box("body", (-4.6, -0.4, -2.6), (9.2, 12.6, 5.2), "obsidian", "veins")
    g.box("body", (-3.0, 1.4, -3.15), (6.0, 5.2, 0.9), "iron", "grate")
    g.box("body", (-4.8, 9.2, -2.9), (9.6, 2.8, 5.8), "brass", "rivets")
    # Twin dorsal exhaust stacks mounted cleanly on upper back (below head!)
    g.box("body", (-3.8, 1.6, 2.6), (2.5, 6.8, 2.2), "iron", "rivets")
    g.box("body", (-4.0, 0.5, 2.4), (2.9, 1.4, 2.6), "brass", "ember_rim")
    g.box("body", (1.3, 1.6, 2.6), (2.5, 6.8, 2.2), "iron", "rivets")
    g.box("body", (1.1, 0.5, 2.4), (2.9, 1.4, 2.6), "brass", "ember_rim")
    g.box("body", (-1.5, 3.4, 2.6), (3.0, 3.8, 1.0), "magma", "core")

    # Pauldrons & heavy gauntlets
    g.box("right_arm", (-3.6, -2.4, -2.6), (4.8, 12.8, 5.2), "obsidian", "rivets")
    g.box("right_arm", (-4.4, -3.2, -3.0), (5.8, 4.2, 6.0), "brass", "rivets")
    g.box("right_arm", (-3.8, 6.6, -2.9), (5.2, 4.0, 5.8), "iron", "ember_rim")

    g.box("left_arm", (-1.2, -2.4, -2.6), (4.8, 12.8, 5.2), "obsidian", "rivets")
    g.box("left_arm", (-1.4, -3.2, -3.0), (5.8, 4.2, 6.0), "brass", "rivets")
    g.box("left_arm", (-1.4, 6.6, -2.9), (5.2, 4.0, 5.8), "iron", "ember_rim")

    # Articulated tassets, knee guards & iron-shod sabatons with glowing heel spurs
    for pname in ("right_leg", "left_leg"):
        g.box(pname, (-2.3, -0.4, -2.3), (4.6, 12.6, 4.6), "obsidian", "veins")
        g.box(pname, (-2.6, 3.6, -2.9), (5.2, 3.0, 1.2), "brass", "rivets")
        g.box(pname, (-2.5, 8.2, -2.7), (5.0, 4.2, 5.6), "iron", "rivets")
        g.box(pname, (-1.0, 10.0, 2.6), (2.0, 1.8, 1.4), "magma", "core")

    geo = g.save(MOD_ARMOR / "volcano_armor_3d.geo.json", TEX_ARMOR / "volcano_armor_3d.png", TEX_ARMOR / "volcano_armor_3d_glow.png")

    # Standard fallback 64x32 armor layer_1 & layer_2 textures
    for fname in ("volcano_armor_layer_1.png", "volcano_armor_layer_2.png"):
        la = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
        ld = ImageDraw.Draw(la)
        ld.rectangle((0, 0, 63, 31), fill=rgba(PAL["obsidian"][1], 255))
        ld.rectangle((0, 0, 63, 3), fill=rgba(PAL["brass"][2], 255))
        for x in range(8, 64, 16):
            ld.line((x, 4, x, 30), fill=rgba(PAL["magma"][1], 255), width=1)
        la.save(TEX_ARMOR / fname)

    # 4 crisp 32x32 armor inventory icons
    icons = {}
    def icon_file(name: str) -> None:
        write_json(MOD_ITEM / f"{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"solarion:item/{name}"}})

    # Helmet
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.polygon([(7, 25), (6, 12), (11, 7), (21, 7), (26, 12), (25, 25), (20, 27), (12, 27)], fill=rgba(PAL["obsidian"][1]), outline=rgba(PAL["obsidian"][0]))
    d.polygon([(6, 12), (2, 5), (7, 4), (10, 9)], fill=rgba(PAL["horn"][2]), outline=rgba(PAL["obsidian"][0]))
    d.polygon([(26, 12), (30, 5), (25, 4), (22, 9)], fill=rgba(PAL["horn"][2]), outline=rgba(PAL["obsidian"][0]))
    d.rectangle((14, 3, 18, 9), fill=rgba(PAL["magma"][2]), outline=rgba(PAL["brass"][2]))
    d.rectangle((9, 15, 23, 19), fill=rgba(PAL["magma"][2]), outline=rgba(PAL["brass"][1]))
    d.line((10, 17, 22, 17), fill=rgba(PAL["white_hot"][3]), width=1)
    im.save(TEX_ITEM / "volcano_helmet.png"); icon_file("volcano_helmet"); icons["volcano_helmet"] = im

    # Chestplate
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.polygon([(3, 8), (11, 5), (16, 9), (21, 5), (29, 8), (27, 17), (23, 15), (23, 27), (9, 27), (9, 15), (5, 17)], fill=rgba(PAL["obsidian"][1]), outline=rgba(PAL["obsidian"][0]))
    d.rectangle((12, 12, 20, 20), fill=rgba(PAL["iron"][0]), outline=rgba(PAL["brass"][2]))
    for rx in (14, 16, 18):
        d.line((rx, 13, rx, 19), fill=rgba(PAL["magma"][2]), width=1)
    d.line((5, 9, 11, 6), fill=rgba(PAL["brass"][2]), width=2)
    d.line((21, 6, 27, 9), fill=rgba(PAL["brass"][2]), width=2)
    d.rectangle((9, 24, 23, 27), fill=rgba(PAL["brass"][1]), outline=rgba(PAL["obsidian"][0]))
    im.save(TEX_ITEM / "volcano_chestplate.png"); icon_file("volcano_chestplate"); icons["volcano_chestplate"] = im

    # Leggings
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.polygon([(7, 5), (25, 5), (26, 28), (18, 28), (16, 15), (14, 28), (6, 28)], fill=rgba(PAL["obsidian"][1]), outline=rgba(PAL["obsidian"][0]))
    d.rectangle((7, 5, 25, 9), fill=rgba(PAL["brass"][1]), outline=rgba(PAL["obsidian"][0]))
    d.rectangle((6, 17, 14, 21), fill=rgba(PAL["brass"][2]), outline=rgba(PAL["obsidian"][0]))
    d.rectangle((18, 17, 26, 21), fill=rgba(PAL["brass"][2]), outline=rgba(PAL["obsidian"][0]))
    d.line((10, 10, 10, 27), fill=rgba(PAL["magma"][2]), width=1)
    d.line((22, 10, 22, 27), fill=rgba(PAL["magma"][2]), width=1)
    im.save(TEX_ITEM / "volcano_leggings.png"); icon_file("volcano_leggings"); icons["volcano_leggings"] = im

    # Boots
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    for ox in (4, 17):
        d.polygon([(ox, 11), (ox + 8, 11), (ox + 9, 22), (ox + 12, 24), (ox + 12, 27), (ox, 27)], fill=rgba(PAL["obsidian"][1]), outline=rgba(PAL["obsidian"][0]))
        d.rectangle((ox, 11, ox + 8, 14), fill=rgba(PAL["brass"][2]), outline=rgba(PAL["obsidian"][0]))
        d.rectangle((ox + 1, 22, ox + 4, 25), fill=rgba(PAL["magma"][2]))
    im.save(TEX_ITEM / "volcano_boots.png"); icon_file("volcano_boots"); icons["volcano_boots"] = im

    return {"geo": geo, "icons": icons}


# ---------------------------------------------------------------------------
# 1E. Equipment Upgrade Workbench (3D Model + 2x GUI Theme + Trait Badges)
# ---------------------------------------------------------------------------
def make_upgrade_bench() -> dict[str, Any]:
    # 4 block textures
    top = Image.new("RGBA", (16, 16))
    side = Image.new("RGBA", (16, 16))
    anvil = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            n = noise2d(x, y, 41)
            r = math.hypot(x - 7.5, y - 7.5)
            # Top rune-ring tempering face
            if x in (0, 15) or y in (0, 15):
                tc = PAL["brass"][2] if (x + y) % 2 else PAL["obsidian"][0]
            elif abs(r - 5.2) < 0.72:
                tc = lerp_rgb(PAL["magma"][1], PAL["white_hot"][2], 0.55 + 0.45 * n)
            else:
                tc = lerp_rgb(PAL["iron"][0], PAL["iron"][2], 0.25 + n * 0.6)
            top.putpixel((x, y), rgba(tc))

            # Side basalt/brass plinth
            sc = PAL["brass"][1] if y in (0, 15) else PAL["iron"][2] if x in (1, 14) else lerp_rgb(PAL["basalt"][0], PAL["basalt"][2], n * 0.78)
            side.putpixel((x, y), rgba(sc))

            # Heavy hammered anvil iron
            ac = PAL["iron"][3] if y == 0 else lerp_rgb(PAL["iron"][0], PAL["iron"][2], 0.22 + n * 0.65)
            if (x == 3 or x == 12) and y in (3, 12):
                ac = PAL["brass"][2]
            anvil.putpixel((x, y), rgba(ac))
    top.save(TEX_BLK / "forge_upgrade_bench_top.png")
    side.save(TEX_BLK / "forge_upgrade_bench_side.png")
    anvil.save(TEX_BLK / "forge_upgrade_bench_anvil.png")

    hearth = Image.new("RGBA", (16, 16 * 8))
    for fi in range(8):
        p = fi * math.tau / 8
        fr = Image.new("RGBA", (16, 16))
        for y in range(16):
            for x in range(16):
                w = 0.5 + 0.5 * math.sin(x * 0.6 + p) * math.cos(y * 0.5)
                if x % 4 == 0:
                    c = PAL["iron"][0]
                else:
                    c = lerp_rgb(PAL["magma"][1], PAL["white_hot"][3], 0.3 + 0.7 * w)
                fr.putpixel((x, y), rgba(c))
        hearth.paste(fr, (0, fi * 16))
    hearth.save(TEX_BLK / "forge_upgrade_bench_hearth.png")
    write_json(TEX_BLK / "forge_upgrade_bench_hearth.png.mcmeta", {"animation": {"frametime": 3, "interpolate": True}})

    def box(a: list[float], b: list[float], tex: str, glow: bool = False) -> dict[str, Any]:
        e: dict[str, Any] = {
            "from": a, "to": b,
            "faces": {f: {"texture": tex} for f in ("up", "down", "north", "south", "east", "west")},
        }
        if glow:
            e["forge_data"] = {"block_light": 14, "sky_light": 14}
        return e

    bench_model = {
        "parent": "minecraft:block/block",
        "textures": {
            "top": "solarion:block/forge_upgrade_bench_top",
            "side": "solarion:block/forge_upgrade_bench_side",
            "anvil": "solarion:block/forge_upgrade_bench_anvil",
            "hearth": "solarion:block/forge_upgrade_bench_hearth",
            "particle": "#side",
        },
        "elements": [
            # Stepped basalt-brass plinth base
            box([0, 0, 0], [16, 3, 16], "#side"),
            # Glowing magma hearth trough underneath
            box([2, 3, 2], [14, 9, 14], "#hearth", glow=True),
            # Heavy corner iron legs
            box([1, 3, 1], [4, 11, 4], "#anvil"),
            box([12, 3, 1], [15, 11, 4], "#anvil"),
            box([1, 3, 12], [4, 11, 15], "#anvil"),
            box([12, 3, 12], [15, 11, 15], "#anvil"),
            # Rune-ring forge deck
            box([0.5, 10, 0.5], [15.5, 13, 15.5], "#top"),
            # Sculpted heavy iron anvil w/ horn on top
            box([4, 13, 4], [12, 16, 12], "#anvil"),
            box([2, 14, 5], [14, 16, 11], "#anvil"),
            box([0.2, 14.5, 6.2], [2.5, 15.8, 9.8], "#anvil"),
            # Side quench crucible basin
            box([12.2, 13, 11.2], [15.4, 15.6, 15.0], "#side"),
            box([12.7, 15.0, 11.7], [14.9, 15.7, 14.5], "#hearth", glow=True),
        ],
    }
    write_json(BS_DIR / "forge_upgrade_bench.json", {"variants": {"": {"model": "solarion:block/forge_upgrade_bench"}}})
    write_json(MOD_BLK / "forge_upgrade_bench.json", bench_model)
    write_json(MOD_ITEM / "forge_upgrade_bench.json", {"parent": "solarion:block/forge_upgrade_bench"})

    # 2x GUI Theme (388x380, exact BenchScreen dimensions for drop-in compatibility)
    size = (388, 380)
    panel = Image.new("RGBA", size, (0, 0, 0, 0))
    light = Image.new("RGBA", size, (0, 0, 0, 0))
    icons = Image.new("RGBA", size, (0, 0, 0, 0))
    pd = ImageDraw.Draw(panel)
    ld = ImageDraw.Draw(light)
    idraw = ImageDraw.Draw(icons)

    def cut(drw: ImageDraw.ImageDraw, x: int, y: int, w: int, h: int, k: int, fill: Any, edge: Any = None) -> None:
        x1, y1 = x + w - 1, y + h - 1
        drw.polygon([(x + k, y), (x1 - k, y), (x1, y + k), (x1, y1 - k), (x1 - k, y1), (x + k, y1), (x, y1 - k), (x, y + k)], fill=fill, outline=edge)

    # Outer hammered iron/brass beveled frame
    for k, col in enumerate([
        PAL["obsidian"][0], PAL["iron"][0], PAL["brass"][2], PAL["brass"][0],
        PAL["basalt"][1], PAL["basalt"][0], PAL["iron"][1], (26, 18, 22),
    ]):
        cut(pd, k, k, 388 - 2 * k, 380 - 2 * k, 16 - k, rgba(col))

    # Inner dark volcanic furnace texture w/ subtle magma radial glow behind the anvil pedestal
    rng = random.Random(884)
    for y in range(10, 370):
        for x in range(10, 378):
            if (x < 16 or x > 371) and (y < 16 or y > 363):
                continue
            glow_f = max(0.0, 1.0 - math.hypot((x - 194) * 0.72, y - 96) / 138.0)
            n = rng.uniform(-2.0, 2.0) + 1.4 * math.sin(x * 0.14 + y * 0.08)
            r = clamp(28 + n + 46 * glow_f)
            g = clamp(18 + n + 18 * glow_f)
            b = clamp(22 + n + 6 * glow_f)
            panel.putpixel((x, y), (r, g, b, 255))

    # Brass corner brackets & glowing forge rivets
    for sx in (1, -1):
        for sy in (1, -1):
            def pt(x: int, y: int) -> tuple[int, int]:
                return (x if sx == 1 else 387 - x, y if sy == 1 else 379 - y)
            pd.line([pt(10, 68), pt(10, 24), pt(24, 10), pt(68, 10)], fill=rgba(PAL["brass"][2]), width=2)
            pd.ellipse([pt(12, 12)[0] - 4, pt(12, 12)[1] - 4, pt(12, 12)[0] + 4, pt(12, 12)[1] + 4], fill=rgba(PAL["magma"][2]), outline=rgba(PAL["brass"][3]))

    # Header banner plate
    cut(pd, 106, 12, 176, 22, 5, rgba(PAL["obsidian"][1]), rgba(PAL["brass"][2]))
    pd.ellipse((114, 19, 122, 27), fill=rgba(PAL["magma"][2]), outline=rgba(PAL["brass"][3]))
    pd.ellipse((266, 19, 274, 27), fill=rgba(PAL["magma"][2]), outline=rgba(PAL["brass"][3]))

    # Left molten heat reservoir tank (x=28..48, y=42..154)
    cut(pd, 26, 38, 26, 118, 6, rgba(PAL["iron"][0]), rgba(PAL["brass"][2]))
    cut(pd, 30, 42, 18, 110, 3, rgba((18, 10, 14)), rgba(PAL["obsidian"][0]))
    for y in range(48, 150, 12):
        pd.line((25, y, 29, y), fill=rgba(PAL["brass"][2]), width=1)
    # Filled lava glow layer inside tank
    for y in range(56, 150):
        t = (150 - y) / 94.0
        col = lerp_rgb(PAL["magma"][0], PAL["white_hot"][2], 0.35 + 0.65 * (1.0 - t))
        ld.line((32, y, 45, y), fill=rgba(col, 245))
    ld.line((32, 56, 45, 56), fill=rgba(PAL["white_hot"][3]), width=2)

    # Central equipment pedestal slot (x=86..126, y=68..108)
    cut(pd, 82, 64, 48, 48, 6, rgba(PAL["brass"][0]), rgba(PAL["brass"][2]))
    cut(pd, 86, 68, 40, 40, 4, rgba((20, 14, 18)), rgba(PAL["magma"][1]))
    # Material & catalyst slots below
    for sx in (152, 198):
        cut(pd, sx - 2, 118, 36, 36, 4, rgba(PAL["iron"][0]), rgba(PAL["brass"][1]))
        cut(pd, sx, 120, 32, 32, 2, rgba((24, 18, 22)), rgba(PAL["basalt"][2]))

    # Horizontal forging conduit joining pedestal to 3 milestone Trait Sockets on right
    cut(pd, 132, 82, 108, 12, 3, rgba(PAL["obsidian"][0]), rgba(PAL["brass"][1]))
    ld.rectangle((136, 85, 234, 90), fill=rgba(PAL["magma"][2], 240))
    ld.line((136, 87, 234, 87), fill=rgba(PAL["white_hot"][3]), width=2)

    # 3 branching Trait Choice Sockets (milestone traits)
    trait_centers = [(274, 58), (326, 88), (274, 118)]
    for cx, cy in trait_centers:
        pd.line((238, 88, cx, cy), fill=rgba(PAL["brass"][1]), width=4)
        ld.line((238, 88, cx, cy), fill=rgba(PAL["magma"][2], 220), width=2)
        pd.ellipse((cx - 22, cy - 22, cx + 22, cy + 22), fill=rgba(PAL["obsidian"][1]), outline=rgba(PAL["brass"][2]), width=3)
        ld.ellipse((cx - 19, cy - 19, cx + 19, cy + 19), outline=rgba(PAL["white_hot"][2], 220), width=2)

    # Slot hint outlines in icons.png
    idraw.rectangle((96, 78, 116, 98), outline=rgba(PAL["brass"][2], 140), width=2)
    idraw.polygon([(168, 126), (178, 136), (168, 146), (158, 136)], outline=rgba(PAL["magma"][2], 140))
    idraw.ellipse((206, 126, 222, 144), outline=rgba(PAL["white_hot"][2], 140))

    # Player inventory inset (matching BenchScreen 4x9 grid)
    cut(pd, 25, 196, 338, 126, 7, rgba((16, 12, 16)), rgba(PAL["brass"][1]))
    cut(pd, 25, 328, 338, 32, 5, rgba((16, 12, 16)), rgba(PAL["brass"][1]))
    for row in range(4):
        for col in range(9):
            x = 32 + 36 * col
            y = 202 + 36 * row + (8 if row == 3 else 0)
            cut(pd, x, y, 36, 36, 3, rgba(PAL["obsidian"][0]), rgba(PAL["brass"][2] if row == 3 else PAL["iron"][1]))
            cut(pd, x + 2, y + 2, 32, 32, 2, rgba((34, 24, 28) if row != 3 else (46, 30, 32)))

    panel.save(TEX_GUI_UPG / "panel.png")
    light.save(TEX_GUI_UPG / "light.png")
    icons.save(TEX_GUI_UPG / "icons.png")

    # 5 crisp 24x24 trait icons sheet (120x24): Attack, Defense, Mana Cost, Cooldown, Area/Range
    traits = Image.new("RGBA", (120, 24), (0, 0, 0, 0))
    td = ImageDraw.Draw(traits)
    for i in range(5):
        ox = i * 24
        td.ellipse((ox + 1, 1, ox + 22, 22), fill=rgba(PAL["obsidian"][1]), outline=rgba(PAL["brass"][2]), width=2)
    # 0: Attack (crossed magma sword)
    td.line((5, 18, 18, 5), fill=rgba(PAL["white_hot"][2]), width=3)
    td.line((6, 11, 13, 18), fill=rgba(PAL["brass"][2]), width=2)
    # 1: Defense (iron heater shield)
    td.polygon([(36, 5), (43, 8), (42, 15), (36, 20), (30, 15), (29, 8)], fill=rgba(PAL["iron"][2]), outline=rgba(PAL["brass"][3]))
    td.line((36, 7, 36, 18), fill=rgba(PAL["magma"][2]), width=2)
    # 2: Mana Cost (cyan crystal droplet)
    td.polygon([(60, 4), (66, 13), (63, 19), (57, 19), (54, 13)], fill=rgba(PAL["spirit"][2]), outline=rgba(PAL["white_hot"][3]))
    # 3: Cooldown (golden hourglass)
    td.polygon([(78, 5), (90, 5), (84, 12), (90, 19), (78, 19), (84, 12)], fill=rgba(PAL["magma"][2]), outline=rgba(PAL["brass"][3]))
    # 4: Area / Range (expanding concentric molten rings)
    td.ellipse((100, 4, 116, 20), outline=rgba(PAL["magma"][2]), width=2)
    td.ellipse((104, 8, 112, 16), outline=rgba(PAL["white_hot"][3]), width=2)
    td.point((108, 12), fill=rgba(PAL["white_hot"][3]))
    traits.save(TEX_GUI_UPG / "traits.png")

    theme_json = {
        "panel": "solarion:textures/gui/forge_upgrade/panel.png",
        "light": "solarion:textures/gui/forge_upgrade/light.png",
        "icons": "solarion:textures/gui/forge_upgrade/icons.png",
        "traits": "solarion:textures/gui/forge_upgrade/traits.png",
        "size": [194, 190],
        "heatTank": [15, 21, 9, 55],
        "equipmentSlot": [43, 34],
        "materialSlot": [76, 60],
        "catalystSlot": [99, 60],
        "traitSockets": [[137, 29], [163, 44], [137, 59]],
        "palette": {
            "title": "FFE3A4",
            "rim": "FFC166",
            "heatLow": "D64A12",
            "heatHigh": "FFF2AE",
            "background": "1A1216",
        },
        "traitIcons": {"attack": 0, "defense": 1, "mana_cost": 2, "cooldown": 3, "range": 4},
    }
    write_json(ASSETS / "volcano_upgrade_theme.json", theme_json)

    return {"model": bench_model, "panel": panel, "light": light, "icons": icons, "traits": traits}


# ---------------------------------------------------------------------------
# 1F. Boss Bar Themes (forge/* and furnace/*)
# ---------------------------------------------------------------------------
def make_boss_bars() -> dict[str, dict[str, Image.Image]]:
    out: dict[str, dict[str, Image.Image]] = {}

    # Guardians: forge/horns.png (80x40), forge/anvil.png (28x13), forge/magma.png (192x10)
    horns = Image.new("RGBA", (80, 40), (0, 0, 0, 0))
    lw = Image.new("RGBA", (40, 40), (0, 0, 0, 0))
    ld = ImageDraw.Draw(lw)
    ld.polygon([(39, 15), (14, 7), (4, 10), (14, 16), (39, 21)], fill=rgba(PAL["obsidian"][1]), outline=rgba(PAL["brass"][2]))
    ld.polygon([(39, 20), (16, 20), (7, 26), (20, 27), (39, 25)], fill=rgba(PAL["iron"][1]), outline=rgba(PAL["brass"][1]))
    ld.polygon([(34, 16), (29, 20), (34, 24), (39, 20)], fill=rgba(PAL["magma"][2]), outline=rgba(PAL["white_hot"][3]))
    ld.line((10, 10, 36, 17), fill=rgba(PAL["magma"][2]), width=1)
    horns.paste(lw, (0, 0))
    horns.paste(lw.transpose(Image.FLIP_LEFT_RIGHT), (40, 0))
    horns.save(TEX_BOSS_FORGE / "horns.png")

    anvil = Image.new("RGBA", (28, 13), (0, 0, 0, 0))
    ad = ImageDraw.Draw(anvil)
    ad.polygon([(3, 3), (25, 3), (22, 6), (19, 6), (21, 11), (7, 11), (9, 6), (6, 6)], fill=rgba(PAL["iron"][2]), outline=rgba(PAL["brass"][2]))
    ad.line((11, 5, 17, 5), fill=rgba(PAL["white_hot"][2]), width=1)
    ad.point((14, 7), fill=rgba(PAL["magma"][2]))
    anvil.save(TEX_BOSS_FORGE / "anvil.png")

    magma = Image.new("RGBA", (192, 10))
    for x in range(192):
        w = 0.5 + 0.5 * math.sin(x * math.tau / 48.0)
        w2 = 0.5 + 0.5 * math.cos(x * math.tau / 20.0)
        for y in range(10):
            dy = abs(y - 4.5) / 4.5
            if dy < 0.35:
                c = lerp_rgb(PAL["magma"][2], PAL["white_hot"][3], 0.4 + 0.6 * w)
            elif dy < 0.72:
                c = lerp_rgb(PAL["magma"][1], PAL["magma"][2], w2)
            else:
                c = lerp_rgb(PAL["magma"][0], PAL["magma"][1], w)
            magma.putpixel((x, y), rgba(c))
    magma.save(TEX_BOSS_FORGE / "magma.png")
    out["forge"] = {"ends": horns, "center": anvil, "fill": magma}

    # Final Boss: furnace/crown.png (80x40), furnace/heart.png (28x13), furnace/core.png (192x10)
    crown = Image.new("RGBA", (80, 40), (0, 0, 0, 0))
    cl = Image.new("RGBA", (40, 40), (0, 0, 0, 0))
    cd = ImageDraw.Draw(cl)
    cd.polygon([(39, 13), (12, 4), (3, 9), (14, 15), (39, 19)], fill=rgba(PAL["brass"][1]), outline=rgba(PAL["white_hot"][2]))
    cd.polygon([(39, 18), (8, 17), (1, 20), (10, 24), (39, 23)], fill=rgba(PAL["obsidian"][1]), outline=rgba(PAL["magma"][2]))
    cd.polygon([(39, 22), (14, 28), (6, 35), (22, 31), (39, 26)], fill=rgba(PAL["brass"][0]), outline=rgba(PAL["brass"][2]))
    cd.polygon([(33, 15), (27, 20), (33, 25), (39, 20)], fill=rgba(PAL["white_hot"][3]), outline=rgba(PAL["crimson"][2]))
    crown.paste(cl, (0, 0))
    crown.paste(cl.transpose(Image.FLIP_LEFT_RIGHT), (40, 0))
    crown.save(TEX_BOSS_FURN / "crown.png")

    heart = Image.new("RGBA", (28, 13), (0, 0, 0, 0))
    hd = ImageDraw.Draw(heart)
    hd.ellipse((5, 0, 22, 12), outline=rgba(PAL["brass"][2]), width=2)
    hd.polygon([(14, 1), (19, 6), (14, 11), (9, 6)], fill=rgba(PAL["crimson"][2]), outline=rgba(PAL["white_hot"][3]))
    hd.polygon([(14, 3), (16, 6), (14, 9), (12, 6)], fill=rgba(PAL["white_hot"][3]))
    hd.line((0, 6, 5, 6), fill=rgba(PAL["brass"][2]), width=1)
    hd.line((22, 6, 27, 6), fill=rgba(PAL["brass"][2]), width=1)
    heart.save(TEX_BOSS_FURN / "heart.png")

    core = Image.new("RGBA", (192, 10))
    for x in range(192):
        w = 0.5 + 0.5 * math.sin(x * math.tau / 32.0)
        w2 = 0.5 + 0.5 * math.sin(x * math.tau / 16.0 + 1.0)
        for y in range(10):
            dy = abs(y - 4.5) / 4.5
            if dy < 0.30:
                c = lerp_rgb(PAL["white_hot"][2], PAL["white_hot"][3], w)
            elif dy < 0.65:
                c = lerp_rgb(PAL["crimson"][2], PAL["magma"][2], 0.4 + 0.6 * w2)
            else:
                c = lerp_rgb(PAL["crimson"][0], PAL["magma"][0], w)
            core.putpixel((x, y), rgba(c))
    core.save(TEX_BOSS_FURN / "core.png")
    out["furnace"] = {"ends": crown, "center": heart, "fill": core}
    return out


# ---------------------------------------------------------------------------
# Software 3D Renderer: Renders REAL .geo.json & JSON block/weapon models with textures!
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


def sample_avg_color(tex: Image.Image, glow: Image.Image | None, x0: int, y0: int, w: int, h: int) -> tuple[tuple[int, int, int], bool]:
    """Sample texture patch with crisp center/dominant bias so metallic/magma shading reads clearly."""
    arr = np.asarray(tex.crop((max(0, x0), max(0, y0), min(tex.width, x0 + max(1, w)), min(tex.height, y0 + max(1, h)))))
    if arr.size == 0:
        return ((120, 120, 120), False)
    rgb = arr[..., :3].reshape(-1, 3)
    al = arr[..., 3].reshape(-1)
    mask = al > 16
    if not np.any(mask):
        return ((40, 40, 48), False)
    c = tuple(int(v) for v in rgb[mask].mean(axis=0))
    is_glow = False
    if glow is not None:
        ga = np.asarray(glow.crop((max(0, x0), max(0, y0), min(glow.width, x0 + max(1, w)), min(glow.height, y0 + max(1, h)))))
        if ga.size > 0:
            gm = ga[..., 3].reshape(-1) > 20
            if np.any(gm) and np.count_nonzero(gm) >= max(1, len(gm) // 5):
                gc = tuple(int(v) for v in ga[..., :3].reshape(-1, 3)[gm].mean(axis=0))
                c = lerp_rgb(c, gc, 0.72)
                is_glow = True
    return (c, is_glow)


def render_textured_quads(
    canvas: Image.Image,
    quads: list[tuple[list[tuple[float, float, float]], Image.Image, tuple[int, int, int, int], bool]],
    cx: float,
    cy: float,
    scale: float,
    yaw_deg: float,
    pitch_deg: float = 12.0,
) -> None:
    """Painters-algorithm textured quad rasterizer with crisp pixel-art face detail."""
    yaw = math.radians(yaw_deg)
    pitch = math.radians(pitch_deg)
    cyaw, syaw = math.cos(yaw), math.sin(yaw)
    cp, sp = math.cos(pitch), math.sin(pitch)

    def proj(p: tuple[float, float, float]) -> tuple[float, float, float]:
        x, y, z = p
        # Rotate around Y (model -Z is front -> yaw=0 looks at front)
        xr = x * cyaw + z * syaw
        zr = -x * syaw + z * cyaw
        # Pitch around X
        yr = y * cp - zr * sp
        zf = y * sp + zr * cp
        return (cx + xr * scale, cy + yr * scale, zf)

    # Light vector from front-top-left
    lx, ly, lz = -0.35, -0.78, -0.52
    ll = math.sqrt(lx * lx + ly * ly + lz * lz)
    lx, ly, lz = lx / ll, ly / ll, lz / ll

    draw_list = []
    for pts3, patch, _uv, is_glow in quads:
        pts2 = [proj(p) for p in pts3]
        # Screen-space backface check is skipped for thin blades/wings, use depth sort
        depth = sum(p[2] for p in pts2) / 4.0
        # Compute world-space normal for directional shading
        ax, ay, az = pts3[1][0] - pts3[0][0], pts3[1][1] - pts3[0][1], pts3[1][2] - pts3[0][2]
        bx, by, bz = pts3[2][0] - pts3[0][0], pts3[2][1] - pts3[0][1], pts3[2][2] - pts3[0][2]
        nx, ny, nz = ay * bz - az * by, az * bx - ax * bz, ax * by - ay * bx
        nl = math.sqrt(nx * nx + ny * ny + nz * nz)
        if nl > 1e-6:
            nx, ny, nz = nx / nl, ny / nl, nz / nl
        dot = abs(nx * lx + ny * ly + nz * lz)
        shade = 1.08 if is_glow else (0.58 + 0.50 * dot)
        draw_list.append((depth, pts2, patch, shade, is_glow))

    # Draw far-to-near (larger zf is further in our screen projection where -Z is front)
    draw_list.sort(key=lambda item: -item[0])

    d = ImageDraw.Draw(canvas)
    W, H = canvas.size
    for _, pts2, patch, shade, is_glow in draw_list:
        p0, p1, p2, p3 = pts2
        xs = [p[0] for p in pts2]
        ys = [p[1] for p in pts2]
        if max(xs) < 0 or min(xs) >= W or max(ys) < 0 or min(ys) >= H:
            continue
        area = abs(0.5 * ((p1[0] - p0[0]) * (p2[1] - p0[1]) - (p2[0] - p0[0]) * (p1[1] - p0[1]))
                   + 0.5 * ((p2[0] - p0[0]) * (p3[1] - p0[1]) - (p3[0] - p0[0]) * (p2[1] - p0[1])))
        if area < 0.8:
            continue
        # Subdivide quad cleanly into pixel-art tiles using bilinear interp when visible
        pw, ph = patch.size
        steps_u = min(pw, max(1, int(math.ceil(math.hypot(p1[0] - p0[0], p1[1] - p0[1]) / 1.8))))
        steps_v = min(ph, max(1, int(math.ceil(math.hypot(p3[0] - p0[0], p3[1] - p0[1]) / 1.8))))
        arr = patch.load()
        if steps_u <= 1 and steps_v <= 1:
            col = arr[pw // 2, ph // 2]
            if col[3] > 20:
                fc = (clamp(col[0] * shade), clamp(col[1] * shade), clamp(col[2] * shade), 255)
                d.polygon([(p[0], p[1]) for p in pts2], fill=fc)
            continue

        def bilerp(u: float, v: float) -> tuple[float, float]:
            tx = (1 - u) * p0[0] + u * p1[0]
            ty = (1 - u) * p0[1] + u * p1[1]
            bx = (1 - u) * p3[0] + u * p2[0]
            by = (1 - u) * p3[1] + u * p2[1]
            return ((1 - v) * tx + v * bx, (1 - v) * ty + v * by)

        for iv in range(steps_v):
            v0, v1 = iv / steps_v, (iv + 1) / steps_v
            py_i = min(ph - 1, int(((iv + 0.5) / steps_v) * ph))
            for iu in range(steps_u):
                u0, u1 = iu / steps_u, (iu + 1) / steps_u
                px_i = min(pw - 1, int(((iu + 0.5) / steps_u) * pw))
                col = arr[px_i, py_i]
                if col[3] <= 20:
                    continue
                fc = (clamp(col[0] * shade), clamp(col[1] * shade), clamp(col[2] * shade), 255)
                d.polygon([bilerp(u0, v0), bilerp(u1, v0), bilerp(u1, v1), bilerp(u0, v1)], fill=fc)
        # Subtle crisp dark edge for silhouette clarity (never flat monochrome!)
        ec = (255, 198, 128, 160) if is_glow else (14, 10, 14, 165)
        d.line([(p0[0], p0[1]), (p1[0], p1[1]), (p2[0], p2[1]), (p3[0], p3[1]), (p0[0], p0[1])], fill=ec, width=1)


def geo_to_quads(
    geo: dict[str, Any],
    base_tex: Image.Image,
    glow_tex: Image.Image,
    pose: dict[str, tuple[float, float, float]] | None = None,
    y_shift: float = 0.0,
) -> list[tuple[list[tuple[float, float, float]], Image.Image, tuple[int, int, int, int], bool]]:
    """Build textured 3D quads directly from a .geo.json hierarchy with optional joint rotations (deg)."""
    pose = pose or {}
    part_map = {p["name"]: p for p in geo["parts"]}
    # Precompute composite texture (base + emissive glow composited nicely)
    comp = base_tex.copy()
    comp.alpha_composite(glow_tex)

    def apply_chain(pname: str, pt: tuple[float, float, float]) -> tuple[float, float, float]:
        chain = []
        cur = pname
        while cur:
            chain.append(cur)
            cur = part_map[cur].get("parent")
        # Transform from local child coordinates to world model space
        px, py, pz = pt
        for name in chain:
            p = part_map[name]
            pvx, pvy, pvz = p["pivot"]
            rx, ry, rz = pose.get(name, (0.0, 0.0, 0.0))
            lx, ly, lz = rot_axis((px, py, pz), (0.0, 0.0, 0.0), "z", rz)
            lx, ly, lz = rot_axis((lx, ly, lz), (0.0, 0.0, 0.0), "y", ry)
            lx, ly, lz = rot_axis((lx, ly, lz), (0.0, 0.0, 0.0), "x", rx)
            px, py, pz = lx + pvx, ly + pvy, lz + pvz
        return (px, py + y_shift, pz)

    quads = []
    for p in geo["parts"]:
        pname = p["name"]
        for bx in p["boxes"]:
            ox, oy, oz = bx["origin"]
            sx, sy, sz = bx["size"]
            u, v = bx["uv"]
            wi, hi, di = max(1, int(math.ceil(sx))), max(1, int(math.ceil(sy))), max(1, int(math.ceil(sz)))
            x0, y0, z0 = ox, oy, oz
            x1, y1, z1 = ox + sx, oy + sy, oz + sz
            rot = bx.get("rotation")

            def xform(pt: tuple[float, float, float]) -> tuple[float, float, float]:
                if rot:
                    rp, ax, deg = rot
                    pt = rot_axis(pt, tuple(rp), ax, deg)
                return apply_chain(pname, pt)

            face_defs = [
                ([(x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0)], (u + di, v + di, wi, hi)),          # front (-Z)
                ([(x1, y0, z1), (x0, y0, z1), (x0, y1, z1), (x1, y1, z1)], (u + 2 * di + wi, v + di, wi, hi)), # back (+Z)
                ([(x0, y0, z1), (x0, y0, z0), (x0, y1, z0), (x0, y1, z1)], (u, v + di, di, hi)),               # right (-X)
                ([(x1, y0, z0), (x1, y0, z1), (x1, y1, z1), (x1, y1, z0)], (u + di + wi, v + di, di, hi)),     # left (+X)
                ([(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)], (u + di, v, wi, di)),               # top (-Y)
                ([(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], (u + di + wi, v, wi, di)),          # bottom (+Y)
            ]
            for pts, (fu, fv, fw, fh) in face_defs:
                patch = comp.crop((fu, fv, min(comp.width, fu + fw), min(comp.height, fv + fh)))
                gp = glow_tex.crop((fu, fv, min(glow_tex.width, fu + fw), min(glow_tex.height, fv + fh)))
                is_glow = np.any(np.asarray(gp)[..., 3] > 20) if gp.width and gp.height else False
                quads.append(([xform(pt) for pt in pts], patch, (fu, fv, fw, fh), is_glow))
    return quads


def item_json_to_quads(
    model: dict[str, Any],
    tex_map: dict[str, Image.Image],
    pivot_center: tuple[float, float, float] = (8.0, 8.0, 8.0),
) -> list[tuple[list[tuple[float, float, float]], Image.Image, tuple[int, int, int, int], bool]]:
    """Convert a Minecraft block/item JSON model (Y-up!) to our Y-down software renderer coords."""
    quads = []
    for e in model["elements"]:
        x0, y0, z0 = e["from"]
        x1, y1, z1 = e["to"]
        rot = e.get("rotation")
        is_glow = bool(e.get("forge_data", {}).get("block_light", 0) >= 10)
        faces = e["faces"]

        def xf(p: tuple[float, float, float]) -> tuple[float, float, float]:
            if rot:
                p = rot_axis(p, tuple(rot["origin"]), rot["axis"], float(rot["angle"]))
            return (p[0] - pivot_center[0], -(p[1] - pivot_center[1]), p[2] - pivot_center[2])

        fdefs = [
            ("north", [(x0, y1, z0), (x1, y1, z0), (x1, y0, z0), (x0, y0, z0)]),
            ("south", [(x1, y1, z1), (x0, y1, z1), (x0, y0, z1), (x1, y0, z1)]),
            ("west",  [(x0, y1, z1), (x0, y1, z0), (x0, y0, z0), (x0, y0, z1)]),
            ("east",  [(x1, y1, z0), (x1, y1, z1), (x1, y0, z1), (x1, y0, z0)]),
            ("up",    [(x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0)]),
            ("down",  [(x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1)]),
        ]
        for fname, pts in fdefs:
            if fname not in faces:
                continue
            finfo = faces[fname]
            tkey = finfo["texture"]
            tex = tex_map.get(tkey) or tex_map[next(iter(tex_map))]
            if "uv" in finfo:
                u0, v0, u1, v1 = finfo["uv"]
                tw, th = tex.size
                sx0 = clamp(u0 / 16.0 * tw, 0, tw - 1)
                sy0 = clamp(v0 / 16.0 * th, 0, th - 1)
                sx1 = clamp(u1 / 16.0 * tw, sx0 + 1, tw)
                sy1 = clamp(v1 / 16.0 * th, sy0 + 1, th)
                patch = tex.crop((sx0, sy0, sx1, sy1))
            else:
                patch = tex
            quads.append(([xf(p) for p in pts], patch, (0, 0, patch.width, patch.height), is_glow))
    return quads


def make_card_canvas(w: int, h: int, title: str, subtitle: str = "") -> tuple[Image.Image, ImageDraw.ImageDraw]:
    canvas = Image.new("RGBA", (w, h), (16, 11, 14, 255))
    d = ImageDraw.Draw(canvas)
    for gx in range(0, w, 40):
        d.line((gx, 0, gx, h), fill=(26, 18, 20, 255))
    for gy in range(0, h, 40):
        d.line((0, gy, w, gy), fill=(26, 18, 20, 255))
    f_title = load_font(22)
    f_sub = load_font(13)
    d.rectangle((0, 0, w, 56), fill=(28, 16, 18, 255))
    d.line((0, 56, w, 56), fill=rgba(PAL["brass"][2]), width=2)
    d.text((20, 8), title, font=f_title, fill=rgba(PAL["white_hot"][2]))
    if subtitle:
        d.text((20, 35), subtitle, font=f_sub, fill=rgba(PAL["basalt_ash"][3]))
    return canvas, d


def draw_panel_box(d: ImageDraw.ImageDraw, x0: int, y0: int, x1: int, y1: int, label: str, font: ImageFont.ImageFont) -> None:
    d.rounded_rectangle((x0, y0, x1, y1), radius=8, fill=(24, 16, 19, 245), outline=rgba(PAL["brass"][1]), width=2)
    d.text((x0 + 12, y0 + 8), label, font=font, fill=rgba(PAL["white_hot"][2]))


def save_preview(canvas: Image.Image, filename: str) -> None:
    for out_dir in (PREV_BUILD, PREV_ART):
        canvas.save(out_dir / filename)


# ---------------------------------------------------------------------------
# Preview Sheet Generators (6 Complete Sheets)
# ---------------------------------------------------------------------------
def render_blocks_and_materials_preview(blk: dict[str, Image.Image], mats: dict[str, Image.Image], bars: dict[str, dict[str, Image.Image]]) -> None:
    canvas, d = make_card_canvas(
        1420, 820,
        "火山の鍛冶場 — 火山・螺旋・中心炉・溶岩ブロック & 素材 & ボスバー",
        "All 10 architectural/lava blocks (3D isometric), 6 multi-tone materials, boss bar themes & spiral cross-section palette",
    )
    f_sec = load_font(15)
    f_sm = load_font(12)

    draw_panel_box(d, 20, 70, 1400, 385, "火山・螺旋・中心炉・溶岩ブロック（10種 Isometric 3D）", f_sec)
    blk_list = [
        ("volcano_basalt", "火山玄武岩"), ("volcano_scoria", "火山噴滓(発光)"),
        ("volcano_spiral_brick", "螺旋煉瓦"), ("volcano_spiral_curb", "螺旋縁石"),
        ("volcano_anchor_pedestal", "召喚台座"), ("furnace_casing", "炉外殻鉄板"),
        ("furnace_grate", "炉鉄格子(発光)"), ("furnace_core_block", "炉心ブロック"),
        ("volcano_glass", "煙火山ガラス"), ("volcano_lava_still", "火山溶岩(動)"),
    ]
    for idx, (key, jp) in enumerate(blk_list):
        col, row = idx % 5, idx // 5
        cx = 158 + col * 272
        cy = 178 + row * 145
        tex = blk[key]
        if key == "volcano_spiral_curb":
            m = json.loads((MOD_BLK / "volcano_spiral_curb.json").read_text(encoding="utf-8"))
            tmap = {"#top": Image.open(TEX_BLK / "volcano_spiral_curb_top.png").convert("RGBA"),
                    "#side": Image.open(TEX_BLK / "volcano_spiral_curb_side.png").convert("RGBA")}
            quads = item_json_to_quads(m, tmap)
        elif key == "furnace_grate":
            m = json.loads((MOD_BLK / "furnace_grate.json").read_text(encoding="utf-8"))
            mg = Image.open(TEX_BLK / "furnace_grate_magma.png").convert("RGBA").crop((0, 0, 16, 16))
            tmap = {"#frame": Image.open(TEX_BLK / "furnace_grate_frame.png").convert("RGBA"), "#magma": mg}
            quads = item_json_to_quads(m, tmap)
        elif key == "volcano_anchor_pedestal":
            t_top = Image.open(TEX_BLK / "volcano_anchor_pedestal_top.png").convert("RGBA")
            t_side = Image.open(TEX_BLK / "volcano_anchor_pedestal_side.png").convert("RGBA")
            quads = [
                ([(-8, -8, -8), (8, -8, -8), (8, 8, -8), (-8, 8, -8)], t_side, (0, 0, 16, 16), False),
                ([(8, -8, 8), (-8, -8, 8), (-8, 8, 8), (8, 8, 8)], t_side, (0, 0, 16, 16), False),
                ([(-8, -8, 8), (-8, -8, -8), (-8, 8, -8), (-8, 8, 8)], t_side, (0, 0, 16, 16), False),
                ([(8, -8, -8), (8, -8, 8), (8, 8, 8), (8, 8, -8)], t_side, (0, 0, 16, 16), False),
                ([(-8, -8, 8), (8, -8, 8), (8, -8, -8), (-8, -8, -8)], t_top, (0, 0, 16, 16), True),
            ]
        else:
            is_glow = key in ("volcano_scoria", "furnace_core_block", "volcano_lava_still")
            quads = [
                ([(-8, -8, -8), (8, -8, -8), (8, 8, -8), (-8, 8, -8)], tex, (0, 0, 16, 16), is_glow),
                ([(8, -8, -8), (8, -8, 8), (8, 8, 8), (8, 8, -8)], tex, (0, 0, 16, 16), is_glow),
                ([(-8, -8, 8), (8, -8, 8), (8, -8, -8), (-8, -8, -8)], tex, (0, 0, 16, 16), is_glow),
            ]
        render_textured_quads(canvas, quads, cx, cy - 10, 3.6, 36.0, 28.0)
        d.text((cx - 56, cy + 36), f"{jp} ({key})", font=f_sm, fill=rgba(PAL["white_hot"][2]))

    # Material icons panel
    draw_panel_box(d, 20, 405, 860, 620, "火山素材アイコン（6種 / 32×32・一部8フレームアニメ）", f_sec)
    mat_labels = [
        ("volcano_slag_shard", "火山玄武片"), ("forged_ember_ingot", "業火鉄インゴット"),
        ("magma_beast_fang", "溶岩獣の牙"), ("smith_spirit_ember", "古代鍛冶師の熾火*"),
        ("furnace_heart_core", "炉心の結晶*"), ("tempering_catalyst", "鍛造強化の触媒*"),
    ]
    for i, (key, jp) in enumerate(mat_labels):
        mx = 46 + i * 134
        my = 456
        icon = mats[key].resize((96, 96), Image.Resampling.NEAREST)
        d.rounded_rectangle((mx - 4, my - 4, mx + 100, my + 100), radius=6, fill=(14, 10, 13), outline=rgba(PAL["brass"][1]), width=1)
        canvas.alpha_composite(icon, (mx, my))
        d.text((mx - 2, my + 108), jp, font=f_sm, fill=rgba(PAL["white_hot"][2]))
        d.text((mx - 2, my + 126), key, font=load_font(10), fill=rgba(PAL["basalt_ash"][3]))

    # Boss bar themes panel
    draw_panel_box(d, 880, 405, 1400, 620, "ボスバーテーマ（守護者2体 & 炉の心臓）", f_sec)
    for bi, (key, label, track, rim) in enumerate([
        ("forge", "守護者用 (forge/*)", (42, 20, 18), (255, 190, 92)),
        ("furnace", "炉の心臓用 (furnace/*)", (38, 12, 18), (255, 152, 86)),
    ]):
        bx, by = 920, 466 + bi * 74
        d.text((bx, by - 22), label, font=f_sm, fill=rgba(PAL["white_hot"][2]))
        ends = bars[key]["ends"]
        center = bars[key]["center"]
        fill = bars[key]["fill"]
        # Composite scaled 2x bar
        scale_b = 2
        bar_w = 192 * scale_b
        d.rectangle((bx + 28, by + 12, bx + 28 + bar_w, by + 12 + 12), fill=rgba(track), outline=rgba(rim), width=2)
        filled_w = int(bar_w * (0.76 if key == "forge" else 0.88))
        canvas.alpha_composite(fill.crop((0, 0, filled_w // scale_b, 10)).resize((filled_w, 10), Image.Resampling.NEAREST), (bx + 29, by + 13))
        lw = ends.crop((0, 0, 40, 40)).resize((42, 42), Image.Resampling.NEAREST)
        rw = ends.crop((40, 0, 80, 40)).resize((42, 42), Image.Resampling.NEAREST)
        canvas.alpha_composite(lw, (bx - 2, by - 3))
        canvas.alpha_composite(rw, (bx + 28 + bar_w - 12, by - 3))
        cw = center.resize((42, 20), Image.Resampling.NEAREST)
        canvas.alpha_composite(cw, (bx + 28 + bar_w // 2 - 21, by + 7))

    # Spiral Volcano palette cross-section diagram
    draw_panel_box(d, 20, 640, 1400, 800, "巨大火山・螺旋通路・中心炉 カラー＆階層イメージ（上層 → 中層 → 深層 → 炉の心臓）", f_sec)
    # Stylized cross-section silhouette
    d.polygon([(120, 780), (420, 680), (540, 680), (540, 780)], fill=rgba(PAL["basalt"][1]), outline=rgba(PAL["basalt"][2]))
    d.polygon([(900, 780), (1020, 680), (1300, 780)], fill=rgba(PAL["basalt"][1]), outline=rgba(PAL["basalt"][2]))
    # Central lava shaft
    d.rectangle((690, 680, 740, 780), fill=rgba(PAL["magma"][2]), outline=rgba(PAL["volcano_glass"] if False else PAL["brass"][2]))
    d.rectangle((702, 680, 728, 780), fill=rgba(PAL["white_hot"][2]))
    # Spiral ledges (3 descending laps)
    for lap, (ly, col, txt) in enumerate([
        (704, PAL["basalt_ash"][2], "上層 (forge_upper / 灰燼と錆鉄)"),
        (734, PAL["iron"][2],       "中層 (forge_middle / 溶鉄と真鍮) + 第一守護者"),
        (764, PAL["obsidian"][2],   "深層 (forge_deep / 黒曜と白熱) + 第二守護者"),
    ]):
        d.rectangle((540, ly, 675, ly + 8), fill=rgba(col), outline=rgba(PAL["magma"][1]))
        d.rectangle((755, ly, 890, ly + 8), fill=rgba(col), outline=rgba(PAL["magma"][1]))
        d.text((925, ly - 5), txt, font=f_sm, fill=rgba(PAL["white_hot"][2]))
    d.ellipse((690, 742, 740, 770), fill=rgba(PAL["crimson"][2]), outline=rgba(PAL["white_hot"][3]), width=2)
    d.text((120, 778), "東口アプローチ → 螺旋通路3周降下 → 中心炉「炉の心臓」", font=f_sm, fill=rgba(PAL["white_hot"][2]))

    save_preview(canvas, "volcano_blocks_and_materials_preview.png")


def render_mobs_preview(geos: dict[str, dict[str, Any]]) -> None:
    canvas, d = make_card_canvas(
        1420, 880,
        "火山の鍛冶場 — 通常敵3層 3Dモデル（正面 / 横 / 背面 / 攻撃ポーズ）",
        "Clear visual escalation from Upper (ash & rusted iron) → Middle (riveted iron & warhammer) → Deep (obsidian-brass juggernaut & magma greatsword)",
    )
    f_sec = load_font(15)
    f_sm = load_font(12)

    specs = [
        ("forge_upper",  "上層：灰燼の鍛冶兵 (forge_upper)", 0.92,  70,
         {"right_arm": (-95, -10, 0), "left_arm": (-20, 0, 0), "body": (14, -18, 0), "right_leg": (22, 0, 0), "left_leg": (-24, 0, 0)}),
        ("forge_middle", "中層：溶鉄の鍛冶重兵 (forge_middle)", 0.80, 340,
         {"right_arm": (-118, -12, 12), "left_arm": (-35, 0, -15), "body": (12, -22, 0), "right_leg": (24, 0, 0), "left_leg": (-26, 0, 0)}),
        ("forge_deep",   "深層：深層業火の巨兵 (forge_deep)", 0.68, 610,
         {"right_arm": (-124, -16, 16), "left_arm": (-42, 14, -12), "body": (10, -24, 0), "right_leg": (20, 0, 0), "left_leg": (-22, 0, 0)}),
    ]
    for key, label, sc_mult, y0, atk_pose in specs:
        draw_panel_box(d, 20, y0, 1400, y0 + 252, label, f_sec)
        tex = Image.open(TEX_ENT / f"{key}.png").convert("RGBA")
        glow = Image.open(TEX_ENT / f"{key}_glow.png").convert("RGBA")
        views = [
            ("正面 Front", 180, 0.0, None),
            ("横 Side",    490, -90.0, None),
            ("背面 Back",  800, 180.0, None),
            ("攻撃 Attack", 1165, -28.0, atk_pose),
        ]
        for vlabel, vx, yaw, pose in views:
            quads = geo_to_quads(geos[key], tex, glow, pose=pose, y_shift=-4.0)
            render_textured_quads(canvas, quads, vx, y0 + 138, 4.1 * sc_mult, yaw, 8.0)
            d.text((vx - 38, y0 + 228), vlabel, font=f_sm, fill=rgba(PAL["basalt_ash"][3]))

    save_preview(canvas, "volcano_mobs_preview.png")


def render_bosses_preview(geos: dict[str, dict[str, Any]]) -> None:
    canvas, d = make_card_canvas(
        1480, 860,
        "火山の鍛冶場 — 守護者2体 & 大ボス「炉の心臓」3Dモデル（正面 / 横 / 背面 / 攻撃）",
        "Magma Beast (quadruped w/ hinged jaw) • Ancient Blacksmith Spirit (hovering smith + rune halo) • Heart of the Furnace (pulsing core + 2 rings + 4 orbiting weapons)",
    )
    f_sec = load_font(15)
    f_sm = load_font(12)

    specs = [
        ("forge_guardian_one", "第一守護者：溶岩獣 (forge_guardian_one)", 3.5, 20,
         {"jaw": (0, 0, 0), "head": (-4, 0, 0), "tail_base": (6, 0, 0)},
         {"jaw": (42, 0, 0), "head": (-16, 0, 0), "neck": (-12, 0, 0), "front_right_leg": (-38, 0, 0), "front_left_leg": (22, 0, 0), "tail_base": (14, 18, 0), "tail_mid": (10, 22, 0)}),
        ("forge_guardian_two", "第二守護者：古代の鍛冶師の霊 (forge_guardian_two)", 2.9, 285,
         {"halo": (0, 0, 14)},
         {"right_arm": (-122, -14, 12), "left_arm": (-48, 0, -24), "halo": (0, 0, 42), "mantle_back": (24, 0, 0), "mantle_front": (-18, 0, 0)}),
        ("furnace_heart", "大ボス：炉の心臓 (furnace_heart)", 2.75, 550,
         {"ring_outer": (16, 12, 8), "ring_inner": (-14, -18, -6), "weapon_1": (-10, 0, -8), "weapon_2": (-10, 0, 8), "weapon_3": (-10, 0, -6), "weapon_4": (-14, 0, 6)},
         {"ring_outer": (22, 48, 12), "ring_inner": (-20, -60, -10), "weapon_1": (-46, 0, -26), "weapon_2": (-46, 0, 26), "weapon_3": (-40, 15, -20), "weapon_4": (-58, -10, 20)}),
    ]
    for key, label, sc, y0, idle_pose, atk_pose in specs:
        draw_panel_box(d, 20, y0 + 50, 1460, y0 + 300, label, f_sec)
        tex = Image.open(TEX_ENT / f"{key}.png").convert("RGBA")
        glow = Image.open(TEX_ENT / f"{key}_glow.png").convert("RGBA")
        views = [
            ("正面 Front", 200, 12.0, idle_pose),
            ("横 Side",    545, -86.0, idle_pose),
            ("背面 Back",  890, 168.0, idle_pose),
            ("攻撃 Attack", 1265, -24.0, atk_pose),
        ]
        for vlabel, vx, yaw, pose in views:
            quads = geo_to_quads(geos[key], tex, glow, pose=pose, y_shift=-3.0 if key == "forge_guardian_two" else 0.0)
            y_off = 192 if key != "furnace_heart" else 188
            render_textured_quads(canvas, quads, vx, y0 + y_off, sc, yaw, 10.0)
            d.text((vx - 40, y0 + 276), vlabel, font=f_sm, fill=rgba(PAL["basalt_ash"][3]))

    save_preview(canvas, "volcano_bosses_preview.png")


def render_weapons_preview(hammer: dict[str, Any], blade: dict[str, Any]) -> None:
    canvas, d = make_card_canvas(
        1420, 740,
        "火山の鍛冶場 — 火山武器3Dモデル（正面 / 横 / 背面 / インベントリ / 一人称 / 三人称 / 地面）",
        "Sculpted multi-element volcanic greathammer & magma blade with emissive molten cores and tuned 1P/3P/GUI display transforms",
    )
    f_sec = load_font(15)
    f_sm = load_font(12)

    for row, (name, jp, model) in enumerate([
        ("volcano_greathammer", "業火の巨大槌 (volcano_greathammer)", hammer),
        ("volcano_magma_blade", "黒曜の溶岩大剣 (volcano_magma_blade)", blade),
    ]):
        y0 = 70 + row * 330
        draw_panel_box(d, 20, y0, 1400, y0 + 312, jp, f_sec)
        tmap = {
            "#mat": Image.open(TEX_ITEM / f"{name}.png").convert("RGBA"),
            "#fx": Image.open(TEX_ITEM / f"{name}_anim.png").convert("RGBA").crop((0, 32, 32, 64)),
        }
        quads = item_json_to_quads(model, tmap, (8.0, 7.0, 8.0))

        # 1. Front, 2. Side, 3. Back
        for idx, (vl, yaw) in enumerate([("正面 Front", 0.0), ("横 Side", -90.0), ("背面 Back", 180.0)]):
            cx = 125 + idx * 170
            render_textured_quads(canvas, quads, cx, y0 + 165, 5.2, yaw, 6.0)
            d.text((cx - 34, y0 + 286), vl, font=f_sm, fill=rgba(PAL["basalt_ash"][3]))

        # 4. Inventory slot view (tilted 40 deg)
        ix, iy = 640, y0 + 165
        d.rounded_rectangle((ix - 56, iy - 56, ix + 56, iy + 56), radius=6, fill=(36, 30, 34), outline=rgba(PAL["brass"][2]), width=2)
        rot_gui = [([rot_axis(p, (0, 0, 0), "z", 42.0) for p in q[0]], q[1], q[2], q[3]) for q in quads]
        render_textured_quads(canvas, rot_gui, ix, iy, 2.15, -18.0, 10.0)
        d.text((ix - 48, y0 + 286), "インベントリ GUI", font=f_sm, fill=rgba(PAL["basalt_ash"][3]))

        # 5. First-Person (1P) framing mockup (lower-right, center crosshair unobstructed!)
        fx0, fy0, fx1, fy1 = 735, y0 + 42, 1015, y0 + 276
        d.rectangle((fx0, fy0, fx1, fy1), fill=(26, 16, 16), outline=rgba(PAL["iron"][2]), width=2)
        # Simulated horizon + volcanic floor + crosshair
        d.rectangle((fx0 + 2, fy0 + 118, fx1 - 2, fy1 - 2), fill=(38, 24, 22))
        ccx, ccy = (fx0 + fx1) // 2, (fy0 + fy1) // 2
        d.line((ccx - 8, ccy, ccx + 8, ccy), fill=(255, 255, 255, 190), width=1)
        d.line((ccx, ccy - 8, ccx, ccy + 8), fill=(255, 255, 255, 190), width=1)
        rot_1p = [([rot_axis(p, (0, 0, 0), "z", -14.0) for p in q[0]], q[1], q[2], q[3]) for q in quads]
        render_textured_quads(canvas, rot_1p, fx1 - 74, fy1 - 80, 3.8, -102.0, 10.0)
        d.text((fx0 + 82, y0 + 286), "一人称 First-Person", font=f_sm, fill=rgba(PAL["basalt_ash"][3]))

        # 6. Third-Person (3P) held in player silhouette
        tx, ty = 1125, y0 + 165
        d.rectangle((tx - 90, y0 + 42, tx + 90, y0 + 276), fill=(22, 16, 20), outline=rgba(PAL["iron"][1]), width=1)
        # Minimal player silhouette
        pd = ImageDraw.Draw(canvas)
        pd.rectangle((tx - 18, ty - 68, tx + 18, ty - 32), fill=rgba(PAL["skin_player"][1]), outline=rgba(PAL["obsidian"][0]))
        pd.rectangle((tx - 20, ty - 32, tx + 20, ty + 20), fill=rgba(PAL["basalt"][2]), outline=rgba(PAL["obsidian"][0]))
        pd.rectangle((tx - 32, ty - 30, tx - 20, ty + 18), fill=rgba(PAL["basalt_ash"][1]), outline=rgba(PAL["obsidian"][0]))
        pd.rectangle((tx + 20, ty - 30, tx + 32, ty + 18), fill=rgba(PAL["basalt_ash"][1]), outline=rgba(PAL["obsidian"][0]))
        pd.rectangle((tx - 18, ty + 20, tx - 2, ty + 72), fill=rgba(PAL["iron"][0]), outline=rgba(PAL["obsidian"][0]))
        pd.rectangle((tx + 2, ty + 20, tx + 18, ty + 72), fill=rgba(PAL["iron"][0]), outline=rgba(PAL["obsidian"][0]))
        rot_3p = [([rot_axis(p, (0, 0, 0), "x", -68.0) for p in q[0]], q[1], q[2], q[3]) for q in quads]
        render_textured_quads(canvas, rot_3p, tx - 30, ty - 2, 2.5, -26.0, 8.0)
        d.text((tx - 48, y0 + 286), "三人称 Third-Person", font=f_sm, fill=rgba(PAL["basalt_ash"][3]))

        # 7. Ground drop view
        gx, gy = 1310, y0 + 188
        d.ellipse((gx - 42, gy + 12, gx + 42, gy + 36), fill=(12, 8, 10, 180))
        rot_gnd = [([rot_axis(p, (0, 0, 0), "z", 22.0) for p in q[0]], q[1], q[2], q[3]) for q in quads]
        render_textured_quads(canvas, rot_gnd, gx, gy - 14, 2.7, 35.0, 22.0)
        d.text((gx - 38, y0 + 286), "地面 Ground", font=f_sm, fill=rgba(PAL["basalt_ash"][3]))

    save_preview(canvas, "volcano_weapons_preview.png")


def render_armor_preview(armor_data: dict[str, Any]) -> None:
    canvas, d = make_card_canvas(
        1360, 620,
        "火山の鍛冶場 — 火山防具3Dモデル（正面 / 横 / 背面 / 一人称 / アイコン4種）",
        "Horned basalt-steel helm, furnace-grate cuirass with dorsal exhaust vents, brass-plated pauldrons & sabatons",
    )
    f_sec = load_font(15)
    f_sm = load_font(12)

    geo = armor_data["geo"]
    tex = Image.open(TEX_ARMOR / "volcano_armor_3d.png").convert("RGBA")
    glow = Image.open(TEX_ARMOR / "volcano_armor_3d_glow.png").convert("RGBA")
    quads = geo_to_quads(geo, tex, glow, y_shift=-8.0)

    draw_panel_box(d, 20, 70, 920, 600, "三人称 装着モデル（正面 / 横 / 背面）", f_sec)
    for i, (vl, yaw) in enumerate([("正面 Front", 0.0), ("横 Side", -90.0), ("背面 Back", 180.0)]):
        cx = 170 + i * 300
        render_textured_quads(canvas, quads, cx, 315, 7.6, yaw, 8.0)
        d.text((cx - 38, 566), vl, font=f_sm, fill=rgba(PAL["basalt_ash"][3]))

    # First-person armored gauntlet view
    draw_panel_box(d, 940, 70, 1340, 355, "一人称 手甲イメージ (1P)", f_sec)
    d.rectangle((965, 108, 1315, 326), fill=(26, 16, 16), outline=rgba(PAL["iron"][2]), width=2)
    d.rectangle((967, 218, 1313, 324), fill=(40, 24, 22))
    d.line((1132, 217, 1148, 217), fill=(255, 255, 255, 200))
    d.line((1140, 209, 1140, 225), fill=(255, 255, 255, 200))
    # Build single right arm quad subset framed cleanly lower-right (away from crosshair)
    arm_geo = {"texture_size": [256, 256], "parts": [p for p in geo["parts"] if p["name"] == "right_arm"]}
    arm_q = geo_to_quads(arm_geo, tex, glow, pose={"right_arm": (-42, 18, -16)}, y_shift=-4.0)
    render_textured_quads(canvas, arm_q, 1235, 290, 8.2, -22.0, 14.0)

    # 4 icons
    draw_panel_box(d, 940, 375, 1340, 600, "防具アイコン（4部位 / 32×32）", f_sec)
    for i, (key, jp) in enumerate([
        ("volcano_helmet", "兜"), ("volcano_chestplate", "鎧"),
        ("volcano_leggings", "脚"), ("volcano_boots", "靴"),
    ]):
        ix = 964 + i * 92
        iy = 440
        d.rounded_rectangle((ix - 4, iy - 4, ix + 68, iy + 68), radius=6, fill=(14, 10, 13), outline=rgba(PAL["brass"][1]), width=1)
        canvas.alpha_composite(armor_data["icons"][key].resize((64, 64), Image.Resampling.NEAREST), (ix, iy))
        d.text((ix + 24, iy + 78), jp, font=f_sm, fill=rgba(PAL["white_hot"][2]))

    save_preview(canvas, "volcano_armor_preview.png")


def render_upgrade_bench_preview(bench: dict[str, Any]) -> None:
    canvas, d = make_card_canvas(
        1420, 680,
        "火山の鍛冶場 — 装備強化作業台 3Dモデル & 2× GUIテーマ & 特性アイコン",
        "Stepped basalt hearth plinth with glowing magma under-trough, heavy forged anvil top, quench basin & milestone trait-selection GUI",
    )
    f_sec = load_font(15)
    f_sm = load_font(12)

    draw_panel_box(d, 20, 70, 860, 420, "装備強化作業台 3Dモデル（正面 / 横 / 背面）", f_sec)
    tmap = {
        "#top": Image.open(TEX_BLK / "forge_upgrade_bench_top.png").convert("RGBA"),
        "#side": Image.open(TEX_BLK / "forge_upgrade_bench_side.png").convert("RGBA"),
        "#anvil": Image.open(TEX_BLK / "forge_upgrade_bench_anvil.png").convert("RGBA"),
        "#hearth": Image.open(TEX_BLK / "forge_upgrade_bench_hearth.png").convert("RGBA").crop((0, 0, 16, 16)),
    }
    quads = item_json_to_quads(bench["model"], tmap)
    for i, (vl, yaw) in enumerate([("正面 Front", 18.0), ("横 Side", -82.0), ("背面 Back", 168.0)]):
        cx = 165 + i * 275
        render_textured_quads(canvas, quads, cx, 250, 8.8, yaw, 22.0)
        d.text((cx - 34, 388), vl, font=f_sm, fill=rgba(PAL["basalt_ash"][3]))

    # 5 Trait Badges
    draw_panel_box(d, 20, 440, 860, 655, "特性アイコン（5種 / 24×24・節目での育て分けテーマ）", f_sec)
    t_sheet = bench["traits"]
    for i, (jp, en) in enumerate([
        ("攻撃", "attack"), ("防御", "defense"), ("MP消費", "mana_cost"), ("待機時間", "cooldown"), ("範囲", "range"),
    ]):
        tx = 64 + i * 158
        ty = 496
        badge = t_sheet.crop((i * 24, 0, (i + 1) * 24, 24)).resize((72, 72), Image.Resampling.NEAREST)
        canvas.alpha_composite(badge, (tx, ty))
        d.text((tx + 12, ty + 84), jp, font=f_sec, fill=rgba(PAL["white_hot"][2]))
        d.text((tx + 10, ty + 108), en, font=f_sm, fill=rgba(PAL["basalt_ash"][3]))

    # Full composited GUI theme
    draw_panel_box(d, 880, 70, 1400, 655, "強化作業台 GUIテーマ（panel + light + icons）", f_sec)
    gui = bench["panel"].copy()
    gui.alpha_composite(bench["light"])
    gui.alpha_composite(bench["icons"])
    gui_big = gui.resize((465, 456), Image.Resampling.NEAREST)
    canvas.alpha_composite(gui_big, (908, 128))
    d.text((908, 600), "熱量ゲージ(左) → 装備台座 → 強化素材/触媒 → 3択特性ソケット(右)", font=f_sm, fill=rgba(PAL["white_hot"][2]))

    save_preview(canvas, "volcano_upgrade_bench_preview.png")


# ---------------------------------------------------------------------------
# Entry Point
# ---------------------------------------------------------------------------
def main() -> None:
    print("Generating Volcano Forge blocks & fluids...")
    blk = make_blocks_and_fluids()
    print("Generating Volcano Forge material icons...")
    mats = make_materials()
    print("Generating 6 sculpted 3D entity .geo.json models & 256x256 atlases...")
    geos = {
        "forge_upper": build_forge_upper(),
        "forge_middle": build_forge_middle(),
        "forge_deep": build_forge_deep(),
        "forge_guardian_one": build_guardian_one(),
        "forge_guardian_two": build_guardian_two(),
        "furnace_heart": build_furnace_heart(),
    }
    print("Generating 3D volcanic weapons & 3D volcanic armor...")
    hammer, blade = make_weapons()
    armor = make_armor()
    print("Generating Equipment Upgrade Workbench & 2x GUI theme...")
    bench = make_upgrade_bench()
    print("Generating Boss Bar themes...")
    bars = make_boss_bars()

    print("Rendering 6 UV-textured preview sheets...")
    render_blocks_and_materials_preview(blk, mats, bars)
    render_mobs_preview(geos)
    render_bosses_preview(geos)
    render_weapons_preview(hammer, blade)
    render_armor_preview(armor)
    render_upgrade_bench_preview(bench)
    print(f"Done! Previews saved to {PREV_BUILD} and {PREV_ART}")


if __name__ == "__main__":
    main()
