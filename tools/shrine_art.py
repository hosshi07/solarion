#!/usr/bin/env python3
"""Generate all Abandoned Shrine (荒れた神社) art assets & multi-angle 3D previews:
- 9 weathered Japanese horror shrine blocks (blockstates, block models, item models, textures)
- 7 sculpted multi-bone .geo.json entity models + 256x256 multi-material textures + _glow.png:
    shrine_oni, shrine_tengu, shrine_kappa,
    shrine_lantern, shrine_umbrella, shrine_one_eye,
    shrine_nine_tails (boss + player transformation + translucent spectral clones)
- Custom Boss Health Bar (tails.png 80x40, torii.png 28x13, foxfire.png 192x10)
- Nine-Tailed Fox transformation HUD motif (32x32) & 4-skill atlas (96x24)
- Animated 2D item icons (32x384, 12 frames) for shrine_fox_form & shrine_material
- Front / Side / Back UV-textured 3D software-rendered preview sheets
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
MOD_ENT = ASSETS / "models/entity"
TEX_BLOCK = ASSETS / "textures/block"
TEX_ITEM = ASSETS / "textures/item"
TEX_ENT = ASSETS / "textures/entity"
TEX_GUI = ASSETS / "textures/gui"
TEX_BOSS = ASSETS / "textures/gui/boss/shrine_fox"
PREV_BUILD = ROOT / "build/shrine_previews"
PREV_ART = Path(r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc\shrine_previews")

for d in (BLOCKSTATES, MOD_BLOCK, MOD_ITEM, MOD_ENT, TEX_BLOCK, TEX_ITEM, TEX_ENT, TEX_GUI, TEX_BOSS, PREV_BUILD, PREV_ART):
    d.mkdir(parents=True, exist_ok=True)


# ---------------------------------------------------------------------------
# Color & math helpers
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
    return (clamp(c[0]), clamp(c[1]), clamp(c[2]), clamp(a))


def noise2d(x: float, y: float, seed: int = 0) -> float:
    return (
        math.sin(x * 0.77 + y * 0.41 + seed * 1.9) * 0.45
        + math.cos(x * 0.43 - y * 0.89 + seed * 2.1) * 0.35
        + math.sin((x + y) * 1.15 + seed * 0.7) * 0.20
    ) * 0.5 + 0.5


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


def save_json(path: Path, data: Any) -> None:
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


# ---------------------------------------------------------------------------
# Material palettes (deep, mid, light, accent)
# ---------------------------------------------------------------------------
PAL: dict[str, tuple[tuple[int, int, int], tuple[int, int, int], tuple[int, int, int], tuple[int, int, int]]] = {
    "oni_skin":     ((78, 16, 18),   (148, 32, 30),  (196, 56, 46),  (236, 110, 82)),
    "oni_dark":     ((44, 10, 14),   (86, 20, 24),   (124, 34, 34),  (164, 58, 48)),
    "obsidian":     ((14, 12, 20),   (30, 26, 42),   (54, 48, 72),   (94, 84, 122)),
    "iron":         ((28, 30, 38),   (58, 62, 74),   (96, 102, 118), (156, 164, 184)),
    "tiger":        ((118, 78, 22),  (188, 134, 38), (228, 178, 64), (36, 24, 14)),
    "ivory":        ((126, 118, 104),(192, 182, 162),(230, 222, 204),(252, 248, 236)),
    "rope":         ((92, 74, 44),   (144, 118, 72), (186, 158, 104),(218, 198, 148)),
    "paper":        ((148, 138, 122),(204, 194, 174),(236, 228, 212),(188, 52, 46)),
    "tengu_red":    ((96, 16, 18),   (168, 30, 28),  (214, 54, 44),  (248, 118, 86)),
    "tengu_robe":   ((18, 20, 38),   (38, 42, 74),   (66, 72, 114),  (178, 46, 38)),
    "feather":      ((10, 10, 16),   (24, 24, 36),   (44, 46, 68),   (86, 94, 128)),
    "gold":         ((114, 78, 18),  (188, 138, 38), (238, 192, 76), (255, 236, 148)),
    "kappa_skin":   ((34, 62, 34),   (62, 108, 54),  (98, 152, 78),  (148, 192, 108)),
    "kappa_shell":  ((26, 38, 22),   (48, 66, 38),   (78, 98, 56),   (112, 132, 76)),
    "kappa_beak":   ((126, 96, 32),  (184, 144, 52), (222, 184, 82), (248, 218, 124)),
    "water_dish":   ((34, 124, 152), (76, 198, 224), (156, 238, 250),(234, 252, 255)),
    "lantern_paper":((126, 92, 62),  (192, 154, 112),(228, 198, 158),(248, 228, 192)),
    "wood_dark":    ((24, 16, 12),   (48, 32, 24),   (76, 52, 38),   (108, 76, 56)),
    "crimson_lac":  ((66, 12, 18),   (126, 24, 28),  (178, 42, 42),  (228, 86, 72)),
    "tongue":       ((118, 16, 32),  (188, 34, 54),  (234, 72, 92),  (252, 132, 148)),
    "umbrella_oil": ((84, 16, 22),   (148, 28, 34),  (196, 48, 50),  (226, 204, 174)),
    "straw":        ((86, 68, 34),   (138, 112, 58), (182, 152, 86), (214, 188, 118)),
    "slate_kimono": ((26, 30, 44),   (48, 56, 78),   (78, 88, 116),  (118, 128, 158)),
    "eye_amber":    ((168, 78, 12),  (242, 156, 28), (255, 226, 98), (255, 252, 214)),
    "eye_crimson":  ((128, 12, 28),  (218, 32, 56),  (255, 96, 112), (255, 218, 146)),
    "fox_white":    ((162, 160, 172),(212, 210, 220),(242, 240, 246),(255, 255, 255)),
    "fox_silver":   ((112, 116, 136),(158, 162, 184),(204, 208, 224),(234, 238, 248)),
    "fox_mark":     ((108, 16, 22),  (178, 28, 34),  (224, 52, 48),  (255, 114, 88)),
    "foxfire":      ((32, 116, 178), (74, 196, 248), (168, 242, 255),(242, 254, 255)),
    "fox_tip":      ((122, 24, 38),  (198, 48, 62),  (248, 112, 108),(168, 242, 255)),
    "skin_pale":    ((148, 132, 122),(194, 176, 164),(226, 212, 198),(242, 232, 222)),
    "moss":         ((36, 56, 30),   (58, 86, 44),   (86, 118, 60),  (124, 152, 82)),
}

GLOW_TONES = {"water_dish", "eye_amber", "eye_crimson", "foxfire"}


# ---------------------------------------------------------------------------
# UV Packer & Painter for 256x256 entity atlases
# ---------------------------------------------------------------------------
class UVPacker:
    def __init__(self, width: int = 256, height: int = 256):
        self.w = width
        self.h = height
        self.x = 1
        self.y = 1
        self.row_h = 0

    def alloc(self, bw: int, bh: int) -> tuple[int, int]:
        if self.x + bw + 1 > self.w:
            self.x = 1
            self.y += self.row_h + 1
            self.row_h = 0
        if self.y + bh + 1 > self.h:
            raise RuntimeError(f"UV atlas overflow allocating {bw}x{bh} at ({self.x},{self.y})")
        u, v = self.x, self.y
        self.x += bw + 1
        self.row_h = max(self.row_h, bh)
        return u, v


def paint_box_uv(
    base_img: Image.Image,
    glow_img: Image.Image,
    u: int, v: int,
    sx: float, sy: float, sz: float,
    tone: str, seed: int,
    pattern: str = "",
) -> None:
    dx, dy, dz = max(1, math.ceil(sx)), max(1, math.ceil(sy)), max(1, math.ceil(sz))
    c0, c1, c2, c3 = PAL[tone]
    bpx = base_img.load()
    gpx = glow_img.load()
    rng = random.Random(seed * 997 + u * 31 + v)

    faces = [
        (u + dz,          v,      dx, dz, "top"),
        (u + dz + dx,     v,      dx, dz, "bot"),
        (u,               v + dz, dz, dy, "right"),
        (u + dz,          v + dz, dx, dy, "front"),
        (u + dz + dx,     v + dz, dz, dy, "left"),
        (u + dz * 2 + dx, v + dz, dx, dy, "back"),
    ]
    for fx, fy, fw, fh, fname in faces:
        bias = {"top": 0.22, "front": 0.14, "left": 0.04, "right": -0.02, "back": -0.05, "bot": -0.20}[fname]
        for py in range(fh):
            for px in range(fw):
                tx, ty = fx + px, fy + py
                if not (0 <= tx < 256 and 0 <= ty < 256):
                    continue
                n = noise2d(px + u * 0.13, py + v * 0.17, seed)
                edge = (px == 0 or px == fw - 1 or py == 0 or py == fh - 1)
                t = max(0.0, min(1.0, 0.48 + bias + (n - 0.5) * 0.44))
                if edge and tone in ("obsidian", "iron", "gold", "kappa_shell", "wood_dark", "crimson_lac"):
                    t = max(0.0, t - 0.14) if fname != "top" else min(1.0, t + 0.12)
                col = lerp_rgb(c0, c1, t * 2.0) if t < 0.5 else lerp_rgb(c1, c2, (t - 0.5) * 2.0)
                gcol = (0, 0, 0, 0)

                if pattern == "tiger":
                    stripe = math.sin(px * 1.15 + py * 0.55 + n * 1.4)
                    if stripe > 0.48:
                        col = c3
                elif pattern == "rope":
                    twist = (px + py) % 3
                    col = c0 if twist == 0 else (c2 if twist == 2 else c1)
                elif pattern == "ribs":
                    if py % 3 == 0:
                        col = lerp_rgb(col, PAL["wood_dark"][0], 0.55)
                    elif rng.random() < 0.08:
                        col = lerp_rgb(col, PAL["wood_dark"][1], 0.45)
                elif pattern == "umbrella":
                    if (px + (0 if fname in ("top", "bot") else 0)) % 3 == 0:
                        col = PAL["umbrella_oil"][3] if fname == "top" else lerp_rgb(col, PAL["wood_dark"][1], 0.4)
                elif pattern == "shrine_fur":
                    # Pure ivory-white fur with cool silver-blue tuft shading (NO bottom red bleed!)
                    if fname == "bot":
                        col = lerp_rgb(PAL["fox_silver"][0], PAL["fox_silver"][2], n)
                    elif py % 2 == 0 and (px + py) % 3 == 0:
                        col = lerp_rgb(PAL["fox_white"][0], PAL["fox_white"][2], n)
                    else:
                        col = lerp_rgb(PAL["fox_white"][1], PAL["fox_white"][3], 0.45 + 0.55 * n)
                elif pattern == "tail_tip":
                    # Crisp 3-band ivory -> vermilion -> glowing cyan foxfire tip along tail length
                    frac = (py if fname in ("front", "back") else px) / max(1, (fh - 1 if fname in ("front", "back") else fw - 1))
                    if fname in ("top", "bot"):
                        frac = py / max(1, fh - 1)
                    if frac < 0.35:
                        col = lerp_rgb(PAL["fox_white"][2], PAL["fox_white"][3], n * 0.5)
                    elif frac < 0.68:
                        col = lerp_rgb(PAL["fox_mark"][1], PAL["fox_mark"][2], (frac - 0.35) / 0.33)
                        gcol = rgba(PAL["fox_mark"][2], 125)
                    else:
                        col = lerp_rgb(PAL["foxfire"][1], PAL["foxfire"][3], (frac - 0.68) / 0.32)
                        gcol = rgba(col, 235)
                elif pattern == "eye_face" and fname == "front":
                    cx, cy = (fw - 1) / 2.0, (fh - 1) / 2.0
                    dist = math.hypot((px - cx) / max(1.0, fw * 0.42), (py - cy) / max(1.0, fh * 0.42))
                    if dist < 0.36:
                        col = (12, 4, 10)
                        gcol = (0, 0, 0, 0)
                    elif dist < 0.72:
                        col = lerp_rgb(PAL["eye_amber"][1], PAL["eye_amber"][3], 1.0 - dist)
                        gcol = rgba(col, 240)
                    elif dist < 0.96:
                        col = (242, 236, 224)
                        gcol = rgba((255, 220, 140), 75)
                elif pattern == "oni_face" and fname == "front":
                    if py == fh // 2 - 1 and px in (1, 2, fw - 3, fw - 2):
                        col = PAL["eye_amber"][2]
                        gcol = rgba(PAL["eye_amber"][2], 235)
                    elif py >= fh - 3 and px in (1, fw - 2):
                        col = PAL["ivory"][3]
                    elif py == fh - 2 and 1 < px < fw - 2:
                        col = (28, 6, 10)
                elif pattern == "tengu_face" and fname == "front":
                    if py == fh // 2 - 1 and (px == 1 or px == fw - 2):
                        col = PAL["eye_amber"][2]
                        gcol = rgba(PAL["eye_amber"][2], 220)
                    elif py == 1 and 1 <= px <= fw - 2:
                        col = (232, 228, 222)
                elif pattern == "fox_face" and fname == "front":
                    # Fierce slitted golden-crimson fox eyes & shrine markings
                    if py in (fh // 2 - 1, fh // 2) and px in (1, 2, fw - 3, fw - 2):
                        if px in (2, fw - 3) and py == fh // 2:
                            col = (20, 4, 8)
                        else:
                            col = PAL["eye_crimson"][3] if py == fh // 2 - 1 else PAL["eye_amber"][1]
                            gcol = rgba(PAL["eye_crimson"][2], 245)
                    elif py >= fh // 2 + 1 and (px == 0 or px == fw - 1):
                        col = PAL["fox_mark"][1]
                        gcol = rgba(PAL["fox_mark"][2], 95)
                    elif py == 1 and px == fw // 2:
                        col = PAL["fox_mark"][2]
                        gcol = rgba(PAL["fox_mark"][2], 140)
                elif pattern == "shell_cracks":
                    if (px + py * 2) % 5 == 0 or (px * 2 - py) % 7 == 0:
                        col = PAL["kappa_shell"][0]
                    elif n > 0.68:
                        col = PAL["moss"][2]
                elif pattern == "robe_trim":
                    if py >= fh - 2 and fname in ("front", "back", "left", "right"):
                        col = c3
                    elif px == 0 or px == fw - 1:
                        col = lerp_rgb(col, c0, 0.35)
                elif pattern == "iron_studs":
                    if (px + py) % 2 == 0 and n > 0.52:
                        col = PAL["iron"][3]
                elif pattern == "kappa_face" and fname == "front":
                    if py == 2 and px in (1, fw - 2):
                        col = PAL["eye_amber"][2]
                        gcol = rgba(PAL["eye_amber"][2], 215)
                elif pattern == "feather_tip":
                    if py >= fh - 2:
                        col = lerp_rgb(c2, c3, 0.6)
                elif pattern == "shide":
                    col = lerp_rgb(PAL["paper"][1], PAL["paper"][2], n)
                    if py == 1 and fname in ("front", "back"):
                        col = PAL["fox_mark"][1]
                        gcol = rgba(PAL["fox_mark"][2], 80)

                if tone in GLOW_TONES and gcol[3] == 0:
                    col = lerp_rgb(c1, c3, 0.42 + 0.58 * n)
                    gcol = rgba(col, 235)
                elif tone == "gold" and n > 0.72:
                    col = c3
                    gcol = rgba(c3, 95)

                bpx[tx, ty] = rgba(col)
                if gcol[3] > 0:
                    gpx[tx, ty] = gcol


class GeoBuilder:
    def __init__(self, name: str):
        self.name = name
        self.packer = UVPacker(256, 256)
        self.base = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
        self.glow = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
        self.parts: list[dict[str, Any]] = []
        self._seed = 1

    def box(
        self,
        origin: list[float],
        size: list[float],
        tone: str,
        rotation: list[Any] | None = None,
        pattern: str = "",
    ) -> dict[str, Any]:
        dx, dy, dz = max(1, math.ceil(size[0])), max(1, math.ceil(size[1])), max(1, math.ceil(size[2]))
        u, v = self.packer.alloc(2 * (dx + dz), dy + dz)
        paint_box_uv(self.base, self.glow, u, v, size[0], size[1], size[2], tone, self._seed, pattern)
        self._seed += 1
        bx: dict[str, Any] = {"origin": origin, "size": size, "uv": [u, v]}
        if rotation is not None:
            bx["rotation"] = rotation
        return bx

    def part(self, name: str, parent: str | None, pivot: list[float], boxes: list[dict[str, Any]]) -> None:
        self.parts.append({"name": name, "parent": parent, "pivot": pivot, "boxes": boxes})

    def save(self) -> tuple[dict[str, Any], Image.Image, Image.Image]:
        geo = {"texture_size": [256, 256], "parts": self.parts}
        save_json(MOD_ENT / f"{self.name}.geo.json", geo)
        self.base.save(TEX_ENT / f"{self.name}.png")
        self.glow.save(TEX_ENT / f"{self.name}_glow.png")
        return geo, self.base, self.glow


# ---------------------------------------------------------------------------
# 1. Nine Weathered Japanese Horror Shrine Blocks
# ---------------------------------------------------------------------------
def _tex16() -> Image.Image:
    return Image.new("RGBA", (16, 16), (0, 0, 0, 0))


def _save_block_simple(name: str, tex: Image.Image, parent: str = "minecraft:block/cube_all") -> None:
    tex.save(TEX_BLOCK / f"{name}.png")
    save_json(MOD_BLOCK / f"{name}.json", {"parent": parent, "textures": {"all": f"solarion:block/{name}"}})
    save_json(BLOCKSTATES / f"{name}.json", {"variants": {"": {"model": f"solarion:block/{name}"}}})
    save_json(MOD_ITEM / f"{name}.json", {"parent": f"solarion:block/{name}"})


def generate_shrine_blocks() -> dict[str, Image.Image]:
    icons: dict[str, Image.Image] = {}

    # 1) shrine_vermilion_pillar (peeling vermilion + creeping moss)
    side = _tex16()
    top = _tex16()
    spx, tpx = side.load(), top.load()
    rng = random.Random(101)
    for y in range(16):
        for x in range(16):
            n = noise2d(x * 0.9, y * 0.5, 11)
            wood_grain = math.sin(x * 2.1 + n * 1.4) * 0.5 + 0.5
            # Peeling vermilion down to dark cedar
            if n < 0.25 or (y > 11 and n < 0.48):
                c = lerp_rgb((44, 24, 20), (88, 52, 38), wood_grain)
            else:
                c = lerp_rgb((108, 22, 22), (186, 44, 34), wood_grain * 0.8 + n * 0.2)
            # Creeping moss at bottom & cracks
            if (y >= 12 and rng.random() < 0.55) or (y >= 9 and n > 0.78):
                c = lerp_rgb((36, 62, 30), (82, 118, 54), n)
            # Dark horizontal weathering seam
            if y in (2, 13):
                c = lerp_rgb(c, (24, 14, 14), 0.35)
            spx[x, y] = rgba(c)
            # Concentric wood end rings
            r = math.hypot(x - 7.5, y - 7.5)
            if r > 6.6:
                tc = lerp_rgb((98, 24, 22), (156, 38, 30), n)
            else:
                ring = math.sin(r * 2.4) * 0.5 + 0.5
                tc = lerp_rgb((48, 28, 20), (112, 72, 48), ring)
            tpx[x, y] = rgba(tc)
    side.save(TEX_BLOCK / "shrine_vermilion_pillar.png")
    top.save(TEX_BLOCK / "shrine_vermilion_pillar_top.png")
    save_json(MOD_BLOCK / "shrine_vermilion_pillar.json", {
        "parent": "minecraft:block/cube_column",
        "textures": {
            "end": "solarion:block/shrine_vermilion_pillar_top",
            "side": "solarion:block/shrine_vermilion_pillar",
        },
    })
    save_json(BLOCKSTATES / "shrine_vermilion_pillar.json", {
        "variants": {
            "axis=x": {"model": "solarion:block/shrine_vermilion_pillar", "x": 90, "y": 90},
            "axis=y": {"model": "solarion:block/shrine_vermilion_pillar"},
            "axis=z": {"model": "solarion:block/shrine_vermilion_pillar", "x": 90},
        }
    })
    save_json(MOD_ITEM / "shrine_vermilion_pillar.json", {"parent": "solarion:block/shrine_vermilion_pillar"})
    icons["shrine_vermilion_pillar"] = side

    # 2) shrine_weathered_planks (aged dark cedar timber with moss seams)
    planks = _tex16()
    ppx = planks.load()
    rng = random.Random(102)
    for y in range(16):
        row = y // 4
        seam_x = (row * 5 + 3) % 16
        for x in range(16):
            n = noise2d(x * 0.7, y * 0.9, 22)
            g = math.sin(y * 1.8 + x * 0.35 + n * 1.6) * 0.5 + 0.5
            c = lerp_rgb((36, 24, 20), (88, 60, 44), g * 0.75 + n * 0.25)
            if y % 4 == 0 or x == seam_x:
                c = (20, 14, 12)
                if rng.random() < 0.36:
                    c = lerp_rgb((42, 68, 34), (78, 112, 50), n)
            elif (row == 2 and x in (6, 7, 8) and y % 4 == 2):
                c = (22, 14, 12)
            ppx[x, y] = rgba(c)
    _save_block_simple("shrine_weathered_planks", planks)
    icons["shrine_weathered_planks"] = planks

    # 3) shrine_mossy_stone (cracked mossy flagstone)
    stone = _tex16()
    stpx = stone.load()
    rng = random.Random(103)
    for y in range(16):
        for x in range(16):
            n = noise2d(x * 0.9, y * 0.9, 33)
            c = lerp_rgb((52, 52, 58), (108, 108, 112), n)
            mortar = (y in (0, 8)) or (y < 8 and x == 8) or (y >= 8 and x == 0)
            crack = (abs(x - y - 2) <= 0 and 3 <= y <= 11) or (x == 12 and 2 <= y <= 6)
            if mortar or crack:
                if rng.random() < 0.65:
                    c = lerp_rgb((36, 60, 32), (82, 116, 52), n)
                else:
                    c = (28, 28, 32)
            elif n > 0.72 and rng.random() < 0.45:
                c = lerp_rgb((42, 68, 36), (92, 124, 58), n)
            stpx[x, y] = rgba(c)
    _save_block_simple("shrine_mossy_stone", stone)
    icons["shrine_mossy_stone"] = stone

    # 4) shrine_roof_tile (dark charcoal-indigo kawara tile)
    tile = _tex16()
    tlpx = tile.load()
    for y in range(16):
        for x in range(16):
            n = noise2d(x * 0.8, y * 0.8, 44)
            wave = math.sin(x * math.pi / 4.0) * 0.5 + 0.5
            row_band = (y % 8) / 7.0
            c = lerp_rgb((18, 20, 30), (54, 58, 76), wave * 0.55 + row_band * 0.25 + n * 0.20)
            if y % 8 == 7:
                c = (12, 14, 22)
            elif y % 8 == 0:
                c = lerp_rgb(c, (96, 104, 128), 0.35)
            if n > 0.80:
                c = lerp_rgb(c, (52, 76, 44), 0.5)
            tlpx[x, y] = rgba(c)
    _save_block_simple("shrine_roof_tile", tile)
    icons["shrine_roof_tile"] = tile

    # 5) shrine_stone_lantern (3D mossy stone toro lantern, state=0 amber / 1 foxfire / 2 gold)
    l_stone = _tex16()
    lspx = l_stone.load()
    for y in range(16):
        for x in range(16):
            n = noise2d(x, y, 55)
            c = lerp_rgb((58, 60, 62), (118, 118, 116), n)
            if y >= 11 and n > 0.55:
                c = lerp_rgb((40, 68, 34), (84, 116, 52), n)
            lspx[x, y] = rgba(c)
    l_stone.save(TEX_BLOCK / "shrine_lantern_stone.png")

    light_palettes = {
        0: ((122, 54, 14), (218, 128, 32), (255, 214, 118)),  # sealed dim amber
        1: ((28, 98, 168), (78, 198, 248), (196, 248, 255)),  # unsealed foxfire cyan
        2: ((168, 112, 22),(242, 192, 62), (255, 244, 186)),  # purified gold
    }
    for st, (c0, c1, c2) in light_palettes.items():
        win = _tex16()
        wpx = win.load()
        for y in range(16):
            for x in range(16):
                if x in (0, 15) or y in (0, 15) or x in (7, 8) or y in (7, 8):
                    wpx[x, y] = (34, 28, 24, 255)
                else:
                    d = math.hypot(x - 7.5, y - 7.5) / 8.5
                    col = lerp_rgb(c2, c1, min(1.0, d * 1.1)) if d < 0.55 else lerp_rgb(c1, c0, (d - 0.55) / 0.45)
                    wpx[x, y] = rgba(col)
        win.save(TEX_BLOCK / f"shrine_lantern_light_{st}.png")
        save_json(MOD_BLOCK / f"shrine_stone_lantern_{st}.json", {
            "textures": {
                "stone": "solarion:block/shrine_lantern_stone",
                "light": f"solarion:block/shrine_lantern_light_{st}",
                "particle": "solarion:block/shrine_lantern_stone",
            },
            "elements": [
                {"from": [4, 0, 4], "to": [12, 2, 12], "faces": {f: {"texture": "#stone"} for f in ("north", "south", "east", "west", "up", "down")}},
                {"from": [6, 2, 6], "to": [10, 7, 10], "faces": {f: {"texture": "#stone"} for f in ("north", "south", "east", "west", "up", "down")}},
                {"from": [4, 7, 4], "to": [12, 8, 12], "faces": {f: {"texture": "#stone"} for f in ("north", "south", "east", "west", "up", "down")}},
                {"from": [5, 8, 5], "to": [11, 12, 11], "faces": {
                    "north": {"texture": "#light"}, "south": {"texture": "#light"},
                    "east": {"texture": "#light"}, "west": {"texture": "#light"},
                    "up": {"texture": "#stone"}, "down": {"texture": "#stone"},
                }},
                {"from": [2, 12, 2], "to": [14, 14, 14], "faces": {f: {"texture": "#stone"} for f in ("north", "south", "east", "west", "up", "down")}},
                {"from": [4, 14, 4], "to": [12, 15, 12], "faces": {f: {"texture": "#stone"} for f in ("north", "south", "east", "west", "up", "down")}},
                {"from": [7, 15, 7], "to": [9, 16, 9], "faces": {f: {"texture": "#stone"} for f in ("north", "south", "east", "west", "up", "down")}},
            ],
        })
    save_json(BLOCKSTATES / "shrine_stone_lantern.json", {
        "variants": {
            "state=0": {"model": "solarion:block/shrine_stone_lantern_0"},
            "state=1": {"model": "solarion:block/shrine_stone_lantern_1"},
            "state=2": {"model": "solarion:block/shrine_stone_lantern_2"},
        }
    })
    save_json(MOD_ITEM / "shrine_stone_lantern.json", {"parent": "solarion:block/shrine_stone_lantern_1"})
    icons["shrine_stone_lantern"] = Image.open(TEX_BLOCK / "shrine_lantern_light_1.png")

    # 6) shrine_shimenawa (3D twisted straw rope + tattered paper shide)
    rope_t = _tex16()
    rpx = rope_t.load()
    for y in range(16):
        for x in range(16):
            tw = (x + y) % 4
            c = [(92, 72, 40), (144, 118, 68), (186, 158, 98), (126, 100, 56)][tw]
            rpx[x, y] = rgba(c)
    rope_t.save(TEX_BLOCK / "shrine_shimenawa_rope.png")
    shide_t = _tex16()
    sdpx = shide_t.load()
    for y in range(16):
        for x in range(16):
            if (y < 6 and 5 <= x <= 10) or (6 <= y < 11 and 4 <= x <= 9) or (11 <= y < 15 and 6 <= x <= 11):
                c = lerp_rgb((196, 188, 172), (240, 234, 222), noise2d(x, y, 66))
                if y == 14 and x % 2 == 0:
                    continue
                if y == 2 and 6 <= x <= 9:
                    c = (182, 44, 42)
                sdpx[x, y] = rgba(c)
    shide_t.save(TEX_BLOCK / "shrine_shimenawa_shide.png")
    save_json(MOD_BLOCK / "shrine_shimenawa.json", {
        "textures": {
            "rope": "solarion:block/shrine_shimenawa_rope",
            "shide": "solarion:block/shrine_shimenawa_shide",
            "particle": "solarion:block/shrine_shimenawa_rope",
        },
        "elements": [
            {"from": [0, 10, 6], "to": [16, 14, 10], "faces": {f: {"texture": "#rope"} for f in ("north", "south", "east", "west", "up", "down")}},
            {"from": [2, 10.5, 5.5], "to": [5, 13.5, 10.5], "faces": {f: {"texture": "#rope"} for f in ("north", "south", "east", "west", "up", "down")}},
            {"from": [11, 10.5, 5.5], "to": [14, 13.5, 10.5], "faces": {f: {"texture": "#rope"} for f in ("north", "south", "east", "west", "up", "down")}},
            {"from": [2, 2, 7.9], "to": [6, 10, 8.1], "faces": {"north": {"texture": "#shide"}, "south": {"texture": "#shide"}}},
            {"from": [10, 3, 7.9], "to": [14, 10, 8.1], "faces": {"north": {"texture": "#shide"}, "south": {"texture": "#shide"}}},
        ],
    })
    save_json(BLOCKSTATES / "shrine_shimenawa.json", {
        "variants": {
            "facing=north": {"model": "solarion:block/shrine_shimenawa"},
            "facing=south": {"model": "solarion:block/shrine_shimenawa", "y": 180},
            "facing=east":  {"model": "solarion:block/shrine_shimenawa", "y": 90},
            "facing=west":  {"model": "solarion:block/shrine_shimenawa", "y": 270},
        }
    })
    save_json(MOD_ITEM / "shrine_shimenawa.json", {"parent": "solarion:block/shrine_shimenawa"})
    icons["shrine_shimenawa"] = rope_t

    # 7) shrine_seal_barrier (animated translucent crimson-violet ofuda talisman barrier)
    frames = 4
    seal_img = Image.new("RGBA", (16, 16 * frames), (0, 0, 0, 0))
    for fr in range(frames):
        d = ImageDraw.Draw(seal_img)
        oy = fr * 16
        pulse = 0.72 + 0.28 * math.sin(fr * math.pi / 2.0)
        for y in range(16):
            for x in range(16):
                diag = abs(((x + y + fr * 2) % 8) - 4)
                if diag == 0:
                    seal_img.putpixel((x, oy + y), rgba((224, 58, 92), int(175 * pulse)))
                else:
                    seal_img.putpixel((x, oy + y), rgba((68, 18, 48), int(92 * pulse)))
        # Floating glowing ofuda talisman strip in center
        d.rectangle([6, oy + 2, 9, oy + 13], fill=rgba((236, 224, 198), 220))
        d.rectangle([7, oy + 4, 8, oy + 11], fill=rgba((198, 28, 46), 245))
        seal_img.putpixel((7, oy + 3), rgba((255, 196, 98), 255))
    seal_img.save(TEX_BLOCK / "shrine_seal_barrier.png")
    save_json(TEX_BLOCK / "shrine_seal_barrier.png.mcmeta", {"animation": {"frametime": 5, "interpolate": True}})
    save_json(MOD_BLOCK / "shrine_seal_barrier.json", {
        "parent": "minecraft:block/cube_all",
        "render_type": "minecraft:translucent",
        "textures": {"all": "solarion:block/shrine_seal_barrier"},
    })
    save_json(BLOCKSTATES / "shrine_seal_barrier.json", {"variants": {"": {"model": "solarion:block/shrine_seal_barrier"}}})
    save_json(MOD_ITEM / "shrine_seal_barrier.json", {"parent": "solarion:block/shrine_seal_barrier"})
    icons["shrine_seal_barrier"] = seal_img.crop((0, 0, 16, 16))

    # 8) shrine_foxfire_brazier (3D mossy bowl + animated foxfire spirit flame)
    ff_img = Image.new("RGBA", (16, 16 * 6), (0, 0, 0, 0))
    for fr in range(6):
        oy = fr * 16
        ph = fr * math.tau / 6.0
        for y in range(16):
            for x in range(16):
                sway = math.sin(ph + y * 0.45) * 1.15
                dx = abs((x - 7.5) - sway * (1.0 - y / 15.0))
                h = 1.0 - y / 15.0
                r = 4.6 * math.sin(min(1.0, max(0.0, (y - 1) / 14.0)) * math.pi)
                if dx < r and 1 <= y <= 15:
                    frac = dx / max(0.1, r)
                    if frac < 0.35 and y > 6:
                        c = (242, 254, 255)
                    elif frac < 0.68:
                        c = lerp_rgb((116, 232, 255), (56, 152, 238), frac)
                    else:
                        c = lerp_rgb((56, 152, 238), (34, 62, 168), frac)
                    ff_img.putpixel((x, oy + y), rgba(c, clamp(235 * (1.0 - 0.35 * h * frac))))
    ff_img.save(TEX_BLOCK / "shrine_foxfire_flame.png")
    save_json(TEX_BLOCK / "shrine_foxfire_flame.png.mcmeta", {"animation": {"frametime": 3, "interpolate": True}})
    save_json(MOD_BLOCK / "shrine_foxfire_brazier.json", {
        "render_type": "minecraft:translucent",
        "textures": {
            "stone": "solarion:block/shrine_lantern_stone",
            "flame": "solarion:block/shrine_foxfire_flame",
            "particle": "solarion:block/shrine_foxfire_flame",
        },
        "elements": [
            {"from": [4, 0, 4], "to": [12, 2, 12], "faces": {f: {"texture": "#stone"} for f in ("north", "south", "east", "west", "up", "down")}},
            {"from": [5, 2, 5], "to": [11, 5, 11], "faces": {f: {"texture": "#stone"} for f in ("north", "south", "east", "west", "up", "down")}},
            {"from": [3, 5, 3], "to": [13, 8, 13], "faces": {f: {"texture": "#stone"} for f in ("north", "south", "east", "west", "up", "down")}},
            {"from": [2.5, 7, 8], "to": [13.5, 16, 8], "shade": False, "rotation": {"origin": [8, 8, 8], "axis": "y", "angle": 45},
             "faces": {"north": {"texture": "#flame"}, "south": {"texture": "#flame"}}},
            {"from": [2.5, 7, 8], "to": [13.5, 16, 8], "shade": False, "rotation": {"origin": [8, 8, 8], "axis": "y", "angle": -45},
             "faces": {"north": {"texture": "#flame"}, "south": {"texture": "#flame"}}},
        ],
    })
    save_json(BLOCKSTATES / "shrine_foxfire_brazier.json", {"variants": {"": {"model": "solarion:block/shrine_foxfire_brazier"}}})
    save_json(MOD_ITEM / "shrine_foxfire_brazier.json", {"parent": "solarion:block/shrine_foxfire_brazier"})
    icons["shrine_foxfire_brazier"] = ff_img.crop((0, 0, 16, 16))

    # 9) shrine_treasure_chest (ornate crimson-lacquer & gold Japanese shrine coffer)
    c_body = _tex16()
    c_front = _tex16()
    c_top = _tex16()
    d_b, d_f, d_t = ImageDraw.Draw(c_body), ImageDraw.Draw(c_front), ImageDraw.Draw(c_top)
    d_b.rectangle([0, 0, 15, 15], fill=(116, 22, 26, 255))
    d_b.rectangle([0, 0, 15, 15], outline=(218, 174, 62, 255))
    d_b.line([0, 7, 15, 7], fill=(22, 12, 14, 255))
    d_b.line([0, 8, 15, 8], fill=(218, 174, 62, 255))
    c_front.paste(c_body)
    # Ornate fox-crest & golden sacred clasp
    d_f.rectangle([5, 5, 10, 10], fill=(238, 192, 76, 255), outline=(92, 58, 14, 255))
    d_f.rectangle([6, 6, 9, 9], fill=(82, 214, 248, 255))
    d_f.rectangle([7, 7, 8, 8], fill=(242, 254, 255, 255))
    d_t.rectangle([0, 0, 15, 15], fill=(128, 24, 28, 255), outline=(228, 184, 72, 255))
    d_t.rectangle([2, 2, 13, 13], outline=(182, 136, 38, 255))
    d_t.line([0, 7, 15, 7], fill=(238, 196, 82, 255))
    d_t.line([7, 0, 7, 15], fill=(238, 196, 82, 255))
    d_t.rectangle([6, 6, 9, 9], fill=(255, 232, 132, 255))
    c_body.save(TEX_BLOCK / "shrine_chest_side.png")
    c_front.save(TEX_BLOCK / "shrine_chest_front.png")
    c_top.save(TEX_BLOCK / "shrine_chest_top.png")
    save_json(MOD_BLOCK / "shrine_treasure_chest.json", {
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
            {"from": [0.5, 9, 0.5], "to": [15.5, 13, 15.5], "faces": {
                "north": {"texture": "#front"}, "south": {"texture": "#side"},
                "east": {"texture": "#side"}, "west": {"texture": "#side"},
                "up": {"texture": "#top"}, "down": {"texture": "#side"},
            }},
            {"from": [6.5, 6.5, 0], "to": [9.5, 10.5, 1], "faces": {f: {"texture": "#front"} for f in ("north", "south", "east", "west", "up", "down")}},
        ],
    })
    save_json(BLOCKSTATES / "shrine_treasure_chest.json", {
        "variants": {
            "facing=north": {"model": "solarion:block/shrine_treasure_chest"},
            "facing=south": {"model": "solarion:block/shrine_treasure_chest", "y": 180},
            "facing=east":  {"model": "solarion:block/shrine_treasure_chest", "y": 90},
            "facing=west":  {"model": "solarion:block/shrine_treasure_chest", "y": 270},
        }
    })
    save_json(MOD_ITEM / "shrine_treasure_chest.json", {"parent": "solarion:block/shrine_treasure_chest"})
    icons["shrine_treasure_chest"] = c_front
    return icons


# ---------------------------------------------------------------------------
# 2. Seven Sculpted Multi-Bone Yokai Entity Models
# ---------------------------------------------------------------------------
def build_oni() -> tuple[dict[str, Any], Image.Image, Image.Image]:
    g = GeoBuilder("shrine_oni")
    # Tall muscular crimson horned oni (~2.6 blocks)
    g.part("body", None, [0, 8, 0], [
        g.box([-7, -14, -4.5], [14, 12, 9], "oni_skin"),
        g.box([-5.5, -12, -5.2], [11, 5, 1.5], "oni_dark"),
        g.box([-6.5, -2, -4.2], [13, 5, 8.4], "tiger", pattern="tiger"),
        g.box([-7.2, -2.5, -4.8], [14.4, 2.2, 9.6], "rope", pattern="rope"),
        # Back shimenawa knot & shide tails
        g.box([-3, -4, 4.2], [6, 5, 2.5], "rope", pattern="rope"),
        g.box([-2.2, -0.5, 5.2], [1.8, 5.5, 0.8], "paper", rotation=[[0, 0, 5.2], "z", 12], pattern="shide"),
        g.box([0.5, -0.5, 5.2], [1.8, 5.5, 0.8], "paper", rotation=[[0, 0, 5.2], "z", -12], pattern="shide"),
        # Loincloth front/back flaps
        g.box([-4.5, 2.2, -4.6], [9, 6, 1.4], "tiger", pattern="tiger"),
        g.box([-4.5, 2.2, 3.2], [9, 5.5, 1.4], "tiger", pattern="tiger"),
    ])
    g.part("head", "body", [0, -14, 0], [
        g.box([-5, -9, -4.5], [10, 9, 9], "oni_skin", pattern="oni_face"),
        g.box([-5.5, -10.2, -4.8], [11, 3.2, 9.6], "obsidian"),  # wild hair
        g.box([-6.2, -8, -2], [1.5, 6, 5], "obsidian"),
        g.box([4.7, -8, -2], [1.5, 6, 5], "obsidian"),
        g.box([-3.5, -10.5, 3.8], [7, 7, 2.5], "obsidian"),
        # Curved obsidian horns
        g.box([-4.2, -16, -2.2], [2.2, 7, 2.2], "obsidian", rotation=[[-3, -10, -1], "z", -22]),
        g.box([2.0, -16, -2.2], [2.2, 7, 2.2], "obsidian", rotation=[[3, -10, -1], "z", 22]),
        g.box([-3.6, -13.5, -2.8], [1.4, 2, 1.4], "gold"),
        g.box([2.2, -13.5, -2.8], [1.4, 2, 1.4], "gold"),
    ])
    g.part("left_arm", "body", [-9.5, -12, 0], [
        g.box([-3, -2.5, -3.8], [6.5, 5.5, 7.6], "oni_dark"),  # shoulder pad
        g.box([-2.2, 2.5, -2.5], [5, 10, 5], "oni_skin"),
        g.box([-2.6, 8.5, -2.9], [5.8, 2.5, 5.8], "iron", pattern="iron_studs"),  # bracer
    ])
    g.part("right_arm", "body", [9.5, -12, 0], [
        g.box([-3.5, -2.5, -3.8], [6.5, 5.5, 7.6], "oni_dark"),
        g.box([-2.8, 2.5, -2.5], [5, 10, 5], "oni_skin"),
        g.box([-3.2, 8.5, -2.9], [5.8, 2.5, 5.8], "iron", pattern="iron_studs"),
        # Heavy iron-studded Kanabo club
        g.box([-1.8, 10.5, -13], [3.6, 3.6, 22], "iron", rotation=[[0, 12, -1], "x", 18], pattern="iron_studs"),
        g.box([-2.4, 9.8, -19], [4.8, 5, 10], "obsidian", rotation=[[0, 12, -1], "x", 18], pattern="iron_studs"),
        g.box([-1.2, 9.0, -16], [1.2, 6.6, 1.2], "gold", rotation=[[0, 12, -1], "x", 18]),
    ])
    g.part("left_leg", "body", [-4.0, 2, 0], [
        g.box([-2.5, 0, -2.8], [5, 10, 5.6], "oni_skin"),
        g.box([-2.8, 8.5, -3.2], [5.6, 3.5, 6.4], "iron"),
    ])
    g.part("right_leg", "body", [4.0, 2, 0], [
        g.box([-2.5, 0, -2.8], [5, 10, 5.6], "oni_skin"),
        g.box([-2.8, 8.5, -3.2], [5.6, 3.5, 6.4], "iron"),
    ])
    return g.save()


def build_tengu() -> tuple[dict[str, Any], Image.Image, Image.Image]:
    g = GeoBuilder("shrine_tengu")
    g.part("body", None, [0, 8, 0], [
        g.box([-4.8, -12, -3.2], [9.6, 13, 6.4], "tengu_robe", pattern="robe_trim"),
        g.box([-5.2, -3, -3.5], [10.4, 2.6, 7], "gold"),
        g.box([-3.6, -12.2, -3.6], [7.2, 5, 1.2], "tengu_red"),  # layered chest sash
        g.box([-2.2, -11, -4.1], [1.6, 1.6, 1.2], "ivory"),  # yamabushi pom-pom
        g.box([0.6, -11, -4.1], [1.6, 1.6, 1.2], "ivory"),
        g.box([-4.5, 1, -3.4], [9, 6.5, 6.8], "tengu_robe", pattern="robe_trim"),
    ])
    g.part("head", "body", [0, -12, 0], [
        g.box([-4, -8, -4], [8, 8, 8], "tengu_red", pattern="tengu_face"),
        g.box([-1.0, -4.8, -9.2], [2.0, 2.2, 5.5], "tengu_red"),  # iconic long nose
        g.box([-4.3, -9.2, -4.3], [8.6, 2.4, 8.6], "obsidian"),
        g.box([-1.8, -11.5, -3.8], [3.6, 2.8, 3.6], "crimson_lac"),  # tokin pillbox cap
        g.box([-4.6, -6.5, -2.5], [1.2, 5.5, 5], "obsidian"),
        g.box([3.4, -6.5, -2.5], [1.2, 5.5, 5], "obsidian"),
    ])
    g.part("left_wing", "body", [-4.5, -10, 3.2], [
        g.box([-11, -2.5, 0], [11, 5, 1.4], "feather", rotation=[[-4.5, -10, 3.2], "z", -18]),
        g.box([-17, -1, 0.2], [8, 4.2, 1.2], "feather", rotation=[[-11, -10, 3.2], "z", -8], pattern="feather_tip"),
        g.box([-14, 2.2, 0.4], [10, 4.5, 1.0], "feather", rotation=[[-6, -8, 3.2], "z", 12], pattern="feather_tip"),
        g.box([-9, 5.5, 0.6], [7, 4.0, 0.9], "feather", pattern="feather_tip"),
    ])
    g.part("right_wing", "body", [4.5, -10, 3.2], [
        g.box([0, -2.5, 0], [11, 5, 1.4], "feather", rotation=[[4.5, -10, 3.2], "z", 18]),
        g.box([9, -1, 0.2], [8, 4.2, 1.2], "feather", rotation=[[11, -10, 3.2], "z", 8], pattern="feather_tip"),
        g.box([4, 2.2, 0.4], [10, 4.5, 1.0], "feather", rotation=[[6, -8, 3.2], "z", -12], pattern="feather_tip"),
        g.box([2, 5.5, 0.6], [7, 4.0, 0.9], "feather", pattern="feather_tip"),
    ])
    g.part("left_arm", "body", [-6.2, -10.5, 0], [
        g.box([-2.2, -1, -2.2], [3.8, 9.5, 4.4], "tengu_robe", pattern="robe_trim"),
        g.box([-1.8, 8, -1.8], [3, 2.6, 3.6], "tengu_red"),
    ])
    g.part("right_arm", "body", [6.2, -10.5, 0], [
        g.box([-1.6, -1, -2.2], [3.8, 9.5, 4.4], "tengu_robe", pattern="robe_trim"),
        g.box([-1.2, 8, -1.8], [3, 2.6, 3.6], "tengu_red"),
        # Feathered uchiwa fan (connected cleanly from hand all the way into blade)
        g.box([-0.7, 7.5, -15.4], [1.4, 1.4, 14.8], "wood_dark"),
        g.box([-4.2, 4.6, -15.6], [8.4, 7.0, 1.2], "feather", pattern="feather_tip"),
        g.box([-3.2, 5.6, -15.9], [6.4, 5.0, 0.8], "tengu_red"),
        g.box([-1.1, 7.0, -10.8], [2.2, 2.4, 2.0], "gold"),
    ])
    g.part("left_leg", "body", [-2.4, 5, 0], [
        g.box([-1.8, 0, -2], [3.6, 8.5, 4], "obsidian"),
        g.box([-2.0, 8.5, -2.8], [4.0, 2.2, 5.2], "wood_dark"),  # geta
        g.box([-2.0, 10.2, -0.6], [4.0, 1.8, 1.2], "wood_dark"),
    ])
    g.part("right_leg", "body", [2.4, 5, 0], [
        g.box([-1.8, 0, -2], [3.6, 8.5, 4], "obsidian"),
        g.box([-2.0, 8.5, -2.8], [4.0, 2.2, 5.2], "wood_dark"),
        g.box([-2.0, 10.2, -0.6], [4.0, 1.8, 1.2], "wood_dark"),
    ])
    return g.save()


def build_kappa() -> tuple[dict[str, Any], Image.Image, Image.Image]:
    g = GeoBuilder("shrine_kappa")
    g.part("body", None, [0, 12, 0], [
        g.box([-4.8, -8, -3.5], [9.6, 10, 6.8], "kappa_skin"),
        # Cracked turtle carapace shell on back
        g.box([-5.8, -9.2, 1.8], [11.6, 12, 4.8], "kappa_shell", pattern="shell_cracks"),
        g.box([-6.2, -7.2, 2.4], [12.4, 8, 3.6], "kappa_shell", pattern="shell_cracks"),
        g.box([-3.6, -5.8, -4.1], [7.2, 6, 1.0], "moss"),
    ])
    g.part("head", "body", [0, -8, -1.0], [
        g.box([-4.2, -6.5, -4.2], [8.4, 6.5, 8.4], "kappa_skin", pattern="kappa_face"),
        # Beak
        g.box([-1.8, -3.2, -6.4], [3.6, 2.2, 2.6], "kappa_beak"),
        # Luminous water dish crown
        g.box([-3.8, -7.8, -3.8], [7.6, 1.5, 7.6], "kappa_beak"),
        g.box([-2.9, -8.3, -2.9], [5.8, 1.1, 5.8], "water_dish"),
        # Mossy hair fringe
        g.box([-4.6, -6.2, 0], [1.2, 4.5, 4.5], "moss"),
        g.box([3.4, -6.2, 0], [1.2, 4.5, 4.5], "moss"),
    ])
    g.part("left_arm", "body", [-5.8, -6.5, -1], [
        g.box([-2.0, 0, -1.8], [3.2, 9.5, 3.6], "kappa_skin"),
        g.box([-2.4, 8.8, -2.6], [4.0, 2.0, 4.8], "moss"),
    ])
    g.part("right_arm", "body", [5.8, -6.5, -1], [
        g.box([-1.2, 0, -1.8], [3.2, 9.5, 3.6], "kappa_skin"),
        g.box([-1.6, 8.8, -2.6], [4.0, 2.0, 4.8], "moss"),
    ])
    g.part("left_leg", "body", [-3.0, 2, 0], [
        g.box([-2.0, 0, -2.2], [4, 8, 4.4], "kappa_skin"),
        g.box([-2.4, 7.8, -3.8], [4.8, 2.2, 6.4], "moss"),
    ])
    g.part("right_leg", "body", [3.0, 2, 0], [
        g.box([-2.0, 0, -2.2], [4, 8, 4.4], "kappa_skin"),
        g.box([-2.4, 7.8, -3.8], [4.8, 2.2, 6.4], "moss"),
    ])
    return g.save()


def build_lantern() -> tuple[dict[str, Any], Image.Image, Image.Image]:
    g = GeoBuilder("shrine_lantern")
    g.part("body", None, [0, 12, 0], [
        g.box([-5.2, -9.5, -5.2], [10.4, 14, 10.4], "lantern_paper", pattern="ribs"),
        # Wooden top & bottom rims + iron bail
        g.box([-4.8, -11.5, -4.8], [9.6, 2.2, 9.6], "wood_dark"),
        g.box([-4.8, 4.2, -4.8], [9.6, 2.2, 9.6], "wood_dark"),
        g.box([-3.2, -14.2, -0.8], [6.4, 3, 1.6], "iron"),
        # Oversized staring cyclopean eye
        g.box([-3.2, -7.8, -6.0], [6.4, 6.0, 1.2], "eye_amber", pattern="eye_face"),
        # Split toothy mouth rim
        g.box([-4.4, -0.6, -5.8], [8.8, 3.2, 1.4], "obsidian"),
        g.box([-3.4, -0.4, -6.1], [1.2, 1.4, 0.8], "ivory"),
        g.box([2.2, -0.4, -6.1], [1.2, 1.4, 0.8], "ivory"),
        g.box([-1.0, 1.2, -6.1], [1.2, 1.4, 0.8], "ivory"),
        # Drifting foxfire aura wisps around top
        g.box([-6.8, -7, 1.5], [1.6, 2.2, 1.6], "foxfire"),
        g.box([5.2, -4, -1.5], [1.6, 2.2, 1.6], "foxfire"),
    ])
    g.part("tongue", "body", [0, 1.2, -5.5], [
        g.box([-1.8, -0.4, -1.2], [3.6, 7.0, 1.5], "tongue", rotation=[[0, 0.0, -0.2], "x", -16]),
        g.box([-1.4, 5.8, -2.6], [2.8, 3.8, 1.4], "tongue", rotation=[[0, 5.8, -1.6], "x", -24]),
    ])
    g.part("tassel", "body", [0, 6.4, 0], [
        g.box([-1.2, 0, -1.2], [2.4, 3.5, 2.4], "fox_mark"),
        g.box([-0.8, 3.2, -0.8], [1.6, 3.2, 1.6], "gold"),
    ])
    return g.save()


def build_umbrella() -> tuple[dict[str, Any], Image.Image, Image.Image]:
    g = GeoBuilder("shrine_umbrella")
    g.part("body", None, [0, 12, 0], [
        # Closed/half-opened karakasa canopy
        g.box([-5.8, -11.5, -5.8], [11.6, 6.5, 11.6], "umbrella_oil", pattern="umbrella"),
        g.box([-4.2, -16.5, -4.2], [8.4, 5.2, 8.4], "umbrella_oil", pattern="umbrella"),
        g.box([-2.2, -20.5, -2.2], [4.4, 4.2, 4.4], "wood_dark"),
        g.box([-1.0, -23.0, -1.0], [2.0, 2.8, 2.0], "gold"),
        # Staring spirit eye on canopy front
        g.box([-3.0, -12.0, -6.5], [6.0, 5.6, 1.2], "eye_amber", pattern="eye_face"),
        # Tattered oil-paper skirt frill
        g.box([-6.2, -5.2, -6.2], [12.4, 2.0, 12.4], "wood_dark"),
        # Inner wooden handle shaft
        g.box([-1.2, -3.5, -1.2], [2.4, 11, 2.4], "wood_dark"),
    ])
    g.part("tongue", "body", [0, -5.2, -5.8], [
        g.box([-1.8, -0.5, -1.2], [3.6, 7.2, 1.5], "tongue", rotation=[[0, -0.2, -0.2], "x", -18]),
        g.box([-1.3, 5.6, -2.8], [2.6, 3.6, 1.3], "tongue", rotation=[[0, 5.6, -2.0], "x", -10]),
    ])
    g.part("leg", "body", [0, 5.5, 0], [
        g.box([-1.6, -1, -1.6], [3.2, 6.5, 3.2], "skin_pale"),
        g.box([-2.2, 5.0, -3.2], [4.4, 1.6, 6.2], "wood_dark"),  # single geta sandal
        g.box([-2.2, 6.4, -0.5], [4.4, 1.6, 1.4], "wood_dark"),
    ])
    return g.save()


def build_one_eye() -> tuple[dict[str, Any], Image.Image, Image.Image]:
    g = GeoBuilder("shrine_one_eye")
    g.part("body", None, [0, 14, 0], [
        g.box([-3.6, -6, -2.8], [7.2, 11, 5.6], "slate_kimono", pattern="robe_trim"),
        g.box([-3.9, 0.5, -3.0], [7.8, 2.2, 6.0], "fox_mark"),  # crimson obi sash
    ])
    g.part("head", "body", [0, -6, 0], [
        g.box([-4.2, -7.8, -4.0], [8.4, 7.8, 8.0], "skin_pale"),
        # Oversized single glowing cyclopean eye
        g.box([-2.8, -5.6, -4.8], [5.6, 4.6, 1.2], "eye_amber", pattern="eye_face"),
        # Wide cracked straw sedge hat (sandogasa)
        g.box([-7.5, -9.2, -7.5], [15, 1.8, 15], "straw", rotation=[[0, -8.5, 0], "x", 6]),
        g.box([-4.8, -11.0, -4.8], [9.6, 2.0, 9.6], "straw"),
        g.box([-2.0, -12.0, -2.0], [4.0, 1.2, 4.0], "wood_dark"),
    ])
    g.part("left_arm", "body", [-4.6, -4.8, 0], [
        g.box([-1.8, 0, -2.0], [3.0, 7.0, 4.0], "slate_kimono", pattern="robe_trim"),
        g.box([-1.4, 6.2, -1.4], [2.2, 1.8, 2.8], "skin_pale"),
    ])
    g.part("right_arm", "body", [4.6, -4.8, 0], [
        g.box([-1.2, 0, -2.0], [3.0, 7.0, 4.0], "slate_kimono", pattern="robe_trim"),
        g.box([-0.8, 6.2, -1.4], [2.2, 1.8, 2.8], "skin_pale"),
    ])
    g.part("left_leg", "body", [-1.9, 5, 0], [
        g.box([-1.5, 0, -1.6], [3.0, 5.0, 3.2], "slate_kimono"),
    ])
    g.part("right_leg", "body", [1.9, 5, 0], [
        g.box([-1.5, 0, -1.6], [3.0, 5.0, 3.2], "slate_kimono"),
    ])
    return g.save()


def build_nine_tails() -> tuple[dict[str, Any], Image.Image, Image.Image]:
    """Large majestic yet eerie Nine-Tailed Fox (九尾の狐) with 9 individually pivoted tails."""
    g = GeoBuilder("shrine_nine_tails")
    # Sculpted quadruped torso raised heroically (~2.1 blocks tall at ears, huge sweeping 9-tail fan)
    g.part("body", None, [0, 8, 0], [
        # Deep arched chest
        g.box([-5.8, -5.5, -10.5], [11.6, 10.5, 11.0], "fox_white", pattern="shrine_fur"),
        # Slender waist & haunches
        g.box([-4.8, -4.2, -0.5], [9.6, 8.8, 10.5], "fox_white", pattern="shrine_fur"),
        # Plush snowy mane ruff around chest & shoulders
        g.box([-6.8, -6.5, -11.5], [13.6, 9.5, 5.2], "fox_silver", pattern="shrine_fur"),
        # Vermilion shrine markings across shoulder & back
        g.box([-3.0, -6.0, -8.5], [6.0, 1.2, 12.0], "fox_mark"),
        # Tattered sacred shimenawa collar + golden shrine bell
        g.box([-6.2, -5.2, -12.2], [12.4, 2.2, 2.4], "rope", pattern="rope"),
        g.box([-1.6, 2.2, -13.2], [3.2, 3.2, 3.2], "gold"),
        g.box([-5.8, -2.5, -12.4], [1.8, 5.2, 0.8], "paper", pattern="shide"),
        g.box([4.0, -2.5, -12.4], [1.8, 5.2, 0.8], "paper", pattern="shide"),
    ])
    g.part("head", "body", [0, -4.5, -11.5], [
        g.box([-4.2, -6.0, -8.0], [8.4, 7.2, 8.0], "fox_white", pattern="fox_face"),
        # Long tapered fox muzzle + dark nose
        g.box([-2.2, -2.6, -13.5], [4.4, 3.6, 5.8], "fox_white"),
        g.box([-1.0, -2.4, -14.2], [2.0, 1.5, 1.2], "obsidian"),
        # Cheek fur flares
        g.box([-5.8, -2.5, -6.5], [2.0, 4.2, 4.8], "fox_silver"),
        g.box([3.8, -2.5, -6.5], [2.0, 4.2, 4.8], "fox_silver"),
        # Tall pointed dark-tipped fox ears
        g.box([-4.2, -13.0, -4.2], [2.6, 7.5, 2.6], "fox_white", rotation=[[-3, -6, -3], "z", -14]),
        g.box([-4.2, -14.5, -4.0], [2.0, 2.6, 2.0], "fox_mark", rotation=[[-3, -6, -3], "z", -14]),
        g.box([1.6, -13.0, -4.2], [2.6, 7.5, 2.6], "fox_white", rotation=[[3, -6, -3], "z", 14]),
        g.box([2.2, -14.5, -4.0], [2.0, 2.6, 2.0], "fox_mark", rotation=[[3, -6, -3], "z", 14]),
        # Floating spectral foxfire crown orb
        g.box([-1.2, -11.5, -9.2], [2.4, 2.4, 2.4], "foxfire"),
    ])
    # 4 articulated graceful fox legs
    for leg_name, lx, lz in (
        ("front_left_leg", -4.2, -7.8),
        ("front_right_leg", 4.2, -7.8),
        ("back_left_leg", -3.8, 7.6),
        ("back_right_leg", 3.8, 7.6),
    ):
        g.part(leg_name, "body", [lx, 3.8, lz], [
            g.box([-1.6, -1.0, -1.8], [3.2, 7.2, 3.6], "fox_white"),
            g.box([-1.4, 5.8, -1.6], [2.8, 5.8, 3.2], "fox_mark"),  # vermilion socks
            g.box([-1.6, 11.2, -2.6], [3.2, 1.8, 4.2], "obsidian"),  # dark paws
        ])

    # Nine individually pivoted tails curving UPWARD behind the haunches.
    # Each tail bone's horizontal fan spread (yRot) & subtle tier pitch (xRot) are applied live in ShrineClient.java
    # (and in the preview renderer below!) so all 9 tails sweep majestically upward and breathe independently!
    for idx in range(9):
        dist = abs(idx - 4)
        base_y = -2.4 - (4 - dist) * 0.45
        seg_h = 10.0 - dist * 0.55
        g.part(f"tail_{idx}", "body", [0, base_y, 9.2], [
            # Base tapering upward-back
            g.box([-1.7, -seg_h * 0.58, -0.8], [3.4, seg_h * 0.65, 3.6], "fox_white",
                  rotation=[[0, 0, 0.8], "x", -34], pattern="shrine_fur"),
            # Lush fluffy mid-plume
            g.box([-2.4, -seg_h * 1.18, 1.6], [4.8, seg_h * 0.72, 4.6], "fox_white",
                  rotation=[[0, -seg_h * 0.55, 2.6], "x", -16], pattern="shrine_fur"),
            # Luminous vermilion -> cyan foxfire tip curling forward-upward
            g.box([-1.9, -seg_h * 1.72, 2.2], [3.8, seg_h * 0.64, 3.8], "fox_tip",
                  rotation=[[0, -seg_h * 1.15, 3.6], "x", 10], pattern="tail_tip"),
        ])
    return g.save()


# ---------------------------------------------------------------------------
# 3. Boss Health Bar, Transformation HUD Theme & Animated 2D Item Icons
# ---------------------------------------------------------------------------
def generate_boss_bar() -> tuple[Image.Image, Image.Image, Image.Image]:
    # tails.png (80x40): left half = left cap, right half = right cap (sleek sweeping fox-tail wisp)
    tails = Image.new("RGBA", (80, 40), (0, 0, 0, 0))
    d = ImageDraw.Draw(tails)
    for side in (0, 1):
        ox = side * 40
        for y in range(2, 38):
            for x in range(1, 39):
                lx = x if side == 0 else (39 - x)
                t = lx / 37.0
                # Elegant upward S-curve tapering into a wispy foxfire tip
                cy = 22.0 - 9.0 * (1.0 - t) ** 1.6 + math.sin(t * 4.2) * 3.0
                hw = 11.5 * (t ** 0.55) * ((1.0 - t * 0.62) ** 0.75) + 1.8
                dist_y = abs(y - cy)
                if dist_y <= hw:
                    n = noise2d(lx * 0.45, y * 0.5, 91 + side)
                    if t < 0.28:
                        col = lerp_rgb((48, 178, 242), (228, 252, 255), (0.28 - t) / 0.28)
                    elif t < 0.56:
                        col = lerp_rgb((196, 36, 48), (242, 118, 92), (0.56 - t) / 0.28 * 0.7 + n * 0.3)
                    else:
                        col = lerp_rgb((186, 192, 212), (248, 248, 252), n)
                    if dist_y > hw - 1.3:
                        col = (218, 168, 56)
                    tails.putpixel((ox + x, y), rgba(col))
        # Gold shrine ring clasp near bar anchor
        bx = 34 if side == 0 else 45
        d.ellipse([bx - 3, 17, bx + 3, 23], fill=(238, 192, 76, 255), outline=(92, 56, 14, 255))
        d.ellipse([bx - 1, 19, bx + 1, 21], fill=(116, 238, 255, 255))
    tails.save(TEX_BOSS / "tails.png")

    # torii.png (28x13): crimson Japanese torii crest
    torii = Image.new("RGBA", (28, 13), (0, 0, 0, 0))
    td = ImageDraw.Draw(torii)
    td.rectangle([2, 1, 25, 2], fill=(24, 22, 34, 255))
    td.rectangle([3, 2, 24, 4], fill=(208, 42, 42, 255))
    td.rectangle([5, 5, 22, 6], fill=(182, 34, 34, 255))
    td.rectangle([7, 4, 9, 12], fill=(196, 38, 38, 255))
    td.rectangle([18, 4, 20, 12], fill=(196, 38, 38, 255))
    td.rectangle([12, 3, 15, 7], fill=(238, 192, 76, 255))
    td.rectangle([13, 4, 14, 6], fill=(116, 242, 255, 255))
    torii.save(TEX_BOSS / "torii.png")

    # foxfire.png (192x10): animated/layered cyan-to-crimson foxfire health bar fill
    fill = Image.new("RGBA", (192, 10), (0, 0, 0, 0))
    fpx = fill.load()
    for y in range(10):
        vy = 1.0 - abs(y - 4.5) / 5.0
        for x in range(192):
            u = x / 191.0
            n = noise2d(x * 0.25, y * 0.8, 77)
            base_c = lerp_rgb((186, 32, 52), (48, 186, 242), min(1.0, max(0.0, u * 0.78 + math.sin(x * 0.12) * 0.15)))
            core_c = lerp_rgb(base_c, (238, 252, 255), (vy ** 2.2) * (0.45 + 0.35 * n))
            fpx[x, y] = rgba(core_c)
    fill.save(TEX_BOSS / "foxfire.png")
    return tails, torii, fill


def generate_form_hud_and_items() -> tuple[Image.Image, Image.Image, Image.Image, Image.Image]:
    # shrine_fox_motif.png (32x32)
    motif = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    md = ImageDraw.Draw(motif)
    md.ellipse([2, 2, 29, 29], fill=(28, 12, 22, 220), outline=(228, 182, 72, 255), width=2)
    # Miniature torii + floating foxfire
    md.rectangle([6, 8, 25, 10], fill=(208, 42, 42, 255))
    md.rectangle([8, 12, 23, 13], fill=(176, 32, 32, 255))
    md.rectangle([10, 10, 12, 26], fill=(192, 36, 36, 255))
    md.rectangle([19, 10, 21, 26], fill=(192, 36, 36, 255))
    md.ellipse([12, 14, 19, 21], fill=(82, 212, 255, 255))
    md.ellipse([14, 16, 17, 19], fill=(242, 254, 255, 255))
    motif.save(TEX_GUI / "shrine_fox_motif.png")

    # shrine_fox_abilities.png (96x24): 4 bespoke 24x24 icons
    atlas = Image.new("RGBA", (96, 24), (0, 0, 0, 0))
    ad = ImageDraw.Draw(atlas)
    # 0: Foxfire (blue spirit flame)
    ad.ellipse([5, 6, 18, 20], fill=(42, 132, 218, 255))
    ad.polygon([(12, 2), (17, 12), (12, 18), (7, 12)], fill=(122, 234, 255, 255))
    ad.ellipse([10, 10, 14, 15], fill=(246, 254, 255, 255))
    # 1: Clones (twin spectral fox silhouettes)
    ox = 24
    ad.polygon([(ox + 6, 18), (ox + 6, 9), (ox + 9, 5), (ox + 11, 9), (ox + 13, 9), (ox + 13, 18)], fill=(132, 224, 255, 190))
    ad.polygon([(ox + 12, 20), (ox + 12, 11), (ox + 15, 6), (ox + 17, 10), (ox + 19, 6), (ox + 20, 11), (ox + 20, 20)], fill=(238, 242, 252, 255))
    ad.point((ox + 15, 13), fill=(224, 38, 56, 255))
    ad.point((ox + 18, 13), fill=(224, 38, 56, 255))
    # 2: Illusion (crimson hypnotic fox eye ring)
    ox = 48
    ad.ellipse([ox + 3, 3, ox + 20, 20], outline=(196, 52, 128, 255), width=2)
    ad.polygon([(ox + 5, 12), (ox + 12, 7), (ox + 19, 12), (ox + 12, 17)], fill=(246, 238, 242, 255))
    ad.ellipse([ox + 9, 9, ox + 15, 15], fill=(218, 32, 56, 255))
    ad.line([ox + 12, 9, ox + 12, 15], fill=(18, 4, 10, 255), width=2)
    # 3: Tail Sweep (fanning white/red/cyan 9-tail arc)
    ox = 72
    for i in range(5):
        a = -1.2 + i * 0.6
        ex = ox + 12 + math.sin(a) * 9.5
        ey = 19 - math.cos(a) * 14.0
        col = (242, 244, 252, 255) if i % 2 == 0 else (218, 54, 68, 255)
        ad.line([ox + 12, 19, ex, ey], fill=col, width=3)
        ad.ellipse([ex - 2, ey - 2, ex + 2, ey + 2], fill=(116, 238, 255, 255))
    atlas.save(TEX_GUI / "shrine_fox_abilities.png")

    # Animated 2D item icons (32x384, 12 frames)
    frames = 12
    fox_orb = Image.new("RGBA", (32, 32 * frames), (0, 0, 0, 0))
    for fr in range(frames):
        oy = fr * 32
        ph = fr * math.tau / frames
        d = ImageDraw.Draw(fox_orb)
        # Orbiting golden fox-tail cradle arcs
        for k in range(3):
            a = ph + k * math.tau / 3.0
            cx = 16 + math.cos(a) * 9.5
            cy = oy + 16 + math.sin(a) * 9.5
            d.ellipse([cx - 3.0, cy - 3.0, cx + 3.0, cy + 3.0], fill=(238, 186, 68, 255))
            d.ellipse([cx - 1.5, cy - 1.5, cx + 1.5, cy + 1.5], fill=(255, 248, 206, 255))
        # Crimson shrine knot backing
        d.ellipse([7, oy + 7, 25, oy + 25], outline=(196, 36, 48, 255), width=2)
        # Radiant foxfire spirit jewel core
        for y in range(32):
            for x in range(32):
                dist = math.hypot(x - 16, y - 16)
                if dist < 8.2:
                    t = dist / 8.2
                    pulse = 0.85 + 0.15 * math.sin(ph)
                    if t < 0.42:
                        c = lerp_rgb((255, 255, 255), (176, 246, 255), t / 0.42)
                    else:
                        c = lerp_rgb((176, 246, 255), (38, 118, 214), (t - 0.42) / 0.58)
                    fox_orb.putpixel((x, oy + y), rgba(c, clamp(255 * pulse)))
        # Tiny vermilion fox-crest accent on jewel
        d.polygon([(16, oy + 10), (18, oy + 14), (16, oy + 16), (14, oy + 14)], fill=(224, 48, 62, 220))
    fox_orb.save(TEX_ITEM / "shrine_fox_form.png")
    save_json(TEX_ITEM / "shrine_fox_form.png.mcmeta", {"animation": {"frametime": 2, "interpolate": True}})
    save_json(MOD_ITEM / "shrine_fox_form.json", {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "solarion:item/shrine_fox_form"},
    })

    # shrine_material (荒社の霊玉片 — provisional repeat reward)
    mat_img = Image.new("RGBA", (32, 32 * frames), (0, 0, 0, 0))
    for fr in range(frames):
        oy = fr * 32
        ph = fr * math.tau / frames
        d = ImageDraw.Draw(mat_img)
        pts = [(16, oy + 4), (24, oy + 13), (20, oy + 26), (11, oy + 25), (8, oy + 12)]
        d.polygon(pts, fill=(48, 92, 138, 255), outline=(228, 186, 86, 255))
        inner = [(16, oy + 7), (21, oy + 14), (18, oy + 23), (12, oy + 22), (11, oy + 13)]
        c_hi = lerp_rgb((112, 224, 248), (224, 112, 128), math.sin(ph) * 0.5 + 0.5)
        d.polygon(inner, fill=rgba(c_hi, 245))
        d.line([(16, oy + 8), (15, oy + 22)], fill=(255, 252, 240, 220), width=2)
    mat_img.save(TEX_ITEM / "shrine_material.png")
    save_json(TEX_ITEM / "shrine_material.png.mcmeta", {"animation": {"frametime": 3, "interpolate": True}})
    save_json(MOD_ITEM / "shrine_material.json", {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "solarion:item/shrine_material"},
    })
    return motif, atlas, fox_orb.crop((0, 0, 32, 32)), mat_img.crop((0, 0, 32, 32))


# ---------------------------------------------------------------------------
# 4. Software UV-Textured 3D Renderer for Front / Side / Back Preview Sheets
# ---------------------------------------------------------------------------
def _rot_axis(p: tuple[float, float, float], axis: str, deg: float) -> tuple[float, float, float]:
    rad = math.radians(deg)
    c, s = math.cos(rad), math.sin(rad)
    x, y, z = p
    if axis == "x":
        return (x, y * c - z * s, y * s + z * c)
    if axis == "y":
        return (x * c + z * s, y, -x * s + z * c)
    return (x * c - y * s, x * s + y * c, z)


def _sample_face(img: Image.Image, u: int, v: int, w: int, h: int, fallback=(180, 180, 180)) -> tuple[int, int, int]:
    iw, ih = img.size
    rs = gs = bs = cnt = 0
    for py in range(max(1, h)):
        for px in range(max(1, w)):
            tx, ty = u + px, v + py
            if 0 <= tx < iw and 0 <= ty < ih:
                r, g, b, a = img.getpixel((tx, ty))
                if a > 20:
                    rs += r; gs += g; bs += b; cnt += 1
    if cnt == 0:
        return fallback
    return (rs // cnt, gs // cnt, bs // cnt)


def render_geo_view(
    geo: dict[str, Any],
    base_img: Image.Image,
    glow_img: Image.Image,
    size: tuple[int, int],
    yaw_deg: float,
    pitch_deg: float = 12.0,
    zoom: float = 1.0,
    tint: tuple[float, float, float] = (1.0, 1.0, 1.0),
    bone_rots: dict[str, tuple[float, float, float]] | None = None,
) -> Image.Image:
    W, H = size
    out = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    draw = ImageDraw.Draw(out)
    bone_rots = bone_rots or {}

    parts_map = {p["name"]: p for p in geo["parts"]}

    def transform_chain(pname: str, pt: tuple[float, float, float]) -> tuple[float, float, float]:
        cur = parts_map.get(pname)
        x, y, z = pt
        while cur is not None:
            br = bone_rots.get(cur["name"])
            if br is not None:
                rx, ry, rz = br
                if rx: x, y, z = _rot_axis((x, y, z), "x", rx)
                if ry: x, y, z = _rot_axis((x, y, z), "y", ry)
                if rz: x, y, z = _rot_axis((x, y, z), "z", rz)
            pv = cur["pivot"]
            x += pv[0]; y += pv[1]; z += pv[2]
            parent = cur.get("parent")
            cur = parts_map.get(parent) if parent else None
        return (x, y, z)

    min_x = min_y = 1e9
    max_x = max_y = -1e9
    # Each entry: (depth, pts3, tex_coords, shade)
    raw_quads = []
    iw, ih = base_img.size

    for part in geo["parts"]:
        pname = part["name"]
        for bx in part["boxes"]:
            ox, oy, oz = bx["origin"]
            sx, sy, sz = bx["size"]
            u, v = bx["uv"]
            dx, dy, dz = max(1, math.ceil(sx)), max(1, math.ceil(sy)), max(1, math.ceil(sz))
            rot = bx.get("rotation")

            corners = [
                (ox, oy, oz), (ox + sx, oy, oz), (ox + sx, oy + sy, oz), (ox, oy + sy, oz),
                (ox, oy, oz + sz), (ox + sx, oy, oz + sz), (ox + sx, oy + sy, oz + sz), (ox, oy + sy, oz + sz),
            ]
            wc = []
            for cx, cy, cz in corners:
                if rot is not None:
                    rp, ax, deg = rot
                    dxr, dyr, dzr = _rot_axis((cx - rp[0], cy - rp[1], cz - rp[2]), ax, deg)
                    cx, cy, cz = rp[0] + dxr, rp[1] + dyr, rp[2] + dzr
                wc.append(transform_chain(pname, (cx, cy, cz)))

            face_defs = [
                ((0, 1, 2, 3), u + dz,          v + dz, dx, dy, 1.00),  # front
                ((5, 4, 7, 6), u + dz * 2 + dx, v + dz, dx, dy, 0.72),  # back
                ((4, 0, 3, 7), u,               v + dz, dz, dy, 0.80),  # right
                ((1, 5, 6, 2), u + dz + dx,     v + dz, dz, dy, 0.86),  # left
                ((4, 5, 1, 0), u + dz,          v,      dx, dz, 1.08),  # top
                ((3, 2, 6, 7), u + dz + dx,     v,      dx, dz, 0.60),  # bottom
            ]
            for idxs, fu, fv, fw, fh, shade in face_defs:
                pts3 = []
                for idx in idxs:
                    rx, ry, rz = wc[idx]
                    rx, ry, rz = _rot_axis((rx, ry, rz), "y", yaw_deg)
                    rx, ry, rz = _rot_axis((rx, ry, rz), "x", pitch_deg)
                    pts3.append((rx, ry, rz))
                    min_x = min(min_x, rx); max_x = max(max_x, rx)
                    min_y = min(min_y, ry); max_y = max(max_y, ry)
                depth = sum(p[2] for p in pts3) / 4.0
                raw_quads.append((depth, pts3, (fu, fv, fw, fh), shade))

    span = max(12.0, max_x - min_x, max_y - min_y)
    scale = (min(W, H) * 0.80 / span) * zoom
    cx0, cy0 = (min_x + max_x) / 2.0, (min_y + max_y) / 2.0
    raw_quads.sort(key=lambda item: -item[0])

    # Sub-pixel exact UV texel projection (crisp Minecraft pixel art!)
    for _, pts3, (fu, fv, fw, fh), shade in raw_quads:
        p0, p1, p2, p3 = [
            (W / 2.0 + (p[0] - cx0) * scale, H / 2.0 + (p[1] - cy0) * scale) for p in pts3
        ]
        # Draw subtle dark edge first
        draw.polygon([p0, p1, p2, p3], outline=rgba((18, 16, 26), 140))
        for ty in range(fh):
            v0, v1 = ty / fh, (ty + 1) / fh
            for tx in range(fw):
                u0, u1 = tx / fw, (tx + 1) / fw
                sx_px, sy_px = fu + tx, fv + ty
                if not (0 <= sx_px < iw and 0 <= sy_px < ih):
                    continue
                br, bg, bb, ba = base_img.getpixel((sx_px, sy_px))
                if ba < 20:
                    continue
                gr, gg, gb, ga = glow_img.getpixel((sx_px, sy_px))
                if ga > 20:
                    col = (
                        clamp(max(br * shade, gr) * tint[0]),
                        clamp(max(bg * shade, gg) * tint[1]),
                        clamp(max(bb * shade, gb) * tint[2]),
                    )
                else:
                    col = (
                        clamp(br * shade * tint[0]),
                        clamp(bg * shade * tint[1]),
                        clamp(bb * shade * tint[2]),
                    )
                def bilerp(uu: float, vv: float) -> tuple[float, float]:
                    topx = p0[0] + (p1[0] - p0[0]) * uu
                    topy = p0[1] + (p1[1] - p0[1]) * uu
                    botx = p3[0] + (p2[0] - p3[0]) * uu
                    boty = p3[1] + (p2[1] - p3[1]) * uu
                    return (topx + (botx - topx) * vv, topy + (boty - topy) * vv)
                draw.polygon([bilerp(u0, v0), bilerp(u1, v0), bilerp(u1, v1), bilerp(u0, v1)], fill=rgba(col, 255))
    return out


def render_sheet(
    title: str,
    rows: list[tuple[str, dict[str, Any], Image.Image, Image.Image]],
    filename: str,
) -> None:
    cols = [("FRONT (正面)", 0), ("SIDE (横)", 90), ("BACK (背面)", 180)]
    cell_w, cell_h = 250, 240
    W = 190 + len(cols) * cell_w + 30
    H = 82 + len(rows) * cell_h + 24
    canvas = Image.new("RGBA", (W, H), (14, 16, 28, 255))
    d = ImageDraw.Draw(canvas)
    f_title = load_font(26)
    f_sub = load_font(18)
    f_lbl = load_font(15)

    # Subtle Japanese night shrine gradient backdrop
    for y in range(H):
        t = y / max(1, H - 1)
        d.line([0, y, W, y], fill=rgba(lerp_rgb((22, 18, 36), (10, 14, 24), t)))
    d.text((24, 20), title, fill=(248, 234, 196, 255), font=f_title)
    d.line([24, 62, W - 24, 62], fill=(176, 56, 56, 200), width=2)

    for ci, (clbl, _) in enumerate(cols):
        cx = 190 + ci * cell_w + cell_w // 2
        d.text((cx - 56, 66), clbl, fill=(172, 224, 248, 255), font=f_lbl)

    for ri, (label, geo, bimg, gimg) in enumerate(rows):
        ry = 92 + ri * cell_h
        d.rounded_rectangle([18, ry + 8, W - 18, ry + cell_h - 6], radius=10,
                            fill=(22, 24, 42, 185), outline=(92, 62, 76, 170), width=1)
        d.text((34, ry + cell_h // 2 - 14), label, fill=(248, 236, 214, 255), font=f_sub)
        for ci, (_, yaw) in enumerate(cols):
            spr = render_geo_view(geo, bimg, gimg, (cell_w - 16, cell_h - 24), yaw_deg=yaw, pitch_deg=12.0)
            canvas.alpha_composite(spr, (190 + ci * cell_w + 8, ry + 12))

    canvas.save(PREV_BUILD / filename)
    canvas.save(PREV_ART / filename)


def render_nine_tails_sheet(geo: dict[str, Any], bimg: Image.Image, gimg: Image.Image) -> None:
    W, H = 1040, 620
    canvas = Image.new("RGBA", (W, H), (14, 14, 26, 255))
    d = ImageDraw.Draw(canvas)
    for y in range(H):
        d.line([0, y, W, y], fill=rgba(lerp_rgb((26, 14, 34), (10, 14, 26), y / H)))
    f_title = load_font(26)
    f_lbl = load_font(16)
    d.text((26, 20), "九尾の狐 (shrine_nine_tails) — Boss / 変身 / 分身 3D Preview", fill=(252, 232, 186, 255), font=f_title)
    d.line([26, 62, W - 26, 62], fill=(208, 54, 62, 220), width=2)

    fox_bone_rots = {
        f"tail_{i}": (-(18 - abs(i - 4) * 3.5), (i - 4) * 14.0, (i - 4) * 14.0)
        for i in range(9)
    }
    views = [
        ("FRONT (正面)", 0, 10, (1.0, 1.0, 1.0), (26, 86)),
        ("3/4 VIEW (斜め)", -38, 14, (1.0, 1.0, 1.0), (356, 86)),
        ("SIDE (横)", 90, 8, (1.0, 1.0, 1.0), (686, 86)),
        ("BACK (背面・9本尾)", 180, 12, (1.0, 1.0, 1.0), (140, 350)),
        ("SPECTRAL CLONE (分身)", -28, 12, (0.58, 0.92, 1.18), (560, 350)),
    ]
    for lbl, yaw, pitch, tint, (px, py) in views:
        d.rounded_rectangle([px, py, px + 318, py + 246], radius=12,
                            fill=(22, 22, 42, 190), outline=(104, 66, 88, 180), width=1)
        spr = render_geo_view(geo, bimg, gimg, (296, 206), yaw_deg=yaw, pitch_deg=pitch, tint=tint, bone_rots=fox_bone_rots)
        canvas.alpha_composite(spr, (px + 11, py + 28))
        d.text((px + 14, py + 8), lbl, fill=(176, 232, 255, 255), font=f_lbl)

    canvas.save(PREV_BUILD / "shrine_nine_tails_preview.png")
    canvas.save(PREV_ART / "shrine_nine_tails_preview.png")


def render_blocks_and_items_sheet(
    block_icons: dict[str, Image.Image],
    boss_bar: tuple[Image.Image, Image.Image, Image.Image],
    hud_assets: tuple[Image.Image, Image.Image, Image.Image, Image.Image],
) -> None:
    W, H = 980, 560
    canvas = Image.new("RGBA", (W, H), (14, 16, 28, 255))
    d = ImageDraw.Draw(canvas)
    f_title = load_font(24)
    f_sub = load_font(16)
    f_sm = load_font(12)
    d.text((24, 18), "荒れた神社 — ブロック / ボスバー / 変身HUD / アイテム", fill=(250, 236, 198, 255), font=f_title)
    d.line([24, 56, W - 24, 56], fill=(196, 56, 56, 210), width=2)

    # Row 1: 9 shrine block textures
    d.text((24, 70), "Shrine Blocks (9種)", fill=(172, 226, 250, 255), font=f_sub)
    for i, (name, img) in enumerate(block_icons.items()):
        x = 24 + i * 104
        y = 102
        d.rounded_rectangle([x, y, x + 94, y + 108], radius=8, fill=(24, 26, 44, 220), outline=(92, 68, 82, 180))
        big = img.resize((64, 64), Image.NEAREST)
        canvas.alpha_composite(big, (x + 15, y + 10))
        short = name.replace("shrine_", "")
        d.text((x + 8, y + 82), short[:13], fill=(232, 226, 214, 255), font=f_sm)

    # Row 2: Boss bar preview
    tails, torii, fill = boss_bar
    d.text((24, 236), "Boss Health Bar (九尾の狐)", fill=(172, 226, 250, 255), font=f_sub)
    d.rounded_rectangle([24, 268, 956, 360], radius=10, fill=(18, 16, 32, 235), outline=(144, 72, 82, 190))
    bx, by = 244, 312
    d.rectangle([bx - 2, by - 2, bx + 480 + 2, by + 18 + 2], fill=(22, 14, 28, 255), outline=(228, 186, 86, 255), width=2)
    canvas.alpha_composite(fill.resize((480, 18), Image.NEAREST), (bx, by))
    canvas.alpha_composite(tails.crop((0, 0, 40, 40)).resize((64, 64), Image.NEAREST), (bx - 52, by - 23))
    canvas.alpha_composite(tails.crop((40, 0, 80, 40)).resize((64, 64), Image.NEAREST), (bx + 468, by - 23))
    canvas.alpha_composite(torii.resize((56, 26), Image.NEAREST), (bx + 212, by - 24))
    d.text((bx + 195, by - 42), "九尾の狐", fill=(255, 228, 168, 255), font=f_sub)

    # Row 3: Form HUD motif + 4 skill icons + 2 animated items
    motif, atlas, fox_orb, mat_img = hud_assets
    d.text((24, 386), "変身UI (Motif + 4 Skills) & Rewards (九尾の霊玉 / 荒社の霊玉片)", fill=(172, 226, 250, 255), font=f_sub)
    d.rounded_rectangle([24, 418, 560, 536], radius=10, fill=(22, 22, 40, 235), outline=(120, 74, 88, 190))
    canvas.alpha_composite(motif.resize((64, 64), Image.NEAREST), (44, 444))
    d.text((48, 514), "Motif", fill=(224, 218, 206, 255), font=f_sm)
    for k, lbl in enumerate(("狐火", "分身", "幻術", "尾範囲")):
        icon = atlas.crop((k * 24, 0, (k + 1) * 24, 24)).resize((64, 64), Image.NEAREST)
        ix = 148 + k * 98
        d.rounded_rectangle([ix - 6, 438, ix + 70, 514], radius=8, fill=(32, 24, 44, 255), outline=(196, 152, 62, 220))
        canvas.alpha_composite(icon, (ix, 444))
        d.text((ix + 14, 516), lbl, fill=(242, 234, 216, 255), font=f_sm)

    d.rounded_rectangle([586, 418, 956, 536], radius=10, fill=(22, 22, 40, 235), outline=(120, 74, 88, 190))
    canvas.alpha_composite(fox_orb.resize((72, 72), Image.NEAREST), (626, 434))
    d.text((610, 512), "九尾の霊玉 (12f)", fill=(248, 236, 206, 255), font=f_sm)
    canvas.alpha_composite(mat_img.resize((72, 72), Image.NEAREST), (806, 434))
    d.text((786, 512), "荒社の霊玉片 (12f)", fill=(248, 236, 206, 255), font=f_sm)

    canvas.save(PREV_BUILD / "shrine_blocks_and_items_preview.png")
    canvas.save(PREV_ART / "shrine_blocks_and_items_preview.png")


def main() -> None:
    block_icons = generate_shrine_blocks()
    oni = build_oni()
    tengu = build_tengu()
    kappa = build_kappa()
    lantern = build_lantern()
    umbrella = build_umbrella()
    one_eye = build_one_eye()
    nine_tails = build_nine_tails()
    boss_bar = generate_boss_bar()
    hud_assets = generate_form_hud_and_items()

    render_sheet(
        "荒れた神社 — 祠の守護妖怪 (鬼 / 天狗 / 河童)",
        [("鬼\nshrine_oni", *oni), ("天狗\nshrine_tengu", *tengu), ("河童\nshrine_kappa", *kappa)],
        "shrine_yokai_guardians_preview.png",
    )
    render_sheet(
        "荒れた神社 — 徘徊妖怪 (提灯 / 唐傘 / 一つ目)",
        [("提灯お化け\nshrine_lantern", *lantern), ("唐傘お化け\nshrine_umbrella", *umbrella), ("一つ目小僧\nshrine_one_eye", *one_eye)],
        "shrine_yokai_ordinary_preview.png",
    )
    render_nine_tails_sheet(*nine_tails)
    render_blocks_and_items_sheet(block_icons, boss_bar, hud_assets)
    print("Shrine art & previews generated successfully.")


if __name__ == "__main__":
    main()
