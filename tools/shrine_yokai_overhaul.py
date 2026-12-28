#!/usr/bin/env python3
"""High-detail 3D model & 512x512 multi-material texture overhaul for the 6 non-boss
Abandoned Shrine yokai (Oni, Tengu, Kappa, Lantern, Umbrella, One-Eye).

Strictly leaves `shrine_nine_tails`, boss bar, form HUD, items, and all 32x32 shrine blocks untouched!
Outputs 4-angle exact-UV textured previews (FRONT / 3/4 VIEW / SIDE / BACK) to:
  - solarion/build/shrine_previews/
  - artifact shrine_previews/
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
MOD_ENT = ASSETS / "models/entity"
TEX_ENT = ASSETS / "textures/entity"
PREV_BUILD = ROOT / "build/shrine_previews"
PREV_ART = Path(r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc\shrine_previews")

for d in (MOD_ENT, TEX_ENT, PREV_BUILD, PREV_ART):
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
        math.sin(x * 0.77 + y * 0.41 + seed * 1.9) * 0.42
        + math.cos(x * 0.43 - y * 0.89 + seed * 2.1) * 0.34
        + math.sin((x + y) * 1.15 + seed * 0.7) * 0.24
    ) * 0.5 + 0.5


def load_font(sz: int) -> ImageFont.ImageFont:
    for fp in ("C:/Windows/Fonts/meiryo.ttc", "C:/Windows/Fonts/YuGothM.ttc", "C:/Windows/Fonts/arial.ttf"):
        if Path(fp).exists():
            try:
                return ImageFont.truetype(fp, sz)
            except OSError:
                pass
    return ImageFont.load_default()


def save_json(path: Path, data: Any) -> None:
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


# Rich high-contrast material palettes: (deep, mid, light, accent)
PAL: dict[str, tuple[tuple[int, int, int], tuple[int, int, int], tuple[int, int, int], tuple[int, int, int]]] = {
    "oni_skin":     ((72, 14, 18),   (146, 30, 28),  (204, 58, 42),  (242, 118, 84)),
    "oni_dark":     ((38, 8, 12),    (82, 18, 22),   (126, 34, 34),  (168, 62, 50)),
    "obsidian":     ((12, 10, 18),   (28, 24, 40),   (56, 48, 76),   (98, 88, 128)),
    "iron":         ((24, 26, 36),   (58, 64, 78),   (104, 112, 132),(172, 182, 206)),
    "tiger":        ((118, 74, 18),  (196, 138, 36), (238, 188, 66), (28, 18, 12)),
    "ivory":        ((134, 124, 108),(198, 188, 168),(236, 228, 212),(255, 252, 242)),
    "rope":         ((86, 66, 36),   (146, 118, 68), (192, 164, 106),(224, 202, 152)),
    "paper":        ((148, 138, 122),(208, 198, 178),(240, 232, 216),(196, 36, 42)),
    "tengu_red":    ((92, 14, 18),   (174, 28, 26),  (222, 54, 44),  (252, 126, 92)),
    "tengu_robe":   ((16, 18, 38),   (36, 42, 78),   (66, 76, 122),  (196, 44, 38)),
    "kesa_white":   ((142, 140, 148),(198, 196, 206),(236, 236, 244),(228, 182, 68)),
    "feather":      ((10, 10, 20),   (24, 26, 44),   (48, 54, 84),   (94, 114, 164)),
    "feather_tip":  ((18, 26, 52),   (38, 64, 112),  (78, 162, 218), (156, 234, 255)),
    "gold":         ((114, 76, 16),  (196, 142, 38), (242, 198, 82), (255, 240, 158)),
    "kappa_skin":   ((28, 58, 30),   (58, 108, 50),  (102, 158, 76), (168, 204, 112)),
    "kappa_belly":  ((98, 124, 62),  (148, 176, 88), (192, 212, 118),(224, 234, 148)),
    "kappa_shell":  ((22, 34, 18),   (46, 66, 36),   (82, 104, 58),  (124, 144, 80)),
    "kappa_beak":   ((122, 92, 28),  (186, 146, 48), (228, 188, 80), (252, 224, 128)),
    "swamp_hair":   ((16, 38, 30),   (28, 62, 46),   (48, 92, 66),   (78, 126, 88)),
    "water_dish":   ((32, 128, 168), (78, 206, 238), (168, 244, 255),(242, 254, 255)),
    "lantern_paper":((124, 88, 58),  (196, 154, 108),(234, 202, 160),(252, 232, 198)),
    "wood_dark":    ((24, 16, 12),   (48, 32, 22),   (78, 54, 38),   (112, 80, 56)),
    "crimson_lac":  ((62, 10, 16),   (128, 22, 28),  (186, 42, 42),  (236, 88, 72)),
    "tongue":       ((118, 14, 30),  (192, 32, 54),  (238, 74, 94),  (255, 138, 154)),
    "umbrella_oil": ((82, 14, 20),   (152, 26, 34),  (204, 48, 50),  (234, 212, 182)),
    "straw":        ((84, 66, 32),   (142, 114, 56), (188, 158, 88), (222, 194, 122)),
    "slate_kimono": ((22, 26, 42),   (46, 54, 80),   (78, 90, 124),  (196, 48, 52)),
    "eye_amber":    ((168, 72, 12),  (242, 156, 24), (255, 228, 96), (255, 252, 218)),
    "eye_crimson":  ((128, 12, 28),  (218, 32, 54),  (255, 98, 114), (255, 224, 148)),
    "foxfire":      ((28, 114, 178), (74, 198, 252), (172, 244, 255),(246, 254, 255)),
    "skin_pale":    ((144, 128, 120),(196, 178, 166),(228, 214, 202),(244, 234, 226)),
    "moss":         ((34, 58, 28),   (58, 92, 42),   (92, 128, 60),  (132, 164, 84)),
    "beard_white":  ((152, 156, 166),(206, 210, 218),(238, 240, 246),(255, 255, 255)),
    "dark_maw":     ((10, 4, 8),     (24, 8, 12),    (46, 14, 20),   (86, 24, 30)),
}

GLOW_TONES = {"water_dish", "foxfire"}
ATLAS = 512


class UVPacker:
    def __init__(self, width: int = ATLAS, height: int = ATLAS):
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
        bias = {"top": 0.24, "front": 0.14, "left": 0.05, "right": -0.02, "back": -0.06, "bot": -0.22}[fname]
        for py in range(fh):
            for px in range(fw):
                tx, ty = fx + px, fy + py
                if not (0 <= tx < ATLAS and 0 <= ty < ATLAS):
                    continue
                n = noise2d(px + u * 0.11, py + v * 0.13, seed)
                edge = (px == 0 or px == fw - 1 or py == 0 or py == fh - 1)
                t = max(0.0, min(1.0, 0.48 + bias + (n - 0.5) * 0.46))
                if edge and tone in ("obsidian", "iron", "gold", "kappa_shell", "wood_dark", "crimson_lac", "tengu_robe"):
                    t = max(0.0, t - 0.16) if fname != "top" else min(1.0, t + 0.14)
                col = lerp(c0, c1, t * 2.0) if t < 0.5 else lerp(c1, c2, (t - 0.5) * 2.0)
                gcol = (0, 0, 0, 0)

                if pattern == "tiger":
                    if math.sin(px * 1.1 + py * 0.55 + n * 1.6) > 0.42:
                        col = c3
                elif pattern == "rope":
                    tw = (px + py) % 3
                    col = c0 if tw == 0 else (c2 if tw == 2 else c1)
                elif pattern == "ribs":
                    if py % 3 == 0:
                        col = lerp(col, PAL["wood_dark"][0], 0.62)
                    elif (px == fw // 2 and 1 <= py <= fh - 2 and rng.random() < 0.25):
                        col = lerp(col, (32, 18, 16), 0.72)  # faded kanji ink
                elif pattern == "umbrella":
                    if px % 3 == 0:
                        col = PAL["umbrella_oil"][3] if fname == "top" else lerp(col, PAL["ivory"][2], 0.58)
                    elif px % 3 == 1:
                        col = lerp(col, PAL["crimson_lac"][0], 0.22)
                elif pattern == "shell_scutes":
                    # Hex-like cracked ancient carapace + moss crevices
                    if (px + py * 2) % 6 == 0 or (px * 2 - py) % 7 == 0:
                        col = PAL["kappa_shell"][0]
                    elif n > 0.66:
                        col = PAL["moss"][2]
                elif pattern == "iron_studs":
                    if (px + py) % 2 == 0 and n > 0.48:
                        col = PAL["iron"][3]
                    elif py == 0 or py == fh - 1:
                        col = PAL["iron"][0]
                elif pattern == "robe_trim":
                    if py >= fh - 2 and fname in ("front", "back", "left", "right"):
                        col = PAL["gold"][2] if (px % 2 == 0) else c3
                    elif px == 0 or px == fw - 1:
                        col = lerp(col, c3, 0.45)
                elif pattern == "feather_glow":
                    frac = py / max(1, fh - 1)
                    if frac > 0.62:
                        col = lerp(PAL["feather_tip"][1], PAL["feather_tip"][3], (frac - 0.62) / 0.38)
                        gcol = rgba(col, 190)
                elif pattern == "shide":
                    col = lerp(PAL["paper"][1], PAL["paper"][2], n)
                    if py in (1, 2) and fname in ("front", "back"):
                        col = PAL["paper"][3]
                        gcol = rgba(PAL["paper"][3], 70)
                elif pattern == "oni_face" and fname == "front":
                    if py == fh // 2 - 1 and px in (1, 2, fw - 3, fw - 2):
                        col = PAL["eye_amber"][3]
                        gcol = rgba(PAL["eye_amber"][2], 245)
                    elif py == fh // 2 - 2 and 1 <= px <= fw - 2:
                        col = PAL["obsidian"][0]  # deep brow crease
                    elif py >= fh - 2 and 1 <= px <= fw - 2:
                        col = PAL["dark_maw"][0]
                        if px in (1, 2, fw - 3, fw - 2):
                            col = PAL["ivory"][3]
                elif pattern == "tengu_face" and fname == "front":
                    if py == fh // 2 - 1 and px in (1, 2, fw - 3, fw - 2):
                        col = PAL["eye_amber"][3]
                        gcol = rgba(PAL["eye_amber"][2], 235)
                    elif py == 1 and 1 <= px <= fw - 2:
                        col = PAL["beard_white"][3]
                elif pattern == "kappa_face" and fname == "front":
                    if py == fh // 2 - 1 and px in (1, 2, fw - 3, fw - 2):
                        col = PAL["eye_amber"][3]
                        gcol = rgba(PAL["eye_amber"][2], 230)
                    elif py == fh // 2 - 2 and px in (1, 2, fw - 3, fw - 2):
                        col = PAL["kappa_shell"][0]
                elif pattern == "eye_face" and fname == "front":
                    cx, cy = (fw - 1) / 2.0, (fh - 1) / 2.0
                    dist = math.hypot((px - cx) / max(1.0, fw * 0.44), (py - cy) / max(1.0, fh * 0.44))
                    if dist < 0.30:
                        col = (12, 4, 10)
                        gcol = (0, 0, 0, 0)
                    elif dist < 0.68:
                        col = lerp(PAL["eye_amber"][1], PAL["eye_amber"][3], 1.0 - dist)
                        gcol = rgba(col, 245)
                    elif dist < 0.94:
                        col = (242, 232, 224)
                        gcol = rgba((255, 200, 120), 75)
                    else:
                        col = PAL["crimson_lac"][1]
                elif pattern == "oni_muscles" and fname == "front":
                    # Sculpted pectoral & abdominal shadow creases
                    if (py == fh // 2 and 1 < px < fw - 2) or (px == fw // 2 and 1 < py < fh - 2):
                        col = lerp(col, PAL["oni_dark"][0], 0.52)
                elif pattern == "straw_weave":
                    if (px + py) % 2 == 0:
                        col = lerp(col, c0, 0.22)
                    else:
                        col = lerp(col, c2, 0.18)

                if tone in GLOW_TONES and gcol[3] == 0:
                    col = lerp(c1, c3, 0.42 + 0.58 * n)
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
        self.packer = UVPacker(ATLAS, ATLAS)
        self.base = Image.new("RGBA", (ATLAS, ATLAS), (0, 0, 0, 0))
        self.glow = Image.new("RGBA", (ATLAS, ATLAS), (0, 0, 0, 0))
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
        geo = {"texture_size": [ATLAS, ATLAS], "parts": self.parts}
        save_json(MOD_ENT / f"{self.name}.geo.json", geo)
        self.base.save(TEX_ENT / f"{self.name}.png")
        self.glow.save(TEX_ENT / f"{self.name}_glow.png")
        return geo, self.base, self.glow


# ---------------------------------------------------------------------------
# 1. 鬼 (shrine_oni) — Towering Horned Oni Warlord (~62 boxes!)
# ---------------------------------------------------------------------------
def build_oni() -> tuple[dict[str, Any], Image.Image, Image.Image]:
    g = GeoBuilder("shrine_oni")
    g.part("body", None, [0, 7, 0], [
        # Broad muscular upper chest & back trapezius
        g.box([-7.5, -14.5, -4.8], [15.0, 9.5, 9.6], "oni_skin", pattern="oni_muscles"),
        g.box([-6.2, -5.0, -4.2], [12.4, 5.2, 8.4], "oni_skin", pattern="oni_muscles"),
        g.box([-6.8, -13.2, -5.4], [6.2, 5.0, 1.4], "oni_dark"),
        g.box([0.6, -13.2, -5.4], [6.2, 5.0, 1.4], "oni_dark"),
        g.box([-5.8, -15.5, 1.8], [11.6, 5.0, 4.4], "oni_dark"),  # hulking upper back
        # Diagonal braided chest shimenawa sash
        g.box([-6.8, -11.5, -5.6], [13.6, 2.2, 11.2], "rope", rotation=[[0, -10.4, 0], "z", 28], pattern="rope"),
        # Waist shimenawa belt + huge back knot + fluttering shide talismans
        g.box([-7.8, -1.8, -5.0], [15.6, 2.8, 10.0], "rope", pattern="rope"),
        g.box([-3.5, -3.5, 4.8], [7.0, 5.8, 2.8], "rope", pattern="rope"),
        g.box([-2.8, 0.8, 6.0], [2.2, 6.4, 0.9], "paper", rotation=[[-1.7, 0.8, 6.4], "z", 14], pattern="shide"),
        g.box([0.6, 0.8, 6.0], [2.2, 6.4, 0.9], "paper", rotation=[[1.7, 0.8, 6.4], "z", -14], pattern="shide"),
        # Layered tiger-pelt loincloth (front, back, sides) + iron waist clasp
        g.box([-6.8, 0.6, -4.8], [13.6, 4.2, 9.6], "tiger", pattern="tiger"),
        g.box([-4.8, 4.4, -5.1], [9.6, 5.6, 1.4], "tiger", pattern="tiger"),
        g.box([-4.8, 4.4, 3.7], [9.6, 5.2, 1.4], "tiger", pattern="tiger"),
        g.box([-7.1, 3.2, -3.2], [1.4, 5.5, 6.4], "tiger", pattern="tiger"),
        g.box([5.7, 3.2, -3.2], [1.4, 5.5, 6.4], "tiger", pattern="tiger"),
        g.box([-2.0, -1.2, -5.6], [4.0, 3.4, 1.2], "gold"),  # demon crest belt buckle
        # Hanging wooden prayer beads around neck
        g.box([-5.2, -14.8, -5.5], [10.4, 1.8, 1.4], "obsidian"),
        g.box([-4.6, -13.0, -5.7], [1.6, 1.6, 1.4], "gold"),
        g.box([3.0, -13.0, -5.7], [1.6, 1.6, 1.4], "gold"),
    ])
    g.part("head", "body", [0, -14.5, 0], [
        g.box([-5.2, -9.2, -4.8], [10.4, 9.2, 9.6], "oni_skin", pattern="oni_face"),
        # Heavy menacing furrowed brow ridge & lower jutting jaw (raised so glowing eyes stare cleanly!)
        g.box([-5.6, -7.8, -5.5], [11.2, 1.5, 1.6], "oni_dark"),
        g.box([-4.6, -2.0, -5.6], [9.2, 2.2, 1.8], "oni_dark"),
        # 3D protruding lower ivory tusks!
        g.box([-3.6, -4.4, -6.0], [1.4, 3.2, 1.4], "ivory", rotation=[[-2.9, -2.0, -5.3], "x", -16]),
        g.box([2.2, -4.4, -6.0], [1.4, 3.2, 1.4], "ivory", rotation=[[2.9, -2.0, -5.3], "x", -16]),
        # Wild flowing obsidian samurai mane cascading behind
        g.box([-5.8, -10.8, -5.0], [11.6, 3.6, 10.2], "obsidian"),
        g.box([-6.4, -8.5, -2.0], [1.6, 7.5, 6.2], "obsidian"),
        g.box([4.8, -8.5, -2.0], [1.6, 7.5, 6.2], "obsidian"),
        g.box([-4.8, -10.2, 3.8], [9.6, 10.5, 3.2], "obsidian"),
        g.box([-3.6, -3.0, 5.2], [7.2, 8.5, 2.4], "obsidian", rotation=[[0, -3.0, 5.2], "x", 16]),
        # Twin sweeping multi-segment curved obsidian horns with gold bands!
        g.box([-4.8, -14.2, -2.6], [2.4, 5.0, 2.4], "obsidian", rotation=[[-3.6, -9.8, -1.4], "z", -22]),
        g.box([-6.2, -18.2, -3.6], [2.0, 5.2, 2.0], "obsidian", rotation=[[-5.0, -14.2, -2.6], "z", -8]),
        g.box([-4.9, -12.6, -2.9], [2.8, 1.4, 2.8], "gold", rotation=[[-3.6, -9.8, -1.4], "z", -22]),
        g.box([2.4, -14.2, -2.6], [2.4, 5.0, 2.4], "obsidian", rotation=[[3.6, -9.8, -1.4], "z", 22]),
        g.box([4.2, -18.2, -3.6], [2.0, 5.2, 2.0], "obsidian", rotation=[[5.0, -14.2, -2.6], "z", 8]),
        g.box([2.1, -12.6, -2.9], [2.8, 1.4, 2.8], "gold", rotation=[[3.6, -9.8, -1.4], "z", 22]),
    ])
    g.part("left_arm", "body", [-9.8, -12.5, 0], [
        # Heavy spiked iron-and-lacquer samurai pauldron
        g.box([-4.2, -3.2, -4.6], [8.0, 6.2, 9.2], "crimson_lac"),
        g.box([-4.8, -2.8, -5.0], [1.4, 5.4, 10.0], "iron", pattern="iron_studs"),
        g.box([-2.8, -4.8, -1.0], [1.6, 2.4, 1.8], "gold"),  # shoulder spike
        g.box([-2.6, 2.5, -2.8], [5.4, 10.8, 5.6], "oni_skin"),
        # Spiked iron vambrace & clawed fist
        g.box([-3.1, 8.6, -3.2], [6.4, 4.2, 6.4], "iron", pattern="iron_studs"),
        g.box([-3.8, 9.6, -0.8], [1.2, 1.6, 1.6], "ivory"),
        g.box([-2.4, 12.6, -2.6], [5.0, 2.8, 5.2], "oni_dark"),
    ])
    g.part("right_arm", "body", [9.8, -12.5, 0], [
        g.box([-3.8, -3.2, -4.6], [8.0, 6.2, 9.2], "crimson_lac"),
        g.box([3.4, -2.8, -5.0], [1.4, 5.4, 10.0], "iron", pattern="iron_studs"),
        g.box([1.2, -4.8, -1.0], [1.6, 2.4, 1.8], "gold"),
        g.box([-2.8, 2.5, -2.8], [5.4, 10.8, 5.6], "oni_skin"),
        g.box([-3.3, 8.6, -3.2], [6.4, 4.2, 6.4], "iron", pattern="iron_studs"),
        g.box([-2.6, 12.6, -2.6], [5.0, 2.8, 5.2], "oni_dark"),
        # Imposing spiked Kanabo war-club (金砕棒)!
        g.box([-1.8, 12.0, -14.5], [3.6, 3.6, 24.0], "iron", pattern="iron_studs"),
        g.box([-2.6, 11.2, -25.0], [5.2, 5.2, 13.5], "obsidian", pattern="iron_studs"),
        g.box([-1.8, 10.0, -22.5], [1.4, 7.6, 1.4], "gold"),
        g.box([0.4, 10.0, -19.0], [1.4, 7.6, 1.4], "gold"),
        g.box([-3.6, 12.6, -21.0], [7.2, 1.6, 1.6], "ivory"),  # spikes
        g.box([-3.6, 12.6, -17.0], [7.2, 1.6, 1.6], "ivory"),
        g.box([-1.2, 11.6, 9.2], [2.4, 3.2, 3.2], "crimson_lac"),  # pommel tassel
    ])
    for name, lx in (("left_leg", -4.2), ("right_leg", 4.2)):
        g.part(name, "body", [lx, 3.0, 0], [
            g.box([-2.8, 0, -3.0], [5.6, 8.5, 6.0], "oni_skin"),
            g.box([-3.1, 6.2, -3.4], [6.2, 6.2, 6.8], "iron", pattern="iron_studs"),
            g.box([-1.6, 5.4, -3.9], [3.2, 2.4, 1.2], "gold"),  # knee guard
            g.box([-3.0, 11.8, -4.0], [6.0, 2.2, 7.8], "rope", pattern="rope"),  # waraji
        ])
    return g.save()


# ---------------------------------------------------------------------------
# 2. 天狗 (shrine_tengu) — Winged Great Mountain Tengu (~66 boxes!)
# ---------------------------------------------------------------------------
def build_tengu() -> tuple[dict[str, Any], Image.Image, Image.Image]:
    g = GeoBuilder("shrine_tengu")
    g.part("body", None, [0, 7, 0], [
        # Layered yamabushi kimono & flared hakama skirt
        g.box([-5.2, -13.0, -3.6], [10.4, 13.5, 7.2], "tengu_robe", pattern="robe_trim"),
        g.box([-5.8, -2.2, -4.0], [11.6, 3.0, 8.0], "gold"),
        g.box([-6.2, 0.8, -4.4], [12.4, 8.2, 8.8], "tengu_robe", pattern="robe_trim"),
        g.box([-3.2, 0.8, -4.8], [6.4, 7.2, 1.2], "tengu_red"),  # front pleat
        # White & gold ceremonial Kesa stole with 6 3D ivory pom-poms (梵天)
        g.box([-5.5, -13.2, -4.2], [2.4, 9.8, 8.4], "kesa_white"),
        g.box([3.1, -13.2, -4.2], [2.4, 9.8, 8.4], "kesa_white"),
        for_p1 := g.box([-4.8, -11.4, -4.8], [1.8, 1.8, 1.4], "ivory"),
        g.box([-4.8, -8.4, -4.8], [1.8, 1.8, 1.4], "ivory"),
        g.box([-4.8, -5.4, -4.8], [1.8, 1.8, 1.4], "ivory"),
        g.box([3.0, -11.4, -4.8], [1.8, 1.8, 1.4], "ivory"),
        g.box([3.0, -8.4, -4.8], [1.8, 1.8, 1.4], "ivory"),
        g.box([3.0, -5.4, -4.8], [1.8, 1.8, 1.4], "ivory"),
        # Back crimson-gold waist bow & trailing sashes
        g.box([-4.0, -3.0, 3.8], [8.0, 4.2, 2.2], "tengu_red"),
        g.box([-3.2, 0.8, 4.4], [2.2, 7.6, 1.0], "tengu_red", rotation=[[-2.1, 0.8, 4.4], "z", 12]),
        g.box([1.0, 0.8, 4.4], [2.2, 7.6, 1.0], "tengu_red", rotation=[[2.1, 0.8, 4.4], "z", -12]),
    ])
    g.part("head", "body", [0, -13.0, 0], [
        g.box([-4.4, -8.6, -4.4], [8.8, 8.6, 8.8], "tengu_red", pattern="tengu_face"),
        # Iconic long hooked nose
        g.box([-1.1, -5.2, -10.8], [2.2, 2.4, 6.8], "tengu_red"),
        g.box([-1.0, -4.2, -11.4], [2.0, 2.0, 1.6], "crimson_lac"),
        # Dramatic arched snow-white eyebrows & flowing beard
        g.box([-4.8, -6.8, -5.0], [3.6, 1.5, 1.2], "beard_white", rotation=[[-3, -6, -5], "z", 16]),
        g.box([1.2, -6.8, -5.0], [3.6, 1.5, 1.2], "beard_white", rotation=[[3, -6, -5], "z", -16]),
        g.box([-2.8, -2.0, -5.2], [5.6, 4.6, 1.8], "beard_white"),
        g.box([-1.8, 2.2, -5.0], [3.6, 3.2, 1.5], "beard_white"),
        # Wild dark hair + crimson-gold Tokin pillbox crown (頭巾)
        g.box([-4.8, -9.8, -4.8], [9.6, 2.6, 9.6], "obsidian"),
        g.box([-5.2, -7.2, -1.6], [1.4, 6.8, 6.2], "obsidian"),
        g.box([3.8, -7.2, -1.6], [1.4, 6.8, 6.2], "obsidian"),
        g.box([-4.4, -8.8, 3.8], [8.8, 9.2, 2.8], "obsidian"),
        g.box([-2.2, -12.6, -4.6], [4.4, 3.2, 4.4], "crimson_lac"),
        g.box([-2.5, -10.4, -4.9], [5.0, 1.0, 5.0], "gold"),
    ])
    # Huge sweeping multi-feather raven wings (10+ stepped pinion blades each!)
    for wname, sign in (("left_wing", -1), ("right_wing", 1)):
        boxes = []
        # Muscular wing spar curving outward & slightly upward (lowered slightly to blend smoothly into feathers)
        boxes.append(g.box([0 if sign > 0 else -12, -2.2, -0.4], [12, 5.4, 2.0], "obsidian",
                           rotation=[[0, -1, 0.6], "z", -14 * sign]))
        boxes.append(g.box([10 if sign > 0 else -22, -5.2, -0.2], [12, 5.0, 1.8], "feather",
                           rotation=[[10 * sign, -4, 0.6], "z", -5 * sign]))
        # 5 long layered primary pinion feathers with glowing cyan wind-tips
        for i in range(5):
            fx = (12 + i * 2.4) if sign > 0 else (-16.5 - i * 2.4)
            fy = -4.0 + i * 1.4
            flen = 14.5 - i * 1.2
            boxes.append(g.box([fx, fy, 0.0], [3.6, flen, 1.1], "feather_tip",
                               rotation=[[fx + 1.8, fy, 0.5], "z", (18 - i * 6) * sign],
                               pattern="feather_glow"))
        # 4 secondary mid-wing coverts
        for i in range(4):
            fx = (2.5 + i * 2.8) if sign > 0 else (-6.2 - i * 2.8)
            fy = -0.5 + i * 0.8
            boxes.append(g.box([fx, fy, 0.3], [3.2, 10.5 - i * 0.6, 1.2], "feather",
                               rotation=[[fx + 1.6, fy, 0.6], "z", (8 - i * 2) * sign]))
        g.part(wname, "body", [sign * 4.8, -10.8, 3.8], boxes)

    g.part("left_arm", "body", [-6.6, -11.0, 0], [
        g.box([-2.8, -1.2, -2.8], [4.6, 10.2, 5.6], "tengu_robe", pattern="robe_trim"),
        g.box([-2.4, 8.6, -2.2], [3.6, 3.2, 4.4], "tengu_red"),
    ])
    g.part("right_arm", "body", [6.6, -11.0, 0], [
        g.box([-1.8, -1.2, -2.8], [4.6, 10.2, 5.6], "tengu_robe", pattern="robe_trim"),
        g.box([-1.2, 8.6, -2.2], [3.6, 3.2, 4.4], "tengu_red"),
        # Ornate 7-blade sculpted Feather Fan (羽団扇) seamlessly joined to handle!
        g.box([-0.7, 9.2, -16.2], [1.4, 1.4, 16.0], "wood_dark"),
        g.box([-1.3, 8.6, -12.0], [2.6, 2.6, 2.2], "gold"),
        g.box([-5.2, 4.8, -16.6], [10.4, 9.0, 1.2], "feather_tip", pattern="feather_glow"),
        g.box([-3.6, 6.2, -17.0], [7.2, 6.2, 0.9], "tengu_red"),
        g.box([-1.8, 7.6, -17.3], [3.6, 3.4, 0.7], "gold"),
        g.box([-0.8, 10.4, 0.4], [1.6, 4.6, 1.6], "crimson_lac"),
    ])
    for name, lx in (("left_leg", -2.8), ("right_leg", 2.8)):
        g.part(name, "body", [lx, 6.5, 0], [
            g.box([-2.0, 0, -2.2], [4.0, 8.0, 4.4], "obsidian"),
            g.box([-2.2, 6.8, -2.5], [4.4, 1.4, 5.0], "kesa_white"),  # shin wrap
            g.box([-2.4, 8.0, -3.2], [4.8, 1.8, 6.0], "wood_dark"),   # tall single-tooth tengu geta
            g.box([-2.2, 9.8, -0.6], [4.4, 3.2, 1.4], "wood_dark"),
        ])
    return g.save()


# ---------------------------------------------------------------------------
# 3. 河童 (shrine_kappa) — Feral Ancient Moss-Armored Water Yokai (~52 boxes!)
# ---------------------------------------------------------------------------
def build_kappa() -> tuple[dict[str, Any], Image.Image, Image.Image]:
    g = GeoBuilder("shrine_kappa")
    g.part("body", None, [0, 11, 0], [
        # Hunched muscular amphibious torso + pale scaly belly plate
        g.box([-5.2, -8.5, -3.8], [10.4, 11.2, 7.6], "kappa_skin"),
        g.box([-4.0, -7.2, -4.4], [8.0, 9.2, 1.2], "kappa_belly"),
        # Massive domed multi-layered ancient turtle carapace (甲羅)!
        g.box([-6.8, -10.4, 1.4], [13.6, 13.8, 4.8], "kappa_shell", pattern="shell_scutes"),
        g.box([-5.6, -8.8, 5.6], [11.2, 10.6, 2.8], "kappa_shell", pattern="shell_scutes"),
        g.box([-3.6, -7.0, 7.6], [7.2, 7.2, 1.6], "moss"),
        # Raised central dorsal ridge scutes
        g.box([-1.6, -9.2, 7.8], [3.2, 3.2, 1.8], "kappa_beak"),
        g.box([-1.6, -4.8, 8.4], [3.2, 3.2, 1.8], "kappa_beak"),
        g.box([-1.6, -0.4, 7.8], [3.2, 3.2, 1.8], "kappa_beak"),
        # Flared angled rim plates around shell perimeter
        g.box([-7.6, -6.5, 2.0], [1.4, 7.6, 3.4], "moss"),
        g.box([6.2, -6.5, 2.0], [1.4, 7.6, 3.4], "moss"),
        g.box([-5.4, -11.4, 2.2], [10.8, 1.4, 4.2], "kappa_beak"),
        # Waterlogged tattered shrine rope & ofuda stuck onto the back
        g.box([-6.0, -2.6, 1.2], [12.0, 1.6, 7.6], "rope", pattern="rope"),
        g.box([-1.2, -6.0, 9.2], [2.4, 6.2, 0.7], "paper", pattern="shide"),
    ])
    g.part("head", "body", [0, -8.5, -1.2], [
        g.box([-4.8, -7.2, -4.8], [9.6, 7.2, 9.2], "kappa_skin", pattern="kappa_face"),
        # Heavy reptilian brow ridge (raised slightly so glowing golden eyes glare clearly!)
        g.box([-5.2, -6.8, -5.4], [10.4, 1.4, 1.6], "kappa_shell"),
        # 3D snapping ochre-yellow upper & lower beak
        g.box([-2.4, -3.6, -7.4], [4.8, 1.8, 3.0], "kappa_beak"),
        g.box([-1.9, -1.6, -6.8], [3.8, 1.2, 2.4], "kappa_beak"),
        # Tangled dark-teal swamp-weed hair draping around cheeks & nape
        g.box([-5.4, -6.8, -1.2], [1.6, 7.8, 6.4], "swamp_hair"),
        g.box([3.8, -6.8, -1.2], [1.6, 7.8, 6.4], "swamp_hair"),
        g.box([-4.6, -6.6, 3.6], [9.2, 8.2, 2.4], "swamp_hair"),
        # Stone-rimmed crown water dish (皿) brimming with luminous cyan spirit water!
        g.box([-4.4, -8.6, -4.4], [8.8, 1.8, 8.8], "kappa_beak"),
        g.box([-3.4, -9.2, -3.4], [6.8, 1.2, 6.8], "water_dish"),
        g.box([-1.6, -9.6, -1.6], [3.2, 0.8, 3.2], "foxfire"),
    ])
    for name, sign in (("left_arm", -1), ("right_arm", 1)):
        ox = -2.4 if sign < 0 else -1.2
        g.part(name, "body", [sign * 6.4, -6.8, -1.0], [
            g.box([ox - 0.6 * (sign < 0), -1.0, -2.4], [4.2, 5.2, 4.8], "moss"),
            g.box([ox, 3.2, -2.0], [3.6, 7.6, 4.0], "kappa_skin"),
            g.box([ox - 0.6, 10.2, -3.0], [4.8, 2.0, 5.6], "moss"),  # webbed hand
            g.box([ox - 0.4, 10.6, -4.6], [1.0, 1.2, 2.0], "ivory"),  # claws
            g.box([ox + 1.4, 10.6, -4.8], [1.0, 1.2, 2.2], "ivory"),
            g.box([ox + 3.2, 10.6, -4.6], [1.0, 1.2, 2.0], "ivory"),
        ])
    for name, lx in (("left_leg", -3.4), ("right_leg", 3.4)):
        g.part(name, "body", [lx, 2.8, 0], [
            g.box([-2.4, 0, -2.6], [4.8, 6.0, 5.2], "kappa_skin"),
            g.box([-2.6, 4.4, -3.2], [5.2, 2.2, 1.4], "moss"),  # mossy knee
            g.box([-2.2, 5.6, -2.2], [4.4, 4.2, 4.4], "kappa_skin"),
            g.box([-2.8, 8.8, -4.8], [5.6, 2.0, 7.4], "moss"),  # broad webbed feet
            g.box([-2.4, 9.2, -6.0], [1.0, 1.0, 1.6], "ivory"),
            g.box([-0.5, 9.2, -6.2], [1.0, 1.0, 1.8], "ivory"),
            g.box([1.4, 9.2, -6.0], [1.0, 1.0, 1.6], "ivory"),
        ])
    return g.save()


# ---------------------------------------------------------------------------
# 4. 提灯お化け (shrine_lantern) — Haunted Split-Jaw Chochin (~38 boxes!)
# ---------------------------------------------------------------------------
def build_lantern() -> tuple[dict[str, Any], Image.Image, Image.Image]:
    g = GeoBuilder("shrine_lantern")
    g.part("body", None, [0, 11, 0], [
        # Bulging multi-ribbed accordion lantern dome
        g.box([-5.8, -8.5, -5.8], [11.6, 9.5, 11.6], "lantern_paper", pattern="ribs"),
        g.box([-6.4, -6.5, -5.4], [12.8, 5.5, 10.8], "lantern_paper", pattern="ribs"),
        g.box([-5.4, -6.5, -6.4], [10.8, 5.5, 12.8], "lantern_paper", pattern="ribs"),
        # Dark lacquered wooden top rim, bail & frayed hanging cord
        g.box([-5.4, -10.8, -5.4], [10.8, 2.4, 10.8], "wood_dark"),
        g.box([-3.6, -13.8, -0.9], [7.2, 3.2, 1.8], "iron"),
        g.box([-1.0, -16.8, -1.0], [2.0, 3.2, 2.0], "rope", pattern="rope"),
        # Hollow dark mouth interior
        g.box([-5.0, 0.8, -5.2], [10.0, 2.4, 10.0], "dark_maw"),
        # Upper jagged bamboo-splinter teeth
        g.box([-4.2, 0.8, -6.0], [1.2, 1.8, 0.9], "ivory"),
        g.box([-1.8, 0.8, -6.0], [1.2, 2.0, 0.9], "ivory"),
        g.box([0.6, 0.8, -6.0], [1.2, 2.0, 0.9], "ivory"),
        g.box([3.0, 0.8, -6.0], [1.2, 1.8, 0.9], "ivory"),
        # Oversized protruding bloodshot glowing cyclopean eye + sculpted eyelid
        g.box([-3.8, -7.8, -7.0], [7.6, 6.8, 1.8], "eye_amber", pattern="eye_face"),
        g.box([-4.2, -8.4, -7.4], [8.4, 1.4, 2.0], "crimson_lac"),
    ])
    g.part("jaw", "body", [0, 3.0, 4.5], [
        g.box([-5.6, 0.0, -10.2], [11.2, 2.8, 10.8], "lantern_paper", pattern="ribs"),
        g.box([-5.2, 2.6, -9.8], [10.4, 2.2, 10.2], "wood_dark"),
        g.box([-3.6, -1.4, -10.4], [1.2, 1.8, 0.9], "ivory"),
        g.box([-0.6, -1.4, -10.4], [1.2, 2.2, 0.9], "ivory"),
        g.box([2.4, -1.4, -10.4], [1.2, 1.8, 0.9], "ivory"),
    ])
    g.part("tongue", "jaw", [0, 0.2, -9.6], [
        g.box([-2.0, -0.4, -1.4], [4.0, 5.2, 1.6], "tongue", rotation=[[0, 0, -0.6], "x", -22]),
        g.box([-1.6, 4.0, -2.6], [3.2, 4.2, 1.4], "tongue", rotation=[[0, 4.0, -1.9], "x", -34]),
        g.box([-1.2, 7.2, -4.4], [2.4, 3.0, 1.2], "tongue", rotation=[[0, 7.2, -3.8], "x", -14]),
    ])
    g.part("tassel", "body", [0, 7.6, 0], [
        g.box([-1.6, 0, -1.6], [3.2, 2.2, 3.2], "gold"),
        g.box([-1.3, 2.0, -1.3], [2.6, 4.2, 2.6], "crimson_lac"),
    ])
    g.part("wisp_left", "body", [-9.0, -5.0, 1.0], [
        g.box([-1.4, -2.0, -1.4], [2.8, 3.4, 2.8], "foxfire"),
        g.box([-0.8, -3.4, -0.8], [1.6, 1.6, 1.6], "water_dish"),
    ])
    g.part("wisp_right", "body", [9.0, -3.0, -1.0], [
        g.box([-1.4, -2.0, -1.4], [2.8, 3.4, 2.8], "foxfire"),
        g.box([-0.8, -3.4, -0.8], [1.6, 1.6, 1.6], "water_dish"),
    ])
    return g.save()


# ---------------------------------------------------------------------------
# 5. 唐傘お化け (shrine_umbrella) — Armed Tattered Karakasa (~42 boxes!)
# ---------------------------------------------------------------------------
def build_umbrella() -> tuple[dict[str, Any], Image.Image, Image.Image]:
    g = GeoBuilder("shrine_umbrella")
    g.part("body", None, [0, 11, 0], [
        # Flared multi-tiered crimson & ivory tattered oil-paper dome
        g.box([-7.2, -10.5, -7.2], [14.4, 4.5, 14.4], "umbrella_oil", pattern="umbrella"),
        g.box([-5.8, -15.2, -5.8], [11.6, 5.0, 11.6], "umbrella_oil", pattern="umbrella"),
        g.box([-4.0, -19.2, -4.0], [8.0, 4.2, 8.0], "umbrella_oil", pattern="umbrella"),
        g.box([-2.2, -21.8, -2.2], [4.4, 3.0, 4.4], "wood_dark"),
        g.box([-1.2, -24.8, -1.2], [2.4, 3.2, 2.4], "gold"),
        # Protruding scalloped bamboo ribs around canopy rim
        g.box([-7.8, -6.2, -7.8], [15.6, 1.8, 15.6], "wood_dark"),
        g.box([-8.4, -5.8, -0.8], [16.8, 1.2, 1.6], "rope"),
        g.box([-0.8, -5.8, -8.4], [1.6, 1.2, 16.8], "rope"),
        # Huge staring cyclopean spirit eye + angry brow eyelid
        g.box([-3.6, -13.6, -7.8], [7.2, 6.4, 1.8], "eye_amber", pattern="eye_face"),
        g.box([-4.0, -14.2, -8.2], [8.0, 1.4, 2.0], "crimson_lac"),
        # Central lacquered bamboo shaft
        g.box([-1.2, -5.0, -1.2], [2.4, 11.8, 2.4], "wood_dark"),
    ])
    for name, sign in (("left_arm", -1), ("right_arm", 1)):
        g.part(name, "body", [sign * 5.2, -5.2, -1.5], [
            g.box([sign * 0.4 - (1.2 if sign < 0 else 0), 0.0, -1.2], [2.0, 5.2, 2.2], "wood_dark",
                  rotation=[[0, 0, 0], "z", sign * -22]),
            g.box([sign * 1.4 - (1.4 if sign < 0 else 0), 4.0, -2.2], [2.2, 4.8, 2.2], "skin_pale"),
            g.box([sign * 1.4 - (1.4 if sign < 0 else 0), 8.2, -3.2], [2.4, 1.4, 3.0], "obsidian"),
        ])
    g.part("tongue", "body", [0, -5.6, -6.8], [
        g.box([-2.0, -0.4, -1.2], [4.0, 5.8, 1.5], "tongue", rotation=[[0, 0, -0.2], "x", -20]),
        g.box([-1.5, 4.6, -2.4], [3.0, 4.2, 1.4], "tongue", rotation=[[0, 4.6, -1.8], "x", -14]),
        g.box([-1.0, 8.2, -3.2], [2.0, 2.6, 1.2], "tongue"),
    ])
    g.part("leg", "body", [0, 5.5, 0], [
        g.box([-1.8, -0.5, -1.8], [3.6, 6.2, 3.6], "skin_pale"),
        g.box([-2.1, 4.0, -2.1], [4.2, 1.8, 4.2], "kesa_white"),  # white ankle wrap
        g.box([-2.4, 5.6, -3.8], [4.8, 1.8, 6.8], "wood_dark"),   # tall double-tooth geta
        g.box([-2.2, 7.2, -2.6], [4.4, 1.8, 1.4], "wood_dark"),
        g.box([-2.2, 7.2, 1.2], [4.4, 1.8, 1.4], "wood_dark"),
    ])
    return g.save()


# ---------------------------------------------------------------------------
# 6. 一つ目小僧 (shrine_one_eye) — Straw-Hatted Spirit Child (~36 boxes!)
# ---------------------------------------------------------------------------
def build_one_eye() -> tuple[dict[str, Any], Image.Image, Image.Image]:
    g = GeoBuilder("shrine_one_eye")
    g.part("body", None, [0, 14, 0], [
        g.box([-4.0, -6.5, -3.0], [8.0, 11.8, 6.0], "slate_kimono", pattern="robe_trim"),
        g.box([-4.4, 0.2, -3.4], [8.8, 2.6, 6.8], "crimson_lac"),
        g.box([-2.4, -0.2, 3.2], [4.8, 3.4, 1.8], "gold"),  # back obi bow
        g.box([-3.6, -6.6, -3.4], [7.2, 1.6, 6.8], "wood_dark"),  # wooden prayer beads (数珠)
    ])
    g.part("head", "body", [0, -6.5, 0], [
        g.box([-4.4, -8.2, -4.2], [8.8, 8.2, 8.4], "skin_pale"),
        # Oversized glowing cyclopean eye peeking under brim
        g.box([-3.2, -5.8, -5.2], [6.4, 5.2, 1.6], "eye_amber", pattern="eye_face"),
        g.box([-3.6, -6.2, -5.5], [7.2, 1.2, 1.8], "slate_kimono"),
        # Oversized tilted tattered woven straw Kasa hat (笠)
        g.box([-8.6, -9.4, -8.6], [17.2, 1.8, 17.2], "straw", rotation=[[0, -8.5, 0], "x", 8], pattern="straw_weave"),
        g.box([-6.2, -11.4, -6.2], [12.4, 2.2, 12.4], "straw", rotation=[[0, -10.5, 0], "x", 8], pattern="straw_weave"),
        g.box([-3.6, -13.0, -3.6], [7.2, 1.8, 7.2], "straw", rotation=[[0, -12.0, 0], "x", 8], pattern="straw_weave"),
        g.box([-1.8, -14.0, -1.8], [3.6, 1.2, 3.6], "wood_dark", rotation=[[0, -13.0, 0], "x", 8]),
        # Dangling crimson ofuda talisman hanging from front hat brim
        g.box([3.6, -8.2, -8.2], [2.2, 6.4, 0.7], "paper", pattern="shide"),
    ])
    for name, sign in (("left_arm", -1), ("right_arm", 1)):
        ox = -2.2 if sign < 0 else -1.2
        g.part(name, "body", [sign * 4.8, -5.2, 0], [
            g.box([ox, -0.4, -2.6], [3.4, 7.6, 5.2], "slate_kimono", pattern="robe_trim"),
            g.box([ox + 0.4, 6.8, -1.6], [2.4, 2.0, 3.2], "skin_pale"),
        ])
    for name, lx in (("left_leg", -2.0), ("right_leg", 2.0)):
        g.part(name, "body", [lx, 5.2, 0], [
            g.box([-1.6, 0, -1.8], [3.2, 4.2, 3.6], "slate_kimono"),
            g.box([-1.9, 3.8, -2.8], [3.8, 1.4, 5.0], "wood_dark"),
        ])
    g.part("wisp", "body", [-7.5, -10.0, 0.5], [
        g.box([-1.2, -1.6, -1.2], [2.4, 2.8, 2.4], "foxfire"),
    ])
    return g.save()


# ---------------------------------------------------------------------------
# 4-Angle Exact-UV Software Renderer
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


def render_geo_view(
    geo: dict[str, Any],
    base_img: Image.Image,
    glow_img: Image.Image,
    size: tuple[int, int],
    yaw_deg: float,
    pitch_deg: float = 12.0,
) -> Image.Image:
    W, H = size
    out = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    draw = ImageDraw.Draw(out)
    parts_map = {p["name"]: p for p in geo["parts"]}

    def world_pivot(pname: str) -> tuple[float, float, float]:
        cur = parts_map.get(pname)
        tx = ty = tz = 0.0
        while cur is not None:
            pv = cur["pivot"]
            tx += pv[0]; ty += pv[1]; tz += pv[2]
            parent = cur.get("parent")
            cur = parts_map.get(parent) if parent else None
        return (tx, ty, tz)

    min_x = min_y = 1e9
    max_x = max_y = -1e9
    raw_quads = []
    iw, ih = base_img.size

    for part in geo["parts"]:
        px0, py0, pz0 = world_pivot(part["name"])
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
                wc.append((px0 + cx, py0 + cy, pz0 + cz))
            face_defs = [
                ((0, 1, 2, 3), u + dz,          v + dz, dx, dy, 1.00),
                ((5, 4, 7, 6), u + dz * 2 + dx, v + dz, dx, dy, 0.72),
                ((4, 0, 3, 7), u,               v + dz, dz, dy, 0.80),
                ((1, 5, 6, 2), u + dz + dx,     v + dz, dz, dy, 0.88),
                ((4, 5, 1, 0), u + dz,          v,      dx, dz, 1.10),
                ((3, 2, 6, 7), u + dz + dx,     v,      dx, dz, 0.60),
            ]
            for idxs, fu, fv, fw, fh, shade in face_defs:
                pts3 = []
                for idx in idxs:
                    rx, ry, rz = _rot_axis(wc[idx], "y", yaw_deg)
                    rx, ry, rz = _rot_axis((rx, ry, rz), "x", pitch_deg)
                    pts3.append((rx, ry, rz))
                    min_x = min(min_x, rx); max_x = max(max_x, rx)
                    min_y = min(min_y, ry); max_y = max(max_y, ry)
                depth = sum(p[2] for p in pts3) / 4.0
                raw_quads.append((depth, pts3, (fu, fv, fw, fh), shade))

    span = max(14.0, max_x - min_x, max_y - min_y)
    scale = min(W, H) * 0.82 / span
    cx0, cy0 = (min_x + max_x) / 2.0, (min_y + max_y) / 2.0
    raw_quads.sort(key=lambda item: -item[0])

    for _, pts3, (fu, fv, fw, fh), shade in raw_quads:
        p0, p1, p2, p3 = [(W / 2.0 + (p[0] - cx0) * scale, H / 2.0 + (p[1] - cy0) * scale) for p in pts3]
        draw.polygon([p0, p1, p2, p3], outline=rgba((14, 12, 22), 140))
        step_x = max(1, fw // 6)
        step_y = max(1, fh // 6)
        for ty in range(0, fh, step_y):
            v0, v1 = ty / fh, min(1.0, (ty + step_y) / fh)
            for tx in range(0, fw, step_x):
                u0, u1 = tx / fw, min(1.0, (tx + step_x) / fw)
                sx_px, sy_px = fu + tx, fv + ty
                if not (0 <= sx_px < iw and 0 <= sy_px < ih):
                    continue
                br, bg, bb, ba = base_img.getpixel((sx_px, sy_px))
                if ba < 20:
                    continue
                gr, gg, gb, ga = glow_img.getpixel((sx_px, sy_px))
                col = (max(clamp(br * shade), gr), max(clamp(bg * shade), gg), max(clamp(bb * shade), gb)) if ga > 20 \
                    else (clamp(br * shade), clamp(bg * shade), clamp(bb * shade))
                def bilerp(uu: float, vv: float) -> tuple[float, float]:
                    tx0 = p0[0] + (p1[0] - p0[0]) * uu
                    ty0 = p0[1] + (p1[1] - p0[1]) * uu
                    bx0 = p3[0] + (p2[0] - p3[0]) * uu
                    by0 = p3[1] + (p2[1] - p3[1]) * uu
                    return (tx0 + (bx0 - tx0) * vv, ty0 + (by0 - ty0) * vv)
                draw.polygon([bilerp(u0, v0), bilerp(u1, v0), bilerp(u1, v1), bilerp(u0, v1)], fill=rgba(col, 255))
    return out


def render_sheet(
    title: str,
    rows: list[tuple[str, dict[str, Any], Image.Image, Image.Image]],
    filename: str,
) -> None:
    cols = [("FRONT (正面)", 0), ("3/4 VIEW (斜め)", -36), ("SIDE (横)", 90), ("BACK (背面)", 180)]
    cell_w, cell_h = 235, 250
    W = 195 + len(cols) * cell_w + 26
    H = 84 + len(rows) * cell_h + 24
    canvas = Image.new("RGBA", (W, H), (14, 15, 26, 255))
    d = ImageDraw.Draw(canvas)
    for y in range(H):
        d.line([0, y, W, y], fill=rgba(lerp((24, 18, 36), (10, 14, 24), y / H)))
    ft = load_font(24)
    fs = load_font(17)
    fl = load_font(14)
    d.text((24, 20), title, fill=(252, 234, 192, 255), font=ft)
    d.line([24, 58, W - 24, 58], fill=(192, 54, 54, 220), width=2)

    for ci, (clbl, _) in enumerate(cols):
        d.text((195 + ci * cell_w + 56, 66), clbl, fill=(172, 226, 250, 255), font=fl)

    for ri, (label, geo, bimg, gimg) in enumerate(rows):
        ry = 90 + ri * cell_h
        bcount = sum(len(p["boxes"]) for p in geo["parts"])
        d.rounded_rectangle([18, ry + 8, W - 18, ry + cell_h - 6], radius=10,
                            fill=(22, 24, 42, 195), outline=(96, 66, 82, 175))
        d.text((32, ry + cell_h // 2 - 22), f"{label}\n[{bcount} boxes]", fill=(248, 238, 218, 255), font=fs)
        for ci, (_, yaw) in enumerate(cols):
            spr = render_geo_view(geo, bimg, gimg, (cell_w - 14, cell_h - 24), yaw_deg=yaw, pitch_deg=11.0)
            canvas.alpha_composite(spr, (195 + ci * cell_w + 7, ry + 12))

    canvas.save(PREV_BUILD / filename)
    canvas.save(PREV_ART / filename)


def main() -> None:
    oni = build_oni()
    tengu = build_tengu()
    kappa = build_kappa()
    lantern = build_lantern()
    umbrella = build_umbrella()
    one_eye = build_one_eye()

    render_sheet(
        "荒れた神社 — 守護妖怪 全面造形刷新 (鬼 / 天狗 / 河童・512×512 UV)",
        [("鬼\nshrine_oni", *oni), ("天狗\nshrine_tengu", *tengu), ("河童\nshrine_kappa", *kappa)],
        "shrine_yokai_guardians_preview.png",
    )
    render_sheet(
        "荒れた神社 — 徘徊妖怪 全面造形刷新 (提灯 / 唐傘 / 一つ目・512×512 UV)",
        [("提灯お化け\nshrine_lantern", *lantern), ("唐傘お化け\nshrine_umbrella", *umbrella), ("一つ目小僧\nshrine_one_eye", *one_eye)],
        "shrine_yokai_ordinary_preview.png",
    )
    print("Overhauled all 6 yokai models & 4-angle previews.")


if __name__ == "__main__":
    main()
