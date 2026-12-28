#!/usr/bin/env python3
"""Generate HIGH-RESOLUTION 32x32 textures & sculpted 3D models for all 19 Abandoned Shrine blocks:
9 upgraded existing blocks + 10 brand-new architectural & sculpted 3D Japanese horror blocks.
Renders an isometric 3D preview sheet (`shrine_architecture_blocks_preview.png`) for visual inspection.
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
BLOCKSTATES = ASSETS / "blockstates"
MOD_BLOCK = ASSETS / "models/block"
MOD_ITEM = ASSETS / "models/item"
TEX_BLOCK = ASSETS / "textures/block"
PREV_BUILD = ROOT / "build/shrine_previews"
PREV_ART = Path(r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc\shrine_previews")

for d in (BLOCKSTATES, MOD_BLOCK, MOD_ITEM, TEX_BLOCK, PREV_BUILD, PREV_ART):
    d.mkdir(parents=True, exist_ok=True)


def clamp(v: float, lo: float = 0.0, hi: float = 255.0) -> int:
    return int(max(lo, min(hi, round(v))))


def lerp(a: tuple[int, int, int], b: tuple[int, int, int], t: float) -> tuple[int, int, int]:
    t = max(0.0, min(1.0, t))
    return (
        clamp(a[0] + (b[0] - a[0]) * t),
        clamp(a[1] + (b[1] - a[1]) * t),
        clamp(a[2] + (b[2] - a[2]) * t),
    )


def rgba(c: tuple[int, int, int], a: int = 255) -> tuple[int, int, int, int]:
    return (clamp(c[0]), clamp(c[1]), clamp(c[2]), clamp(a))


def noise2d(x: float, y: float, seed: int = 0) -> float:
    return (
        math.sin(x * 0.43 + y * 0.27 + seed * 1.9) * 0.40
        + math.cos(x * 0.29 - y * 0.51 + seed * 2.3) * 0.32
        + math.sin((x - y) * 0.78 + seed * 0.7) * 0.18
        + math.cos((x + y * 1.4) * 1.13 + seed * 3.1) * 0.10
    ) * 0.5 + 0.5


def fbm(x: float, y: float, seed: int = 0) -> float:
    return noise2d(x, y, seed) * 0.6 + noise2d(x * 2.1, y * 2.1, seed + 17) * 0.28 + noise2d(x * 4.3, y * 4.3, seed + 41) * 0.12


def save_json(path: Path, data: Any) -> None:
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def load_font(size: int) -> ImageFont.ImageFont:
    for fp in ("C:/Windows/Fonts/meiryo.ttc", "C:/Windows/Fonts/YuGothM.ttc", "C:/Windows/Fonts/arial.ttf"):
        if Path(fp).exists():
            try:
                return ImageFont.truetype(fp, size)
            except OSError:
                pass
    return ImageFont.load_default()


def tex32() -> Image.Image:
    return Image.new("RGBA", (32, 32), (0, 0, 0, 0))


def _faces_all(tex_ref: str) -> dict[str, dict[str, str]]:
    return {f: {"texture": tex_ref} for f in ("north", "south", "east", "west", "up", "down")}


def save_cube_simple(name: str, img: Image.Image) -> None:
    img.save(TEX_BLOCK / f"{name}.png")
    save_json(MOD_BLOCK / f"{name}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": f"solarion:block/{name}"}})
    save_json(BLOCKSTATES / f"{name}.json", {"variants": {"": {"model": f"solarion:block/{name}"}}})
    save_json(MOD_ITEM / f"{name}.json", {"parent": f"solarion:block/{name}"})


def save_pillar(name: str, side: Image.Image, top: Image.Image) -> None:
    side.save(TEX_BLOCK / f"{name}.png")
    top.save(TEX_BLOCK / f"{name}_top.png")
    save_json(MOD_BLOCK / f"{name}.json", {
        "parent": "minecraft:block/cube_column",
        "textures": {"end": f"solarion:block/{name}_top", "side": f"solarion:block/{name}"},
    })
    save_json(BLOCKSTATES / f"{name}.json", {
        "variants": {
            "axis=x": {"model": f"solarion:block/{name}", "x": 90, "y": 90},
            "axis=y": {"model": f"solarion:block/{name}"},
            "axis=z": {"model": f"solarion:block/{name}", "x": 90},
        }
    })
    save_json(MOD_ITEM / f"{name}.json", {"parent": f"solarion:block/{name}"})


def save_stairs(name: str, base_tex: str) -> None:
    ref = f"solarion:block/{base_tex}"
    texs = {"bottom": ref, "top": ref, "side": ref}
    save_json(MOD_BLOCK / f"{name}.json", {"parent": "minecraft:block/stairs", "textures": texs})
    save_json(MOD_BLOCK / f"{name}_inner.json", {"parent": "minecraft:block/inner_stairs", "textures": texs})
    save_json(MOD_BLOCK / f"{name}_outer.json", {"parent": "minecraft:block/outer_stairs", "textures": texs})
    variants: dict[str, Any] = {}
    rot_y = {"east": 0, "south": 90, "west": 180, "north": 270}
    for facing, y_base in rot_y.items():
        for half in ("bottom", "top"):
            x_rot = 0 if half == "bottom" else 180
            for shape, suf, y_off in (
                ("straight", "", 0),
                ("inner_left", "_inner", 270 if half == "bottom" else 0),
                ("inner_right", "_inner", 0 if half == "bottom" else 90),
                ("outer_left", "_outer", 270 if half == "bottom" else 0),
                ("outer_right", "_outer", 0 if half == "bottom" else 90),
            ):
                m: dict[str, Any] = {"model": f"solarion:block/{name}{suf}", "uvlock": True}
                yr = (y_base + y_off) % 360
                if x_rot: m["x"] = x_rot
                if yr: m["y"] = yr
                variants[f"facing={facing},half={half},shape={shape}"] = m
    save_json(BLOCKSTATES / f"{name}.json", {"variants": variants})
    save_json(MOD_ITEM / f"{name}.json", {"parent": f"solarion:block/{name}"})


def save_slab(name: str, base_tex: str) -> None:
    ref = f"solarion:block/{base_tex}"
    texs = {"bottom": ref, "top": ref, "side": ref}
    save_json(MOD_BLOCK / f"{name}.json", {"parent": "minecraft:block/slab", "textures": texs})
    save_json(MOD_BLOCK / f"{name}_top.json", {"parent": "minecraft:block/slab_top", "textures": texs})
    save_json(BLOCKSTATES / f"{name}.json", {
        "variants": {
            "type=bottom": {"model": f"solarion:block/{name}"},
            "type=top": {"model": f"solarion:block/{name}_top"},
            "type=double": {"model": f"solarion:block/{base_tex}"},
        }
    })
    save_json(MOD_ITEM / f"{name}.json", {"parent": f"solarion:block/{name}"})


def save_horizontal(name: str, model_json: dict[str, Any]) -> None:
    save_json(MOD_BLOCK / f"{name}.json", model_json)
    save_json(BLOCKSTATES / f"{name}.json", {
        "variants": {
            "facing=north": {"model": f"solarion:block/{name}"},
            "facing=south": {"model": f"solarion:block/{name}", "y": 180},
            "facing=east":  {"model": f"solarion:block/{name}", "y": 90},
            "facing=west":  {"model": f"solarion:block/{name}", "y": 270},
        }
    })
    save_json(MOD_ITEM / f"{name}.json", {"parent": f"solarion:block/{name}"})


# ---------------------------------------------------------------------------
# 32x32 High-Resolution Surface Textures & Sculpted 3D Models
# ---------------------------------------------------------------------------
def build_all_blocks() -> tuple[dict[str, Image.Image], list[tuple[str, dict[str, Any], dict[str, Image.Image]]]]:
    swatches: dict[str, Image.Image] = {}
    sculpted_previews: list[tuple[str, dict[str, Any], dict[str, Image.Image]]] = []

    # 1) shrine_vermilion_pillar (32x32 SEAMLESS vertical vermilion lacquer + cedar peel — NO per-block stripes!)
    vp_side = tex32()
    vp_top = tex32()
    for y in range(32):
        # Seamless periodic vertical noise so stacked pillars look like monumental single tree trunks
        yv = y / 32.0 * math.tau
        for x in range(32):
            xv = x / 32.0 * math.tau
            n = (math.sin(xv * 2.0 + math.cos(yv * 1.0)) * 0.35
                 + math.cos(xv * 3.0 - math.sin(yv * 2.0)) * 0.28
                 + math.sin(x * 1.15 + math.sin(yv) * 1.4) * 0.25
                 + math.cos(xv * 5.0 + yv * 3.0) * 0.12) * 0.5 + 0.5
            grain = math.sin(x * 1.45 + math.sin(yv) * 1.1) * 0.5 + 0.5
            cyl = math.sin(x / 31.0 * math.pi)
            shade = 0.72 + 0.36 * cyl
            peel = (math.sin(xv * 1.7 + yv * 1.0 + 1.3) * 0.5
                    + math.cos(xv * 2.3 - yv * 2.0 + 0.6) * 0.35
                    + math.sin(x * 0.6 + math.cos(yv) * 1.6) * 0.15) * 0.5 + 0.5
            if peel < 0.24:
                # Subtle dark weathered cedar wood peeking through aged lacquer
                c = lerp((42, 22, 16), (86, 48, 34), grain * 0.8 + n * 0.2)
            else:
                # Rich deep traditional shrine vermilion
                c = lerp((102, 18, 18), (192, 42, 34), grain * 0.45 + n * 0.55)
                if abs((x * 5 + int(math.sin(yv) * 4)) % 17 - 8) == 0 and peel < 0.48:
                    c = (58, 14, 14)
            c = (clamp(c[0] * shade), clamp(c[1] * shade), clamp(c[2] * shade))
            vp_side.putpixel((x, y), rgba(c))

            # Concentric aged timber end-rings
            r = math.hypot(x - 15.5, y - 15.5)
            if r > 13.6:
                tc = lerp((90, 18, 18), (162, 36, 28), n)
            else:
                ring = math.sin(r * 1.5 + n * 1.2) * 0.5 + 0.5
                tc = lerp((42, 24, 18), (118, 76, 48), ring)
            vp_top.putpixel((x, y), rgba(tc))
    save_pillar("shrine_vermilion_pillar", vp_side, vp_top)
    swatches["vermilion_pillar"] = vp_side

    # 2) shrine_weathered_planks (32x32 beveled multi-plank cedar, iron nails, split cracks, moss seams)
    wp = tex32()
    for y in range(32):
        row = y // 8
        seam_x = (row * 11 + 5) % 32
        py_local = y % 8
        for x in range(32):
            n = fbm(x * 0.5, y * 0.8, 22)
            g = math.sin(y * 1.4 + math.sin(x * 0.35) * 1.8 + n * 2.1) * 0.5 + 0.5
            # Distinct plank tint variation per board
            board_shift = ((row * 3 + (1 if x > seam_x else 0)) % 3 - 1) * 9
            c = lerp((38, 26, 20), (104, 72, 50), g * 0.65 + n * 0.35)
            c = (clamp(c[0] + board_shift), clamp(c[1] + board_shift * 0.8), clamp(c[2] + board_shift * 0.6))
            # Bevel top highlight / bottom deep shadow
            if py_local == 1:
                c = lerp(c, (148, 114, 84), 0.32)
            elif py_local == 7:
                c = lerp(c, (16, 10, 8), 0.45)
            if py_local == 0 or x == seam_x:
                c = (18, 12, 10)
                if fbm(x * 1.1, y * 1.1, 88) > 0.56:
                    c = lerp((34, 62, 28), (82, 122, 52), n)
            # Iron nail studs near seams
            if ((x == (seam_x + 2) % 32 or x == (seam_x - 2) % 32) and py_local in (2, 5)):
                c = (68, 72, 82)
            wp.putpixel((x, y), rgba(c))
    save_cube_simple("shrine_weathered_planks", wp)
    swatches["weathered_planks"] = wp

    # 3) shrine_mossy_stone (32x32 calm monumental dark slate-granite ashlar with subtle moss crevices)
    ms = tex32()
    h_seams = {0, 10, 21}
    for y in range(32):
        row = 0 if y < 10 else (1 if y < 21 else 2)
        v_seam = (16 if row == 0 else (7 if row == 1 else 22))
        v_seam2 = (26 if row == 1 else -1)
        for x in range(32):
            n = fbm(x * 0.65, y * 0.65, 33)
            cell_id = row * 4 + (1 if x > v_seam else 0) + (1 if v_seam2 > 0 and x > v_seam2 else 0)
            tint = ((cell_id * 13) % 5 - 2) * 3
            c = lerp((52, 54, 60), (96, 98, 104), n)
            c = (clamp(c[0] + tint), clamp(c[1] + tint), clamp(c[2] + tint + 2))
            if (y - 1) in h_seams:
                c = lerp(c, (132, 134, 140), 0.25)
            elif (y + 1) in h_seams or y == 31:
                c = lerp(c, (26, 28, 32), 0.35)
            mortar = (y in h_seams) or (x == v_seam) or (x == v_seam2)
            crack = (abs((x - 10) - (y - 12)) == 0 and 13 <= y <= 18)
            if mortar or crack:
                if fbm(x * 1.1, y * 1.1, 73) > 0.56:
                    c = lerp((42, 62, 36), (68, 92, 48), n)
                else:
                    c = (28, 30, 34)
            elif fbm(x * 0.85, y * 0.85, 97) > 0.80:
                c = lerp((44, 64, 38), (74, 96, 52), n)
            ms.putpixel((x, y), rgba(c))
    save_cube_simple("shrine_mossy_stone", ms)
    swatches["mossy_stone"] = ms

    # 3b) shrine_gravel (NEW 20th block: 32x32 raked pale-ash Japanese shrine gravel 玉砂利)
    gr = tex32()
    rng_g = random.Random(305)
    for y in range(32):
        rake = math.sin(y / 3.2 * math.pi) * 0.5 + 0.5
        for x in range(32):
            n = fbm(x * 1.1, y * 0.9, 305)
            c = lerp((64, 64, 68), (112, 110, 108), rake * 0.38 + n * 0.62)
            pv = rng_g.random()
            if pv < 0.09:
                c = lerp(c, (152, 148, 140), 0.65)  # pale pebble highlight
            elif pv < 0.17:
                c = lerp(c, (38, 38, 42), 0.62)     # dark slate pebble
            elif pv < 0.185:
                c = (118, 42, 36)                   # rare fallen autumn maple fleck
            elif pv < 0.205:
                c = lerp((48, 66, 38), (72, 92, 48), n)  # subtle damp moss speck
            gr.putpixel((x, y), rgba(c))
    save_cube_simple("shrine_gravel", gr)
    swatches["gravel"] = gr

    # 4) shrine_roof_tile (32x32 sculpted curved Japanese kawara tiles + lichen + ridge highlights)
    rt = tex32()
    for y in range(32):
        row = y // 8
        yl = y % 8
        for x in range(32):
            n = fbm(x * 0.8, y * 0.8, 44)
            # Cylindrical curved barrel tile ridges every 8px
            u_tile = (x % 8) / 7.0
            curve = math.sin(u_tile * math.pi)
            glaze = curve ** 1.35
            c = lerp((14, 16, 28), (74, 82, 108), glaze * 0.72 + n * 0.28)
            # Overlap shadow & crisp highlight along tile rows
            if yl == 7:
                c = (10, 12, 20)
            elif yl == 6:
                c = lerp(c, (12, 14, 22), 0.55)
            elif yl == 0:
                c = lerp(c, (122, 132, 158), 0.42 * curve)
            # Pale lichen & damp moss speckles in troughs
            if curve < 0.35 and fbm(x * 1.2, y * 1.0, 58) > 0.62:
                c = lerp((48, 72, 44), (96, 122, 76), n)
            rt.putpixel((x, y), rgba(c))
    save_cube_simple("shrine_roof_tile", rt)
    swatches["roof_tile"] = rt

    # 5) 4 New Architectural Stairs & Slabs
    save_stairs("shrine_mossy_stairs", "shrine_mossy_stone")
    save_slab("shrine_mossy_slab", "shrine_mossy_stone")
    save_stairs("shrine_roof_stairs", "shrine_roof_tile")
    save_slab("shrine_roof_slab", "shrine_roof_tile")

    # 6) shrine_torii_beam (32x32 deep vermilion + charred-black kasagi top band + gilded bronze endcaps)
    tb_side = tex32()
    tb_top = tex32()
    for y in range(32):
        for x in range(32):
            n = fbm(x * 0.6, y * 0.6, 63)
            grain = math.sin(x * 1.2 + n * 2.4) * 0.5 + 0.5
            if y < 6:
                c = lerp((16, 14, 22), (46, 44, 58), grain * 0.6 + n * 0.4)
            elif y in (6, 7):
                c = lerp((128, 92, 28), (228, 182, 68), grain * 0.6 + n * 0.4)
            elif y >= 29:
                c = lerp((44, 14, 14), (104, 24, 22), grain)
            else:
                peel = fbm(x * 0.9, y * 0.7, 79)
                if peel < 0.24:
                    c = lerp((44, 26, 20), (88, 52, 36), grain)
                else:
                    c = lerp((112, 20, 20), (208, 44, 34), grain * 0.5 + n * 0.5)
            tb_side.putpixel((x, y), rgba(c))
            # Bronze cap end
            d_edge = min(x, 31 - x, y, 31 - y)
            if d_edge < 4:
                tc = lerp((104, 72, 22), (224, 178, 66), n)
            else:
                tc = lerp((22, 18, 28), (52, 46, 62), n)
            tb_top.putpixel((x, y), rgba(tc))
    save_pillar("shrine_torii_beam", tb_side, tb_top)
    swatches["torii_beam"] = tb_side

    # 7) shrine_ofuda_pillar (32x32 cedar/vermilion pillar wrapped in coiled straw rope & crimson ofuda)
    op = vp_side.copy()
    od = ImageDraw.Draw(op)
    # Coiled straw rope bands
    for ry in (8, 9, 21, 22):
        for x in range(32):
            tw = (x + ry) % 4
            rc = [(84, 64, 34), (144, 118, 66), (188, 160, 98), (118, 92, 48)][tw]
            op.putpixel((x, ry), rgba(rc))
    # Layered fluttering crimson-inked paper ofuda strips
    for ox, oy, oh in ((4, 5, 13), (14, 11, 14), (23, 6, 12)):
        od.rectangle([ox, oy, ox + 5, oy + oh], fill=(228, 218, 194, 255), outline=(126, 112, 92, 255))
        od.line([ox + 2, oy + 2, ox + 2, oy + oh - 3], fill=(192, 28, 38, 255), width=1)
        od.line([ox + 3, oy + 4, ox + 3, oy + oh - 2], fill=(142, 20, 30, 255), width=1)
        od.point((ox + 2, oy + 1), fill=(228, 178, 62, 255))
    save_pillar("shrine_ofuda_pillar", op, vp_top)
    swatches["ofuda_pillar"] = op

    # 8) shrine_stone_lantern (32x32 weathered carved stone + 3 light states + sculpted Kasuga toro 3D model)
    ls = tex32()
    for y in range(32):
        for x in range(32):
            n = fbm(x * 0.7, y * 0.7, 55)
            c = lerp((58, 60, 62), (134, 134, 130), n)
            if y >= 22 and fbm(x * 0.9, y * 0.9, 66) > 0.44:
                c = lerp((36, 66, 30), (96, 132, 58), n)
            elif y in (0, 15, 31):
                c = lerp(c, (24, 26, 28), 0.35)
            ls.putpixel((x, y), rgba(c))
    ls.save(TEX_BLOCK / "shrine_lantern_stone.png")

    lantern_states = {
        0: ((118, 52, 12), (222, 134, 34), (255, 224, 132)),  # sealed amber
        1: ((24, 96, 168), (82, 208, 252), (218, 252, 255)),  # eerie cyan foxfire
        2: ((168, 112, 22), (242, 198, 68), (255, 248, 198)), # purified gold
    }
    lantern_model_sample: dict[str, Any] = {}
    for st, (c0, c1, c2) in lantern_states.items():
        win = tex32()
        for y in range(32):
            for x in range(32):
                frame = x in (0, 1, 30, 31) or y in (0, 1, 30, 31) or x in (15, 16) or y in (15, 16)
                if frame:
                    win.putpixel((x, y), (38, 30, 26, 255))
                else:
                    d = math.hypot(x - 15.5, y - 15.5) / 17.5
                    col = lerp(c2, c1, min(1.0, d * 1.15)) if d < 0.55 else lerp(c1, c0, (d - 0.55) / 0.45)
                    # Subtle paper texture grain
                    n = fbm(x * 1.4, y * 1.4, 91 + st)
                    col = lerp(col, (255, 250, 235), (n - 0.5) * 0.14)
                    win.putpixel((x, y), rgba(col))
        win.save(TEX_BLOCK / f"shrine_lantern_light_{st}.png")
        m = {
            "textures": {
                "stone": "solarion:block/shrine_lantern_stone",
                "light": f"solarion:block/shrine_lantern_light_{st}",
                "roof": "solarion:block/shrine_roof_tile",
                "particle": "solarion:block/shrine_lantern_stone",
            },
            "elements": [
                {"from": [2.5, 0, 2.5], "to": [13.5, 1.8, 13.5], "faces": _faces_all("#stone")},
                {"from": [4.0, 1.8, 4.0], "to": [12.0, 3.0, 12.0], "faces": _faces_all("#stone")},
                {"from": [5.8, 3.0, 5.8], "to": [10.2, 7.2, 10.2], "faces": _faces_all("#stone")},
                {"from": [3.5, 7.2, 3.5], "to": [12.5, 8.4, 12.5], "faces": _faces_all("#stone")},
                {"from": [4.8, 8.4, 4.8], "to": [11.2, 12.0, 11.2], "faces": {
                    "north": {"texture": "#light"}, "south": {"texture": "#light"},
                    "east": {"texture": "#light"}, "west": {"texture": "#light"},
                    "up": {"texture": "#stone"}, "down": {"texture": "#stone"},
                }},
                {"from": [1.0, 12.0, 1.0], "to": [15.0, 13.6, 15.0], "faces": _faces_all("#roof")},
                {"from": [3.0, 13.6, 3.0], "to": [13.0, 14.8, 13.0], "faces": _faces_all("#roof")},
                {"from": [6.5, 14.8, 6.5], "to": [9.5, 16.0, 9.5], "faces": _faces_all("#stone")},
            ],
        }
        save_json(MOD_BLOCK / f"shrine_stone_lantern_{st}.json", m)
        if st == 1:
            lantern_model_sample = m
    save_json(BLOCKSTATES / "shrine_stone_lantern.json", {
        "variants": {f"state={i}": {"model": f"solarion:block/shrine_stone_lantern_{i}"} for i in range(3)}
    })
    save_json(MOD_ITEM / "shrine_stone_lantern.json", {"parent": "solarion:block/shrine_stone_lantern_1"})
    swatches["stone_lantern"] = Image.open(TEX_BLOCK / "shrine_lantern_light_1.png")
    sculpted_previews.append(("苔石の灯籠\nstone_lantern", lantern_model_sample, {
        "#stone": ls, "#light": swatches["stone_lantern"], "#roof": rt,
    }))

    # 9) shrine_shimenawa (32x32 thick braided straw rope + crimson-stamped shide talismans)
    sr = tex32()
    for y in range(32):
        for x in range(32):
            tw = (x + y * 2) % 8
            shade = math.sin(tw / 7.0 * math.pi)
            c = lerp((72, 52, 26), (198, 168, 104), shade * 0.72 + fbm(x, y, 64) * 0.28)
            sr.putpixel((x, y), rgba(c))
    sr.save(TEX_BLOCK / "shrine_shimenawa_rope.png")
    sd = tex32()
    sdd = ImageDraw.Draw(sd)
    sdd.polygon([(10, 0), (22, 0), (22, 11), (10, 11)], fill=(236, 228, 212, 255), outline=(146, 134, 114, 255))
    sdd.polygon([(8, 10), (20, 10), (18, 22), (6, 22)], fill=(224, 216, 198, 255), outline=(140, 128, 108, 255))
    sdd.polygon([(14, 20), (26, 20), (24, 31), (12, 31)], fill=(214, 206, 188, 255), outline=(132, 120, 100, 255))
    sdd.rectangle([14, 3, 18, 7], fill=(188, 32, 38, 255))
    sd.save(TEX_BLOCK / "shrine_shimenawa_shide.png")
    shimenawa_m = {
        "textures": {
            "rope": "solarion:block/shrine_shimenawa_rope",
            "shide": "solarion:block/shrine_shimenawa_shide",
            "particle": "solarion:block/shrine_shimenawa_rope",
        },
        "elements": [
            {"from": [0, 10, 5.5], "to": [16, 14.2, 10.5], "faces": _faces_all("#rope")},
            {"from": [2, 9.2, 5.0], "to": [6, 14.8, 11.0], "faces": _faces_all("#rope")},
            {"from": [10, 9.2, 5.0], "to": [14, 14.8, 11.0], "faces": _faces_all("#rope")},
            {"from": [1.5, 1.0, 7.9], "to": [6.5, 10.0, 8.1], "faces": {"north": {"texture": "#shide"}, "south": {"texture": "#shide"}}},
            {"from": [9.5, 1.8, 7.9], "to": [14.5, 10.0, 8.1], "faces": {"north": {"texture": "#shide"}, "south": {"texture": "#shide"}}},
        ],
    }
    save_horizontal("shrine_shimenawa", shimenawa_m)
    swatches["shimenawa"] = sr
    sculpted_previews.append(("破れた注連縄\nshimenawa", shimenawa_m, {"#rope": sr, "#shide": sd}))

    # 10) shrine_seal_barrier (animated 32x32 translucent crimson-violet ofuda talisman barrier)
    seal_frames = 6
    seal_img = Image.new("RGBA", (32, 32 * seal_frames), (0, 0, 0, 0))
    for fr in range(seal_frames):
        oy = fr * 32
        pulse = 0.72 + 0.28 * math.sin(fr * math.tau / seal_frames)
        d = ImageDraw.Draw(seal_img)
        for y in range(32):
            for x in range(32):
                diag = abs(((x + y + fr * 2) % 12) - 6)
                rdiag = abs(((x - y + fr * 2) % 12) - 6)
                if diag == 0 or rdiag == 0:
                    seal_img.putpixel((x, oy + y), rgba((228, 52, 92), int(185 * pulse)))
                else:
                    seal_img.putpixel((x, oy + y), rgba((56, 14, 42), int(86 * pulse)))
        d.rectangle([12, oy + 4, 19, oy + 27], fill=rgba((240, 228, 202), 230), outline=rgba((148, 32, 42), 240))
        d.line([15, oy + 8, 15, oy + 23], fill=rgba((204, 24, 42), 250), width=2)
        d.rectangle([14, oy + 5, 17, oy + 7], fill=rgba((255, 206, 98), 255))
    seal_img.save(TEX_BLOCK / "shrine_seal_barrier.png")
    save_json(TEX_BLOCK / "shrine_seal_barrier.png.mcmeta", {"animation": {"frametime": 4, "interpolate": True}})
    save_json(MOD_BLOCK / "shrine_seal_barrier.json", {
        "parent": "minecraft:block/cube_all",
        "render_type": "minecraft:translucent",
        "textures": {"all": "solarion:block/shrine_seal_barrier"},
    })
    save_json(BLOCKSTATES / "shrine_seal_barrier.json", {"variants": {"": {"model": "solarion:block/shrine_seal_barrier"}}})
    save_json(MOD_ITEM / "shrine_seal_barrier.json", {"parent": "solarion:block/shrine_seal_barrier"})
    swatches["seal_barrier"] = seal_img.crop((0, 0, 32, 32))

    # 11) shrine_foxfire_brazier (32x32 animated ghostly flame + sculpted mossy lotus bowl)
    ff_frames = 8
    ff_img = Image.new("RGBA", (32, 32 * ff_frames), (0, 0, 0, 0))
    for fr in range(ff_frames):
        oy = fr * 32
        ph = fr * math.tau / ff_frames
        for y in range(32):
            for x in range(32):
                sway = math.sin(ph + y * 0.24) * 2.2
                dx = abs((x - 15.5) - sway * (1.0 - y / 31.0))
                h = 1.0 - y / 31.0
                r = 9.2 * math.sin(min(1.0, max(0.0, (y - 2) / 29.0)) * math.pi)
                if dx < r and 2 <= y <= 31:
                    frac = dx / max(0.1, r)
                    if frac < 0.34 and y > 10:
                        c = (246, 254, 255)
                    elif frac < 0.68:
                        c = lerp((104, 232, 255), (48, 146, 238), frac)
                    else:
                        c = lerp((48, 146, 238), (28, 52, 162), frac)
                    ff_img.putpixel((x, oy + y), rgba(c, clamp(238 * (1.0 - 0.32 * h * frac))))
    ff_img.save(TEX_BLOCK / "shrine_foxfire_flame.png")
    save_json(TEX_BLOCK / "shrine_foxfire_flame.png.mcmeta", {"animation": {"frametime": 2, "interpolate": True}})
    brazier_m = {
        "render_type": "minecraft:translucent",
        "textures": {
            "stone": "solarion:block/shrine_lantern_stone",
            "flame": "solarion:block/shrine_foxfire_flame",
            "particle": "solarion:block/shrine_foxfire_flame",
        },
        "elements": [
            {"from": [3.5, 0, 3.5], "to": [12.5, 1.8, 12.5], "faces": _faces_all("#stone")},
            {"from": [5.2, 1.8, 5.2], "to": [10.8, 4.8, 10.8], "faces": _faces_all("#stone")},
            {"from": [2.2, 4.8, 2.2], "to": [13.8, 8.2, 13.8], "faces": _faces_all("#stone")},
            {"from": [2.5, 7.2, 8.0], "to": [13.5, 16.0, 8.0], "shade": False, "rotation": {"origin": [8, 8, 8], "axis": "y", "angle": 45},
             "faces": {"north": {"texture": "#flame"}, "south": {"texture": "#flame"}}},
            {"from": [2.5, 7.2, 8.0], "to": [13.5, 16.0, 8.0], "shade": False, "rotation": {"origin": [8, 8, 8], "axis": "y", "angle": -45},
             "faces": {"north": {"texture": "#flame"}, "south": {"texture": "#flame"}}},
        ],
    }
    save_json(MOD_BLOCK / "shrine_foxfire_brazier.json", brazier_m)
    save_json(BLOCKSTATES / "shrine_foxfire_brazier.json", {"variants": {"": {"model": "solarion:block/shrine_foxfire_brazier"}}})
    save_json(MOD_ITEM / "shrine_foxfire_brazier.json", {"parent": "solarion:block/shrine_foxfire_brazier"})
    swatches["foxfire_brazier"] = ff_img.crop((0, 0, 32, 32))
    sculpted_previews.append(("狐火の篝火\nbrazier", brazier_m, {"#stone": ls, "#flame": swatches["foxfire_brazier"]}))

    # 12) shrine_treasure_chest (32x32 ornate crimson-lacquer & gold Japanese 御宝函)
    cb = tex32()
    cf = tex32()
    ct = tex32()
    db, df, dt = ImageDraw.Draw(cb), ImageDraw.Draw(cf), ImageDraw.Draw(ct)
    for y in range(32):
        for x in range(32):
            n = fbm(x * 0.6, y * 0.6, 121)
            c = lerp((88, 16, 22), (168, 32, 34), n)
            cb.putpixel((x, y), rgba(c))
            ct.putpixel((x, y), rgba(lerp((98, 18, 24), (178, 36, 36), n)))
    db.rectangle([0, 0, 31, 31], outline=(228, 182, 68, 255), width=2)
    db.rectangle([3, 3, 28, 28], outline=(168, 122, 34, 255), width=1)
    db.line([0, 14, 31, 14], fill=(22, 10, 14, 255), width=2)
    db.line([0, 16, 31, 16], fill=(238, 194, 78, 255), width=2)
    cf.paste(cb)
    df.rectangle([10, 10, 21, 21], fill=(238, 192, 76, 255), outline=(88, 52, 14, 255), width=2)
    df.polygon([(16, 12), (20, 16), (16, 20), (12, 16)], fill=(96, 232, 255, 255))
    df.rectangle([15, 15, 17, 17], fill=(252, 255, 255, 255))
    dt.rectangle([0, 0, 31, 31], outline=(232, 188, 76, 255), width=2)
    dt.line([0, 15, 31, 15], fill=(242, 198, 86, 255), width=2)
    dt.line([15, 0, 15, 31], fill=(242, 198, 86, 255), width=2)
    dt.rectangle([12, 12, 19, 19], fill=(255, 234, 136, 255), outline=(104, 64, 16, 255))
    cb.save(TEX_BLOCK / "shrine_chest_side.png")
    cf.save(TEX_BLOCK / "shrine_chest_front.png")
    ct.save(TEX_BLOCK / "shrine_chest_top.png")
    chest_m = {
        "textures": {
            "side": "solarion:block/shrine_chest_side",
            "front": "solarion:block/shrine_chest_front",
            "top": "solarion:block/shrine_chest_top",
            "particle": "solarion:block/shrine_chest_side",
        },
        "elements": [
            {"from": [1, 0, 1], "to": [15, 9, 15], "faces": {
                "north": {"texture": "#front"}, "south": {"texture": "#side"},
                "east": {"texture": "#side"}, "west": {"texture": "#side"},
                "up": {"texture": "#top"}, "down": {"texture": "#side"},
            }},
            {"from": [0.5, 9, 0.5], "to": [15.5, 12.6, 15.5], "faces": {
                "north": {"texture": "#front"}, "south": {"texture": "#side"},
                "east": {"texture": "#side"}, "west": {"texture": "#side"},
                "up": {"texture": "#top"}, "down": {"texture": "#side"},
            }},
            {"from": [2.2, 12.6, 2.2], "to": [13.8, 14.0, 13.8], "faces": _faces_all("#top")},
            {"from": [6.5, 6.2, 0.0], "to": [9.5, 10.6, 1.0], "faces": _faces_all("#front")},
        ],
    }
    save_horizontal("shrine_treasure_chest", chest_m)
    swatches["treasure_chest"] = cf
    sculpted_previews.append(("荒社の御宝函\ntreasure_chest", chest_m, {"#side": cb, "#front": cf, "#top": ct}))

    # 13) shrine_cedar_lattice (NEW: 32x32 weathered kumiko lattice + torn yellowed shoji paper)
    lat = tex32()
    ld = ImageDraw.Draw(lat)
    # Torn yellowed shoji backing
    for y in range(32):
        for x in range(32):
            n = fbm(x * 0.8, y * 0.8, 140)
            torn = (10 <= x <= 20 and 12 <= y <= 23 and n > 0.45)
            if not torn:
                lat.putpixel((x, y), rgba(lerp((188, 174, 142), (228, 218, 192), n), 220))
    # Dark weathered cedar kumiko lattice bars
    wood_c = (48, 30, 22, 255)
    wood_hi = (78, 52, 36, 255)
    for pos in (0, 1, 7, 15, 23, 30, 31):
        ld.line([pos, 0, pos, 31], fill=wood_c)
        ld.line([0, pos, 31, pos], fill=wood_c)
    ld.rectangle([2, 2, 29, 29], outline=wood_hi)
    lat.save(TEX_BLOCK / "shrine_cedar_lattice.png")
    lat_m = {
        "render_type": "minecraft:translucent",
        "textures": {"lat": "solarion:block/shrine_cedar_lattice", "particle": "solarion:block/shrine_cedar_lattice"},
        "elements": [{"from": [0, 0, 6.8], "to": [16, 16, 9.2], "faces": _faces_all("#lat")}],
    }
    save_horizontal("shrine_cedar_lattice", lat_m)
    swatches["cedar_lattice"] = lat
    sculpted_previews.append(("朽ちた格子戸\ncedar_lattice", lat_m, {"#lat": lat}))

    # 14) shrine_komainu (NEW: sculpted 3D mossy stone guardian statue with glowing amber eyes!)
    km_eye = ls.copy()
    kmd = ImageDraw.Draw(km_eye)
    kmd.rectangle([3, 10, 12, 19], fill=(38, 38, 42, 255))
    kmd.rectangle([19, 10, 28, 19], fill=(38, 38, 42, 255))
    kmd.ellipse([4, 11, 12, 18], fill=(255, 206, 86, 255))
    kmd.ellipse([20, 11, 28, 18], fill=(255, 206, 86, 255))
    kmd.rectangle([7, 12, 9, 17], fill=(24, 10, 12, 255))
    kmd.rectangle([23, 12, 25, 17], fill=(24, 10, 12, 255))
    kmd.line([2, 8, 13, 10], fill=(42, 44, 46, 255), width=2)
    kmd.line([19, 10, 30, 8], fill=(42, 44, 46, 255), width=2)
    km_eye.save(TEX_BLOCK / "shrine_komainu_face.png")
    km_m = {
        "textures": {
            "stone": "solarion:block/shrine_lantern_stone",
            "face": "solarion:block/shrine_komainu_face",
            "moss": "solarion:block/shrine_mossy_stone",
            "particle": "solarion:block/shrine_lantern_stone",
        },
        "elements": [
            {"from": [2, 0, 2], "to": [14, 3, 14], "faces": _faces_all("#moss")},     # mossy plinth
            {"from": [4.5, 3, 5.5], "to": [11.5, 8.5, 12.5], "faces": _faces_all("#stone")}, # haunches
            {"from": [5.0, 6.0, 3.8], "to": [11.0, 11.2, 8.8], "faces": _faces_all("#stone")}, # arched chest
            {"from": [4.8, 10.6, 3.0], "to": [11.2, 14.4, 8.8], "faces": {
                "north": {"texture": "#face"}, "south": {"texture": "#stone"},
                "east": {"texture": "#stone"}, "west": {"texture": "#stone"},
                "up": {"texture": "#stone"}, "down": {"texture": "#stone"},
            }},
            {"from": [6.0, 10.4, 1.4], "to": [10.0, 12.6, 3.2], "faces": _faces_all("#stone")}, # muzzle
            {"from": [4.5, 14.2, 4.0], "to": [6.5, 16.0, 6.0], "faces": _faces_all("#stone")},  # left ear
            {"from": [9.5, 14.2, 4.0], "to": [11.5, 16.0, 6.0], "faces": _faces_all("#stone")}, # right ear
            {"from": [6.6, 5.0, 12.2], "to": [9.4, 12.4, 14.6], "faces": _faces_all("#stone")}, # curled tail
        ],
    }
    save_horizontal("shrine_komainu", km_m)
    swatches["komainu"] = km_eye
    sculpted_previews.append(("苔むした狛犬像\nkomainu", km_m, {"#stone": ls, "#face": km_eye, "#moss": ms}))

    # 15) shrine_offering_box (NEW: sculpted 3D weathered cedar & iron-banded 賽銭箱)
    ob_top = wp.copy()
    obd = ImageDraw.Draw(ob_top)
    for sx in (5, 10, 15, 20, 25):
        obd.rectangle([sx, 4, sx + 2, 27], fill=(16, 12, 10, 255))
    ob_top.save(TEX_BLOCK / "shrine_offering_grate.png")
    ob_m = {
        "textures": {
            "wood": "solarion:block/shrine_weathered_planks",
            "grate": "solarion:block/shrine_offering_grate",
            "trim": "solarion:block/shrine_torii_beam",
            "particle": "solarion:block/shrine_weathered_planks",
        },
        "elements": [
            {"from": [1, 0, 3], "to": [15, 10, 13], "faces": _faces_all("#wood")},
            {"from": [0.5, 10, 2.5], "to": [15.5, 12.5, 13.5], "faces": {
                "north": {"texture": "#trim"}, "south": {"texture": "#trim"},
                "east": {"texture": "#trim"}, "west": {"texture": "#trim"},
                "up": {"texture": "#grate"}, "down": {"texture": "#wood"},
            }},
        ],
    }
    save_horizontal("shrine_offering_box", ob_m)
    swatches["offering_box"] = ob_top
    sculpted_previews.append(("古びた賽銭箱\noffering_box", ob_m, {"#wood": wp, "#grate": ob_top, "#trim": tb_side}))

    # 16) shrine_ema_rack (NEW: sculpted 3D shrine plaque rack with sloped roof & weathered ema tablets)
    ema_t = tex32()
    ed = ImageDraw.Draw(ema_t)
    # Four tilted/hanging wooden ema prayer tablets with crimson cords
    for ex, ey, ec in ((3, 4, (176, 142, 92)), (11, 6, (164, 132, 86)), (19, 3, (186, 152, 98)), (6, 17, (152, 122, 78)), (17, 18, (172, 138, 88))):
        ed.polygon([(ex, ey + 3), (ex + 4, ey), (ex + 8, ey + 3), (ex + 8, ey + 10), (ex, ey + 10)],
                   fill=rgba(ec), outline=(62, 42, 26, 255))
        ed.line([ex + 4, ey, ex + 4, ey - 3], fill=(182, 36, 40, 255))
        ed.line([ex + 2, ey + 5, ex + 6, ey + 5], fill=(48, 30, 24, 255))
        ed.line([ex + 3, ey + 7, ex + 5, ey + 7], fill=(168, 34, 38, 255))
    ema_t.save(TEX_BLOCK / "shrine_ema_tablets.png")
    ema_m = {
        "render_type": "minecraft:cutout",
        "textures": {
            "wood": "solarion:block/shrine_weathered_planks",
            "roof": "solarion:block/shrine_roof_tile",
            "ema": "solarion:block/shrine_ema_tablets",
            "particle": "solarion:block/shrine_weathered_planks",
        },
        "elements": [
            {"from": [1, 0, 7], "to": [2.8, 13, 9], "faces": _faces_all("#wood")},
            {"from": [13.2, 0, 7], "to": [15, 13, 9], "faces": _faces_all("#wood")},
            {"from": [2, 10, 7.5], "to": [14, 11.2, 8.5], "faces": _faces_all("#wood")},
            {"from": [2, 5, 7.5], "to": [14, 6.2, 8.5], "faces": _faces_all("#wood")},
            {"from": [2.5, 2, 7.9], "to": [13.5, 11, 8.1], "faces": {"north": {"texture": "#ema"}, "south": {"texture": "#ema"}}},
            {"from": [0, 12.6, 4.5], "to": [16, 15.0, 11.5], "faces": _faces_all("#roof")},
            {"from": [0.5, 14.8, 6.2], "to": [15.5, 16.0, 9.8], "faces": _faces_all("#roof")},
        ],
    }
    save_horizontal("shrine_ema_rack", ema_m)
    swatches["ema_rack"] = ema_t
    sculpted_previews.append(("朽ちた絵馬掛け\nema_rack", ema_m, {"#wood": wp, "#roof": rt, "#ema": ema_t}))

    return swatches, sculpted_previews


# ---------------------------------------------------------------------------
# Isometric Software Preview Renderer for 3D Blocks + 32x32 Swatch Grid
# ---------------------------------------------------------------------------
def _rot(p: tuple[float, float, float], axis: str, deg: float) -> tuple[float, float, float]:
    rad = math.radians(deg)
    c, s = math.cos(rad), math.sin(rad)
    x, y, z = p
    if axis == "y":
        return (x * c + z * s, y, -x * s + z * c)
    if axis == "x":
        return (x, y * c - z * s, y * s + z * c)
    return (x * c - y * s, x * s + y * c, z)


def _avg_rgb(img: Image.Image) -> tuple[int, int, int]:
    rs = gs = bs = cnt = 0
    w, h = img.size
    for y in range(h):
        for x in range(w):
            r, g, b, a = img.getpixel((x, y))
            if a > 40:
                rs += r; gs += g; bs += b; cnt += 1
    return (rs // max(1, cnt), gs // max(1, cnt), bs // max(1, cnt))


def render_block_iso(model: dict[str, Any], tex_map: dict[str, Image.Image], size: int = 150) -> Image.Image:
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(out)
    quads = []
    yaw, pitch = -36.0, 26.0
    for el in model["elements"]:
        x0, y0, z0 = el["from"]
        x1, y1, z1 = el["to"]
        rot = el.get("rotation")
        cs = [
            (x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0),
            (x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1),
        ]
        wc = []
        for cx, cy, cz in cs:
            if rot:
                ox, oy, oz = rot["origin"]
                rx, ry, rz = _rot((cx - ox, cy - oy, cz - oz), rot["axis"], rot["angle"])
                cx, cy, cz = ox + rx, oy + ry, oz + rz
            px, py, pz = _rot((cx - 8, -(cy - 8), cz - 8), "y", yaw)
            px, py, pz = _rot((px, py, pz), "x", pitch)
            wc.append((px, py, pz))
        faces = el["faces"]
        defs = [
            ("north", (0, 1, 2, 3), 0.96),
            ("south", (5, 4, 7, 6), 0.78),
            ("west",  (4, 0, 3, 7), 0.84),
            ("east",  (1, 5, 6, 2), 0.72),
            ("up",    (3, 2, 6, 7), 1.12),
            ("down",  (4, 5, 1, 0), 0.56),
        ]
        for fname, idxs, shade in defs:
            if fname not in faces:
                continue
            ref = faces[fname]["texture"]
            timg = tex_map.get(ref)
            if timg is None:
                continue
            pts = [wc[i] for i in idxs]
            depth = sum(p[2] for p in pts) / 4.0
            base_c = _avg_rgb(timg)
            col = (clamp(base_c[0] * shade), clamp(base_c[1] * shade), clamp(base_c[2] * shade))
            quads.append((depth, pts, col, timg))
    quads.sort(key=lambda q: -q[0])
    sc = size / 24.5
    for _, pts, col, timg in quads:
        p0, p1, p2, p3 = [(size / 2 + p[0] * sc, size / 2 + p[1] * sc) for p in pts]
        shade_r = col[0] / max(1, _avg_rgb(timg)[0])
        # Sample an 8x8 crisp grid across each quad so lattice/flames/ofuda/eyes stay sharp
        tw, th = timg.size
        steps = 8
        for gy in range(steps):
            v0, v1 = gy / steps, (gy + 1) / steps
            sy = min(th - 1, int((gy + 0.5) / steps * th))
            for gx in range(steps):
                u0, u1 = gx / steps, (gx + 1) / steps
                sx = min(tw - 1, int((gx + 0.5) / steps * tw))
                r, g, b, a = timg.getpixel((sx, sy))
                if a < 40:
                    continue
                fc = rgba((clamp(r * shade_r), clamp(g * shade_r), clamp(b * shade_r)), a)
                def bl(uu: float, vv: float) -> tuple[float, float]:
                    tx = p0[0] + (p1[0] - p0[0]) * uu
                    ty = p0[1] + (p1[1] - p0[1]) * uu
                    bx = p3[0] + (p2[0] - p3[0]) * uu
                    by = p3[1] + (p2[1] - p3[1]) * uu
                    return (tx + (bx - tx) * vv, ty + (by - ty) * vv)
                d.polygon([bl(u0, v0), bl(u1, v0), bl(u1, v1), bl(u0, v1)], fill=fc)
        d.polygon([p0, p1, p2, p3], outline=rgba((14, 12, 20), 120))
    return out


def render_preview_sheet(
    swatches: dict[str, Image.Image],
    sculpted: list[tuple[str, dict[str, Any], dict[str, Image.Image]]],
) -> None:
    W, H = 1060, 680
    canvas = Image.new("RGBA", (W, H), (14, 15, 26, 255))
    d = ImageDraw.Draw(canvas)
    for y in range(H):
        d.line([0, y, W, y], fill=rgba(lerp((24, 18, 34), (10, 14, 22), y / H)))
    f_title = load_font(25)
    f_sub = load_font(16)
    f_sm = load_font(12)
    d.text((26, 18), "荒れた神社 — 32×32 高解像度テクスチャ & 立体3Dブロック (全20種)", fill=(252, 236, 198, 255), font=f_title)
    d.line([26, 56, W - 26, 56], fill=(196, 54, 54, 210), width=2)

    # Top: 32x32 surface swatch strip (15 swatches cleanly across 2 rows of 8)
    d.text((26, 68), "32×32 Surface Swatches", fill=(172, 226, 250, 255), font=f_sub)
    sw_list = list(swatches.items())
    for i, (name, img) in enumerate(sw_list):
        col = i % 8
        row = i // 8
        x = 24 + col * 127
        y = 98 + row * 124
        d.rounded_rectangle([x, y, x + 118, y + 114], radius=8, fill=(24, 26, 44, 225), outline=(92, 68, 82, 180))
        canvas.alpha_composite(img.resize((80, 80), Image.NEAREST), (x + 19, y + 8))
        d.text((x + 8, y + 92), name[:15], fill=(236, 230, 218, 255), font=f_sm)

    # Add seamless stacked pillar check cleanly on the top-right header strip (no overlap!)
    if "vermilion_pillar" in swatches:
        for k in range(3):
            canvas.alpha_composite(swatches["vermilion_pillar"].resize((20, 20), Image.NEAREST), (W - 220 + k * 20, 20))
        d.text((W - 150, 24), "seamless pillar", fill=(216, 232, 248, 255), font=f_sm)

    # Bottom: 3D isometric renders of sculpted shrine blocks
    d.text((26, 360), "Sculpted 3D Shrine Blocks (灯籠・狛犬・賽銭箱・絵馬掛け・注連縄・篝火・御宝函・格子戸)", fill=(172, 226, 250, 255), font=f_sub)
    for i, (lbl, model, tmap) in enumerate(sculpted):
        col = i % 4
        row = i // 4
        x = 26 + col * 254
        y = 392 + row * 136
        d.rounded_rectangle([x, y, x + 240, y + 126], radius=10, fill=(22, 24, 42, 220), outline=(112, 74, 86, 185))
        iso = render_block_iso(model, tmap, size=116)
        canvas.alpha_composite(iso, (x + 6, y + 5))
        d.text((x + 128, y + 40), lbl, fill=(248, 238, 216, 255), font=f_sm)

    canvas.save(PREV_BUILD / "shrine_architecture_blocks_preview.png")
    canvas.save(PREV_ART / "shrine_architecture_blocks_preview.png")


def main() -> None:
    swatches, sculpted = build_all_blocks()
    render_preview_sheet(swatches, sculpted)
    print(f"Generated {len(swatches)} high-res 32x32 textures and {len(sculpted)} sculpted 3D shrine blocks.")


if __name__ == "__main__":
    main()
