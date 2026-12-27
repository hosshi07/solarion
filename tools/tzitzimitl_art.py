#!/usr/bin/env python3
"""Generate Tzitzimitl (ツィツィミトル) — Astral Cavern eclipse-skeleton star deity boss:
- Sculpted multi-bone .geo.json (256x256 UV layout)
- Multi-material shaded texture + emissive glow map (256x256)
- Custom Boss Health Bar assets (wings.png 80x40, eclipse.png 28x13, astral.png 192x10)
- Multi-angle UV-textured preview (Front / Side / Back / Glow / Boss Bar / Summon Flow)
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
TEX_BOSS = ASSETS / "textures/gui/boss/tzitzimitl"
PREV_BUILD = ROOT / "build/astral_cavern_previews"
PREV_ART = Path(r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc\astral_cavern_previews")

for d in (MOD_ENT, TEX_ENT, TEX_BOSS, PREV_BUILD, PREV_ART):
    d.mkdir(parents=True, exist_ok=True)


def clamp(v: float, lo: float = 0.0, hi: float = 255.0) -> int:
    return int(max(lo, min(hi, round(v))))


def lerp_rgb(a: tuple[int, int, int], b: tuple[int, int, int], t: float) -> tuple[int, int, int]:
    t = max(0.0, min(1.0, t))
    return (clamp(a[0] + (b[0] - a[0]) * t), clamp(a[1] + (b[1] - a[1]) * t), clamp(a[2] + (b[2] - a[2]) * t))


def rgba(c: tuple[int, int, int], a: int = 255) -> tuple[int, int, int, int]:
    return (clamp(c[0]), clamp(c[1]), clamp(c[2]), clamp(a))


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


def noise2d(x: float, y: float, seed: int = 0) -> float:
    return (
        math.sin(x * 0.77 + y * 0.41 + seed * 1.9) * 0.45
        + math.cos(x * 0.43 - y * 0.89 + seed * 2.1) * 0.35
        + math.sin((x + y) * 1.15 + seed * 0.7) * 0.20
    ) * 0.5 + 0.5


# Mesoamerican cosmic star-eclipse material palettes: (deep, mid, light, accent)
PAL = {
    "obsidian":  ((7, 8, 18),     (16, 20, 40),    (32, 38, 70),    (62, 74, 118)),
    "nebula":    ((8, 10, 30),    (22, 24, 72),    (46, 52, 128),   (96, 136, 224)),
    "bone":      ((128, 122, 116),(192, 186, 174), (228, 222, 208), (250, 246, 234)),
    "gold":      ((116, 78, 22),  (192, 140, 46),  (242, 198, 92),  (255, 238, 166)),
    "cyan_glow": ((34, 136, 182), (82, 208, 242),  (164, 244, 255), (242, 254, 255)),
    "eclipse":   ((28, 14, 48),   (66, 26, 98),    (168, 72, 196),  (255, 214, 122)),
    "wisp":      ((26, 58, 136),  (68, 146, 228),  (148, 228, 255), (238, 252, 255)),
}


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
        light_bias = {"top": 0.20, "front": 0.12, "left": 0.04, "right": -0.02, "back": -0.06, "bot": -0.18}[fname]
        for py in range(fh):
            for px in range(fw):
                tx, ty = fx + px, fy + py
                if not (0 <= tx < 256 and 0 <= ty < 256):
                    continue
                n = noise2d(px + u * 0.13, py + v * 0.17, seed)
                edge = (px == 0 or px == fw - 1 or py == 0 or py == fh - 1)
                t = max(0.0, min(1.0, 0.45 + light_bias + (n - 0.5) * 0.42))
                if edge and tone in ("obsidian", "gold", "bone"):
                    t = max(0.0, t - 0.14) if fname != "top" else min(1.0, t + 0.10)
                if t < 0.5:
                    col = lerp_rgb(c0, c1, t * 2.0)
                else:
                    col = lerp_rgb(c1, c2, (t - 0.5) * 2.0)

                glow_col = (0, 0, 0, 0)
                if tone == "cyan_glow":
                    col = lerp_rgb(c1, c3, 0.45 + 0.55 * n)
                    glow_col = rgba(lerp_rgb(c1, c3, 0.5 + 0.5 * n), 245)
                elif tone == "wisp":
                    col = lerp_rgb(c0, c3, (1.0 - py / max(1, fh)) * 0.75 + 0.25 * n)
                    glow_col = rgba(col, 215)
                elif tone == "eclipse":
                    col = lerp_rgb(c1, c3, 0.25 + 0.75 * n)
                    if n > 0.60:
                        glow_col = rgba(c3 if rng.random() < 0.35 else c2, 220)
                elif tone == "nebula":
                    # Drifting starfield flecks on the cosmic mantle
                    if rng.random() < 0.065:
                        star_c = rng.choice([(188, 240, 255), (255, 228, 148), (242, 248, 255)])
                        col = star_c
                        glow_col = rgba(star_c, 225)
                    elif py == fh - 1 and fname in ("front", "back", "left", "right"):
                        col = PAL["gold"][2]
                        glow_col = rgba(PAL["gold"][2], 110)
                elif tone == "gold" and n > 0.72:
                    col = c3
                    glow_col = rgba(c3, 95)

                bpx[tx, ty] = rgba(col)
                if glow_col[3] > 0:
                    gpx[tx, ty] = glow_col


def build_tzitzimitl() -> tuple[dict[str, Any], Image.Image, Image.Image]:
    packer = UVPacker(256, 256)
    base = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    glow = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    parts: list[dict[str, Any]] = []
    seed_i = 1

    def mk_box(origin: list[float], size: list[float], tone: str, rotation: list[Any] | None = None) -> dict[str, Any]:
        nonlocal seed_i
        dx, dy, dz = max(1, math.ceil(size[0])), max(1, math.ceil(size[1])), max(1, math.ceil(size[2]))
        u, v = packer.alloc(2 * (dx + dz), dy + dz)
        paint_box_uv(base, glow, u, v, size[0], size[1], size[2], tone, seed_i)
        seed_i += 1
        bx: dict[str, Any] = {"origin": origin, "size": size, "uv": [u, v]}
        if rotation is not None:
            bx["rotation"] = rotation
        return bx

    def add_part(name: str, pivot: list[float], boxes: list[dict[str, Any]], parent: str | None = None) -> None:
        entry: dict[str, Any] = {"name": name, "pivot": pivot, "boxes": boxes}
        if parent is not None:
            entry["parent"] = parent
        parts.append(entry)

    # --- BODY (grounded pivot at y=6.0 so bottom wisps hover cleanly near y=24 -> ~3.88B tall at scale 1.24) ---
    body_boxes = [
        # Deep cosmic star-void inner torso
        mk_box([-5.2, -13.0, -3.2], [10.4, 14.0, 6.4], "nebula"),
        # Eclipsed solar-heart core recessed in sternum
        mk_box([-2.8, -9.8, -3.8], [5.6, 5.6, 1.4], "obsidian"),
        mk_box([-2.0, -9.0, -4.1], [4.0, 4.0, 0.9], "eclipse"),
        mk_box([-1.0, -8.0, -4.3], [2.0, 2.0, 0.7], "cyan_glow"),
        # Sculpted bone ribcage arches framing the eclipsed heart
        mk_box([-6.0, -11.4, -3.7], [12.0, 1.6, 1.2], "bone"),
        mk_box([-5.8, -8.4, -3.65], [2.8, 1.4, 1.1], "bone"),
        mk_box([3.0, -8.4, -3.65], [2.8, 1.4, 1.1], "bone"),
        mk_box([-5.2, -5.6, -3.55], [2.6, 1.3, 1.0], "bone"),
        mk_box([2.6, -5.6, -3.55], [2.6, 1.3, 1.0], "bone"),
        mk_box([-4.8, -2.8, -3.4], [9.6, 1.3, 1.0], "bone"),
        # Back spine ridges
        mk_box([-1.5, -13.2, 2.7], [3.0, 14.4, 1.6], "bone"),
        # Obsidian collar & burnished gold Mesoamerican pectoral necklace
        mk_box([-7.0, -14.2, -4.2], [14.0, 2.4, 8.4], "obsidian"),
        mk_box([-7.4, -13.6, -4.5], [14.8, 1.2, 9.0], "gold"),
        # Gilded Aztec waist belt & glowing turquoise-gold loin emblem
        mk_box([-6.0, -0.4, -3.8], [12.0, 2.6, 7.6], "obsidian"),
        mk_box([-6.4, -0.8, -4.1], [12.8, 1.1, 8.2], "gold"),
        mk_box([-2.2, 1.6, -4.15], [4.4, 5.2, 1.1], "gold"),
        mk_box([-1.2, 2.8, -4.35], [2.4, 2.8, 0.7], "cyan_glow"),
    ]
    add_part("body", [0.0, 6.0, 0.0], body_boxes)

    # --- HEAD (Aztec celestial bone-skull + glowing turquoise star-eyes + sweeping feathered eclipse headdress) ---
    head_boxes = [
        mk_box([-4.4, -8.8, -4.2], [8.8, 8.8, 8.4], "bone"),
        # Obsidian war-mask cheek crests & jaw teeth
        mk_box([-4.8, -4.8, -4.55], [2.0, 3.6, 1.4], "obsidian"),
        mk_box([2.8, -4.8, -4.55], [2.0, 3.6, 1.4], "obsidian"),
        mk_box([-2.8, -1.2, -4.65], [5.6, 1.8, 1.3], "bone"),
        mk_box([-1.8, -2.5, -4.55], [1.2, 1.4, 1.0], "obsidian"),
        mk_box([0.6, -2.5, -4.55], [1.2, 1.4, 1.0], "obsidian"),
        # Glowing cyan-turquoise star eyes inside deep obsidian sockets
        mk_box([-3.4, -6.2, -4.5], [2.5, 2.1, 0.9], "obsidian"),
        mk_box([0.9, -6.2, -4.5], [2.5, 2.1, 0.9], "obsidian"),
        mk_box([-2.7, -5.8, -4.75], [1.4, 1.3, 0.6], "cyan_glow"),
        mk_box([1.3, -5.8, -4.75], [1.4, 1.3, 0.6], "cyan_glow"),
        # Central forehead eclipse star jewel
        mk_box([-1.0, -8.4, -4.7], [2.0, 2.0, 0.9], "gold"),
        mk_box([-0.5, -7.9, -4.95], [1.0, 1.0, 0.5], "cyan_glow"),
        # Sweeping layered eclipse-gold headdress plumes
        mk_box([-5.2, -10.8, -3.6], [10.4, 2.4, 7.2], "gold"),
        mk_box([-2.2, -16.8, -1.4], [4.4, 6.4, 2.8], "obsidian"),
        mk_box([-1.2, -18.2, -1.1], [2.4, 8.2, 2.2], "cyan_glow"),
        mk_box([-7.6, -15.4, -1.2], [3.6, 6.8, 2.4], "gold", [[-5.8, -10.4, 0.0], "z", -26]),
        mk_box([4.0, -15.4, -1.2], [3.6, 6.8, 2.4], "gold", [[5.8, -10.4, 0.0], "z", 26]),
        mk_box([-10.6, -13.2, 0.2], [3.2, 6.2, 2.0], "nebula", [[-8.0, -9.2, 1.0], "z", -44]),
        mk_box([7.4, -13.2, 0.2], [3.2, 6.2, 2.0], "nebula", [[8.0, -9.2, 1.0], "z", 44]),
    ]
    add_part("head", [0.0, -14.2, 0.0], head_boxes, "body")

    # --- CROWN HALO (Large rotating gilded solar-eclipse halo behind head) ---
    halo_boxes = []
    ring_r = 12.6
    for i in range(12):
        ang = i * math.tau / 12.0
        hx = math.cos(ang) * ring_r
        hy = math.sin(ang) * ring_r
        tone = "gold" if i % 2 == 0 else "obsidian"
        halo_boxes.append(mk_box([hx - 1.5, hy - 1.5, -0.7], [3.0, 3.0, 1.4], tone))
        if i % 3 == 0:
            sx = math.cos(ang) * (ring_r + 2.8)
            sy = math.sin(ang) * (ring_r + 2.8)
            halo_boxes.append(mk_box([sx - 1.0, sy - 1.0, -0.5], [2.0, 2.0, 1.0], "cyan_glow"))
    add_part("crown_halo", [0.0, -21.0, 6.2], halo_boxes, "body")

    # --- ARMS (Floating segmented obsidian & bone arms with elongated glowing star-claws) ---
    for side_name, sgn in (("right_arm", -1.0), ("left_arm", 1.0)):
        px = sgn * 7.8
        ox_base = -4.2 if sgn < 0 else 0.0
        arm_boxes = [
            # Grand layered Mesoamerican shoulder pauldron
            mk_box([ox_base - (1.8 if sgn < 0 else 0.4), -3.2, -3.4], [6.4, 4.4, 6.8], "obsidian"),
            mk_box([ox_base - (2.4 if sgn < 0 else 0.6), -3.8, -3.8], [7.2, 1.4, 7.6], "gold"),
            # Upper bone & floating gap forearm
            mk_box([ox_base + (0.6 if sgn < 0 else 0.4), 1.4, -1.7], [3.2, 5.8, 3.4], "bone"),
            mk_box([ox_base + (0.1 if sgn < 0 else 0.0), 7.8, -2.1], [4.0, 6.2, 4.2], "obsidian"),
            # Orbiting cyan astral wrist ring
            mk_box([ox_base - (0.6 if sgn < 0 else 0.6), 9.4, -2.8], [5.2, 1.2, 5.6], "cyan_glow"),
            # Elongated glowing star-claws
            mk_box([ox_base + (0.2 if sgn < 0 else 0.2), 14.0, -1.8], [1.1, 4.8, 1.1], "cyan_glow"),
            mk_box([ox_base + (1.6 if sgn < 0 else 1.5), 14.0, -1.6], [1.1, 5.6, 1.1], "gold"),
            mk_box([ox_base + (3.0 if sgn < 0 else 2.8), 14.0, -1.2], [1.1, 4.4, 1.1], "cyan_glow"),
        ]
        add_part(side_name, [px, -11.6, 0.0], arm_boxes, "body")

    # --- COSMIC MANTLE / CLOAK ---
    add_part("cloak_back", [0.0, -12.5, 3.4], [
        mk_box([-6.8, 0.0, -0.5], [13.6, 18.0, 1.4], "nebula"),
        mk_box([-5.6, 17.6, -0.4], [11.2, 6.2, 1.2], "nebula"),
        mk_box([-7.2, -0.2, -0.7], [14.4, 1.4, 1.8], "gold"),
    ], "body")
    add_part("cloak_left", [5.8, -1.0, 0.0], [
        mk_box([-0.6, 0.0, -3.2], [1.4, 14.0, 6.4], "nebula"),
        mk_box([-0.4, 13.6, -2.4], [1.1, 4.8, 4.8], "wisp"),
    ], "body")
    add_part("cloak_right", [-5.8, -1.0, 0.0], [
        mk_box([-0.8, 0.0, -3.2], [1.4, 14.0, 6.4], "nebula"),
        mk_box([-0.7, 13.6, -2.4], [1.1, 4.8, 4.8], "wisp"),
    ], "body")

    # --- LOWER SPINE & FLOATING STARLIGHT WISPS ---
    add_part("lower_spine", [0.0, 2.0, 0.0], [
        mk_box([-1.8, 0.0, -1.8], [3.6, 3.2, 3.6], "bone"),
        mk_box([-1.4, 4.0, -1.4], [2.8, 2.8, 2.8], "bone"),
        mk_box([-3.6, 7.2, -2.2], [2.2, 7.4, 2.2], "wisp"),
        mk_box([1.4, 7.2, -2.2], [2.2, 7.4, 2.2], "wisp"),
        mk_box([-1.6, 8.2, 0.4], [3.2, 7.8, 2.4], "wisp"),
    ], "body")

    geo = {"texture_size": [256, 256], "parts": parts}
    (MOD_ENT / "tzitzimitl.geo.json").write_text(json.dumps(geo, indent=2) + "\n", encoding="utf-8")
    base.save(TEX_ENT / "tzitzimitl.png")
    glow.save(TEX_ENT / "tzitzimitl_glow.png")
    return geo, base, glow


def build_boss_bar_assets() -> None:
    """Create custom Tzitzimitl boss health bar textures: wings (80x40), eclipse (28x13), astral (192x10)."""
    # 1. wings.png (80x40) — symmetrical left & right gilded eclipse-bone crests
    wings = Image.new("RGBA", (80, 40), (0, 0, 0, 0))
    wd = ImageDraw.Draw(wings)
    # Left wing (0..39)
    wd.polygon([(38, 12), (24, 6), (8, 10), (2, 18), (16, 17), (10, 26), (26, 22), (38, 26)],
               fill=rgba((18, 22, 52)), outline=rgba((242, 198, 92)), width=1)
    wd.line((34, 15, 10, 12), fill=rgba((255, 232, 146)), width=2)
    wd.line((34, 21, 14, 24), fill=rgba((128, 228, 255)), width=2)
    wd.ellipse((20, 14, 26, 20), fill=rgba((164, 244, 255)), outline=rgba((255, 224, 122)))
    # Mirror to right wing (40..79)
    left_half = wings.crop((0, 0, 40, 40))
    wings.paste(left_half.transpose(Image.Transpose.FLIP_LEFT_RIGHT), (40, 0))
    wings.save(TEX_BOSS / "wings.png")

    # 2. eclipse.png (28x13) — central eclipsed star jewel crest
    ec = Image.new("RGBA", (28, 13), (0, 0, 0, 0))
    ed = ImageDraw.Draw(ec)
    ed.polygon([(14, 0), (24, 6), (14, 12), (4, 6)], fill=rgba((20, 18, 48)), outline=rgba((255, 216, 120)))
    ed.ellipse((10, 2, 18, 10), fill=rgba((128, 228, 255)), outline=rgba((255, 236, 158)))
    ed.ellipse((12, 4, 16, 8), fill=rgba((10, 12, 32)))
    ec.save(TEX_BOSS / "eclipse.png")

    # 3. astral.png (192x10) — deep cosmic indigo -> turquoise -> eclipse gold animated sheen fill
    fill = Image.new("RGBA", (192, 10), (0, 0, 0, 0))
    fpx = fill.load()
    rng = random.Random(4409)
    for y in range(10):
        vy = abs(y - 4.5) / 4.5
        for x in range(192):
            u = x / 191.0
            c_left = (42, 68, 204)
            c_mid = (84, 216, 252)
            c_right = (255, 214, 118)
            base_c = lerp_rgb(c_left, c_mid, u * 2.0) if u < 0.5 else lerp_rgb(c_mid, c_right, (u - 0.5) * 2.0)
            wave = 0.82 + 0.18 * math.sin(x * 0.28 + y * 0.7)
            col = tuple(clamp(ch * (1.0 - 0.35 * vy) * wave) for ch in base_c)
            if y == 1:
                col = lerp_rgb(col, (255, 255, 255), 0.35)
            elif rng.random() < 0.04:
                col = (242, 252, 255)
            fpx[x, y] = rgba(col)
    fill.save(TEX_BOSS / "astral.png")


# Simple UV-textured software 3D box renderer for multi-angle preview sheets
def project_and_render(
    canvas: Image.Image,
    geo: dict[str, Any],
    tex: Image.Image,
    cx: float, cy: float,
    scale: float,
    yaw_deg: float,
    glow_only: bool = False,
) -> None:
    parts_map = {p["name"]: p for p in geo["parts"]}

    def acc_piv(p: dict[str, Any]) -> tuple[float, float, float]:
        px, py, pz = p["pivot"]
        if p.get("parent"):
            ax, ay, az = acc_piv(parts_map[p["parent"]])
            return px + ax, py + ay, pz + az
        return px, py, pz

    yaw = math.radians(yaw_deg)
    cyw, syw = math.cos(yaw), math.sin(yaw)
    pitch = math.radians(-10.0)
    cp, sp = math.cos(pitch), math.sin(pitch)

    def xform(x: float, y: float, z: float) -> tuple[float, float, float]:
        # World Y-up from model Y-down around feet (y=24)
        wy = 24.0 - y
        rx = x * cyw + z * syw
        rz = -x * syw + z * cyw
        ry = wy * cp - rz * sp
        rz2 = wy * sp + rz * cp
        return rx, ry, rz2

    quads: list[tuple[float, list[tuple[float, float]], tuple[int, int, int, int]]] = []
    tpx = tex.load()
    for p in geo["parts"]:
        ax, ay, az = acc_piv(p)
        for bx in p["boxes"]:
            ox, oy, oz = bx["origin"]
            sx, sy, sz = bx["size"]
            u, v = bx["uv"]
            dx, dy, dz = max(1, math.ceil(sx)), max(1, math.ceil(sy)), max(1, math.ceil(sz))
            # Sample representative face color from atlas
            x0, x1 = ax + ox, ax + ox + sx
            y0, y1 = ay + oy, ay + oy + sy
            z0, z1 = az + oz, az + oz + sz
            face_defs = [
                ([(x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0)], (u + dz, v + dz, dx, dy)), # front (-Z)
                ([(x1, y0, z1), (x0, y0, z1), (x0, y1, z1), (x1, y1, z1)], (u + dz * 2 + dx, v + dz, dx, dy)), # back (+Z)
                ([(x0, y0, z1), (x0, y0, z0), (x0, y1, z0), (x0, y1, z1)], (u, v + dz, dz, dy)), # right (-X)
                ([(x1, y0, z0), (x1, y0, z1), (x1, y1, z1), (x1, y1, z0)], (u + dz + dx, v + dz, dz, dy)), # left (+X)
                ([(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)], (u + dz, v, dx, dz)), # top
                ([(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], (u + dz + dx, v, dx, dz)), # bot
            ]
            for verts, (fu, fv, fw, fh) in face_defs:
                pts3 = [xform(vx, vy, vz) for vx, vy, vz in verts]
                depth = sum(pt[2] for pt in pts3) / 4.0
                # Average face texel
                r_acc = g_acc = b_acc = a_acc = cnt = 0
                for sy_i in range(0, fh, max(1, fh // 3)):
                    for sx_i in range(0, fw, max(1, fw // 3)):
                        tx, ty = min(255, fu + sx_i), min(255, fv + sy_i)
                        pr, pg, pb, pa = tpx[tx, ty]
                        if pa > 0:
                            r_acc += pr; g_acc += pg; b_acc += pb; a_acc += pa; cnt += 1
                if cnt == 0:
                    continue
                col = (r_acc // cnt, g_acc // cnt, b_acc // cnt, 255 if not glow_only else min(255, a_acc // cnt))
                pts2 = [(cx + pt[0] * scale, cy - pt[1] * scale) for pt in pts3]
                quads.append((depth, pts2, col))

    quads.sort(key=lambda item: item[0], reverse=True)
    d = ImageDraw.Draw(canvas, "RGBA")
    for _, pts2, col in quads:
        outline = None if glow_only else (max(0, col[0] - 28), max(0, col[1] - 28), max(0, col[2] - 28), 255)
        d.polygon(pts2, fill=col, outline=outline)


def render_preview(geo: dict[str, Any], base: Image.Image, glow: Image.Image) -> None:
    W, H = 1480, 760
    canvas = Image.new("RGBA", (W, H), (8, 9, 22, 255))
    d = ImageDraw.Draw(canvas)
    for gx in range(0, W, 38):
        d.line((gx, 0, gx, H), fill=(14, 18, 38))
    for gy in range(0, H, 38):
        d.line((0, gy, W, gy), fill=(14, 18, 38))

    f_title = load_font(22)
    f_sec = load_font(15)
    f_sm = load_font(12)

    d.rectangle((0, 0, W, 56), fill=(14, 14, 34))
    d.line((0, 56, W, 56), fill=(255, 216, 120), width=2)
    d.text((20, 13), "星海の洞窟ボス：ツィツィミトル（Tzitzimitl）— 3Dモデル・発光・専用HPバー・降臨フロー", font=f_title, fill=(238, 248, 255))

    views = [
        ("正面 (Front)", 0.0, False),
        ("側面 (Side)", 90.0, False),
        ("背面 (Back)", 180.0, False),
        ("発光レイヤー (Emissive)", 25.0, True),
    ]
    for i, (label, yaw, g_only) in enumerate(views):
        px0, py0, px1, py1 = 22 + i * 362, 74, 368 + i * 362, 532
        d.rounded_rectangle((px0, py0, px1, py1), radius=8, fill=(10, 12, 28), outline=(136, 232, 255) if not g_only else (255, 216, 120), width=2)
        d.text((px0 + 16, py0 + 10), label, font=f_sec, fill=(232, 246, 255))
        d.line((px0 + 24, py1 - 52, px1 - 24, py1 - 52), fill=(52, 68, 108), width=2)
        layer_img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        project_and_render(layer_img, geo, glow if g_only else base, (px0 + px1) * 0.5, py1 - 56, 6.2, yaw, glow_only=g_only)
        canvas.alpha_composite(layer_img)
        d.text((px0 + 16, py1 - 30), "身長 ≈ 3.9B / 当たり判定 1.55×3.95", font=f_sm, fill=(168, 198, 228))

    # Bottom-left: Boss Health Bar Preview
    bx0, by0, bx1, by1 = 22, 550, 740, 738
    d.rounded_rectangle((bx0, by0, bx1, by1), radius=8, fill=(12, 12, 28), outline=(255, 216, 120), width=2)
    d.text((bx0 + 18, by0 + 12), "専用ボスHPバー（solarion-boss-bars.json：solarion:tzitzimitl）", font=f_sec, fill=(255, 224, 138))
    bar_x, bar_y, bar_w = bx0 + 110, by0 + 96, 464
    d.text((bx0 + 296, by0 + 52), "ツィツィミトル", font=f_sec, fill=(232, 248, 255))
    d.rectangle((bar_x - 2, bar_y - 2, bar_x + bar_w + 2, bar_y + 12), fill=(12, 16, 40), outline=(255, 216, 120), width=2)
    fill_img = Image.open(TEX_BOSS / "astral.png").resize((bar_w, 10), Image.Resampling.NEAREST)
    canvas.alpha_composite(fill_img, (bar_x, bar_y))
    wings_img = Image.open(TEX_BOSS / "wings.png")
    lw = wings_img.crop((0, 0, 40, 40)).resize((80, 80), Image.Resampling.NEAREST)
    rw = wings_img.crop((40, 0, 80, 40)).resize((80, 80), Image.Resampling.NEAREST)
    canvas.alpha_composite(lw, (bar_x - 62, bar_y - 35))
    canvas.alpha_composite(rw, (bar_x + bar_w - 18, bar_y - 35))
    ec_img = Image.open(TEX_BOSS / "eclipse.png").resize((56, 26), Image.Resampling.NEAREST)
    canvas.alpha_composite(ec_img, (bar_x + bar_w // 2 - 28, bar_y - 10))
    d.text((bx0 + 24, by1 - 36), "仮値：HP 520 / 攻撃 20 / 魔法弾 16 / 防御 10 / 討伐XP 450", font=f_sm, fill=(196, 224, 248))

    # Bottom-right: Trigger & Summon Flow
    fx0, fy0, fx1, fy1 = 762, 550, 1458, 738
    d.rounded_rectangle((fx0, fy0, fx1, fy1), radius=8, fill=(12, 12, 28), outline=(136, 232, 255), width=2)
    d.text((fx0 + 18, fy0 + 12), "発生フロー（バイオーム生成・占有率は一切未変更）", font=f_sec, fill=(136, 232, 255))
    steps = [
        ("1. 浮遊星核を破壊", "素手 or ツルハシで破壊可能\n（strength 1.1 / ツール必須なし）", (255, 216, 120)),
        ("2. 星蝕の降臨儀式", "3.5秒（70t）の逆回転3層魔法陣\n収束粒子＋エクリプス光球＋震動", (136, 232, 255)),
        ("3. ツィツィミトル出現", "周囲の開けた空間へ降臨\n重複出現防止（半径36B）", (184, 168, 255)),
    ]
    for si, (stitle, sdesc, scol) in enumerate(steps):
        sx = fx0 + 20 + si * 224
        sy = fy0 + 50
        d.rounded_rectangle((sx, sy, sx + 202, sy + 114), radius=6, fill=(16, 18, 42), outline=scol, width=2)
        d.text((sx + 10, sy + 10), stitle, font=f_sm, fill=scol)
        for li, ln in enumerate(sdesc.split("\n")):
            d.text((sx + 10, sy + 42 + li * 22), ln, font=f_sm, fill=(226, 236, 248))
        if si < 2:
            d.text((sx + 206, sy + 44), "→", font=f_sec, fill=(238, 248, 255))

    for out in (PREV_BUILD, PREV_ART):
        canvas.save(out / "tzitzimitl_preview.png")
    print(f"Saved tzitzimitl_preview.png to {PREV_BUILD}")


def save_anim_item(name: str, frames: list[Image.Image]) -> None:
    tex_item = ASSETS / "textures/item"
    mod_item = ASSETS / "models/item"
    tex_item.mkdir(parents=True, exist_ok=True)
    mod_item.mkdir(parents=True, exist_ok=True)
    sheet = Image.new("RGBA", (32, 32 * len(frames)), (0, 0, 0, 0))
    for i, fr in enumerate(frames):
        sheet.paste(fr, (0, i * 32))
    sheet.save(tex_item / f"{name}.png")
    (tex_item / f"{name}.png.mcmeta").write_text(
        json.dumps({"animation": {"frametime": 2, "interpolate": True}}, indent=2) + "\n",
        encoding="utf-8",
    )
    (mod_item / f"{name}.json").write_text(
        json.dumps({"parent": "minecraft:item/generated", "textures": {"layer0": f"solarion:item/{name}"}}, indent=2) + "\n",
        encoding="utf-8",
    )


def build_drop_items() -> tuple[list[Image.Image], list[Image.Image]]:
    """Create animated 2D textures (32x384, 12 frames) for pseudo_neutron_star & pseudo_black_hole."""
    n = 12
    ns_frames: list[Image.Image] = []
    bh_frames: list[Image.Image] = []

    for fi in range(n):
        ph = fi * math.tau / n
        pulse = 0.5 + 0.5 * math.sin(ph)

        # --- 1. PSEUDO-NEUTRON STAR (pulsing white-cyan pulsar core, magnetic field arcs, twin polar jets) ---
        fr = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        d = ImageDraw.Draw(fr)
        cx, cy = 15.5, 15.5
        # Soft intense cyan corona
        glow = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        gp = glow.load()
        for y in range(32):
            for x in range(32):
                dist = math.hypot(x - cx, y - cy)
                if dist <= 13.0 + pulse * 1.5:
                    t = 1.0 - dist / (13.0 + pulse * 1.5)
                    col = lerp_rgb((24, 92, 224), (168, 244, 255), t ** 0.9)
                    gp[x, y] = rgba(col, (t ** 1.55) * (175 + 45 * pulse))
        fr.alpha_composite(glow)
        # Rotating dipolar magnetic field arcs
        for side in (-1.0, 1.0):
            tilt = ph + (0.0 if side > 0 else math.pi)
            pts = []
            for s in range(15):
                u = s / 14.0
                ang = u * math.pi
                rx = math.sin(ang) * 9.5 * side
                ry = -math.cos(ang) * 8.2
                # Gentle rotation around center
                rot_a = math.sin(ph) * 0.35
                px_r = cx + rx * math.cos(rot_a) - ry * math.sin(rot_a)
                py_r = cy + rx * math.sin(rot_a) + ry * math.cos(rot_a)
                pts.append((px_r, py_r))
            d.line(pts, fill=rgba((96, 220, 255), int(165 + 75 * math.sin(tilt))), width=1)
        # Twin relativistic polar jets (rotating slowly)
        jet_ang = -math.pi * 0.32 + math.sin(ph) * 0.25
        jx, jy = math.cos(jet_ang), math.sin(jet_ang)
        for sgn in (-1.0, 1.0):
            d.line((cx, cy, cx + jx * 13.5 * sgn, cy + jy * 13.5 * sgn), fill=rgba((146, 238, 255), 185), width=3)
            d.line((cx, cy, cx + jx * 14.2 * sgn, cy + jy * 14.2 * sgn), fill=rgba((255, 255, 255), 245), width=1)
        # Ultra-dense white-cyan pulsar core
        for y in range(9, 23):
            for x in range(9, 23):
                dist = math.hypot(x - cx, y - cy)
                if dist <= 5.2 + pulse * 0.35:
                    t = max(0.0, 1.0 - dist / 5.5)
                    col = lerp_rgb((92, 206, 255), (255, 255, 255), t ** 0.55)
                    fr.putpixel((x, y), rgba(col, 255))
        ns_frames.append(fr)

        # --- 2. PSEUDO-BLACK HOLE (pitch-black event horizon, crisp photon ring, swirling golden-violet accretion disk) ---
        fr2 = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        d2 = ImageDraw.Draw(fr2)
        # Outer violet-indigo gravitational lensing halo
        halo = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        hp = halo.load()
        for y in range(32):
            for x in range(32):
                dist = math.hypot(x - cx, y - cy)
                if dist <= 13.8:
                    t = 1.0 - dist / 13.8
                    col = lerp_rgb((46, 16, 98), (224, 128, 46), t ** 1.2)
                    hp[x, y] = rgba(col, (t ** 1.65) * 145)
        fr2.alpha_composite(halo)
        # Back half of swirling accretion disk
        for i in range(32):
            a = i * math.tau / 32.0 + ph
            if math.sin(a) < 0:
                rx = cx + math.cos(a) * 12.6
                ry = cy + math.sin(a) * 4.4 - math.cos(a) * 1.4
                sw = 0.5 + 0.5 * math.cos(a * 2.0 - ph)
                col = lerp_rgb((118, 42, 186), (255, 198, 86), sw)
                d2.ellipse((rx - 1.8, ry - 1.4, rx + 1.8, ry + 1.4), fill=rgba(col, 225))
        # Crisp golden-white gravitationally lensed photon ring
        d2.ellipse((cx - 6.8, cy - 6.8, cx + 6.8, cy + 6.8), outline=rgba((255, 224, 134), 245), width=2)
        d2.ellipse((cx - 6.0, cy - 6.0, cx + 6.0, cy + 6.0), outline=rgba((255, 250, 228), 255), width=1)
        # Pitch-black event horizon core
        d2.ellipse((cx - 5.2, cy - 5.2, cx + 5.2, cy + 5.2), fill=rgba((4, 3, 10), 255))
        # Front half of accretion disk
        for i in range(32):
            a = i * math.tau / 32.0 + ph
            if math.sin(a) >= 0:
                rx = cx + math.cos(a) * 12.6
                ry = cy + math.sin(a) * 4.4 - math.cos(a) * 1.4
                sw = 0.5 + 0.5 * math.cos(a * 2.0 + ph)
                col = lerp_rgb((152, 62, 224), (255, 224, 126), sw)
                d2.ellipse((rx - 2.0, ry - 1.6, rx + 2.0, ry + 1.6), fill=rgba(col, 248))
        # Tiny sparkling Hawking motes
        for k in range(3):
            a = ph + k * math.tau / 3.0
            mx = clamp(cx + math.cos(a) * 9.8, 0, 31)
            my = clamp(cy + math.sin(a) * 8.2, 0, 31)
            fr2.putpixel((mx, my), rgba((255, 244, 206), 220))
        bh_frames.append(fr2)

    save_anim_item("pseudo_neutron_star", ns_frames)
    save_anim_item("pseudo_black_hole", bh_frames)
    return ns_frames, bh_frames


def render_skills_and_drops_preview(ns_frames: list[Image.Image], bh_frames: list[Image.Image]) -> None:
    """Preview of Tzitzimitl's 4 orbiting color-coded planets, heavy-element supernova & drops."""
    W, H = 1480, 740
    canvas = Image.new("RGBA", (W, H), (8, 9, 22, 255))
    d = ImageDraw.Draw(canvas)
    for gx in range(0, W, 38):
        d.line((gx, 0, gx, H), fill=(14, 18, 38))
    for gy in range(0, H, 38):
        d.line((0, gy, W, gy), fill=(14, 18, 38))

    f_title = load_font(22)
    f_sec = load_font(16)
    f_sm = load_font(13)

    d.rectangle((0, 0, W, 56), fill=(14, 14, 34))
    d.line((0, 56, W, 56), fill=(136, 232, 255), width=2)
    d.text((20, 13), "ツィツィミトル：周回天体スキル4種・死亡時スーパーノヴァ・ドロップ素材プレビュー", font=f_title, fill=(238, 248, 255))

    # --- Top-Left: 4 Orbiting Color-Coded Planets ---
    px0, py0, px1, py1 = 24, 74, 860, 412
    d.rounded_rectangle((px0, py0, px1, py1), radius=10, fill=(10, 12, 28), outline=(136, 232, 255), width=2)
    d.text((px0 + 18, py0 + 12), "水平周回する色分け天体4種（通常は控えめな発光 → 光った天体のスキル発動）", font=f_sec, fill=(224, 244, 255))

    planets = [
        ("紅橙：範囲攻撃", "周囲7.5Bへ衝撃波＋ノックバック", (184, 72, 48), (255, 106, 50), False),
        ("翠青：結界",     "耐久75・10秒の多角形シールド",  (44, 138, 120), (90, 242, 220), True),
        ("金琥珀：強化",   "10秒間の攻撃×1.3＆移動上昇",    (180, 138, 52), (255, 226, 104), False),
        ("紫藍：星嵐弾幕", "減速付き星弾3連射",             (76, 66, 168),  (160, 142, 255), False),
    ]
    for i, (ptitle, pdesc, idle_c, flare_c, is_flare) in enumerate(planets):
        cx = px0 + 114 + i * 202
        cy = py0 + 168
        ov = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        od = ImageDraw.Draw(ov, "RGBA")
        # Horizontal subtle orbit line
        od.line((cx - 82, cy, cx + 82, cy), fill=(112, 136, 198, 70), width=1)
        if is_flare:
            # Bright skill-telegraph flare halo & cross spikes
            for rr, al in [(64, 52), (46, 95)]:
                od.ellipse((cx - rr, cy - rr, cx + rr, cy + rr), fill=rgba(flare_c, al))
            od.polygon([(cx - 72, cy), (cx, cy - 6), (cx + 72, cy), (cx, cy + 6)], fill=rgba((246, 254, 255), 220))
            od.polygon([(cx, cy - 72), (cx + 6, cy), (cx, cy + 72), (cx - 6, cy)], fill=rgba((246, 254, 255), 220))
            od.ellipse((cx - 28, cy - 28, cx + 28, cy + 28), fill=rgba(flare_c, 255))
            od.ellipse((cx - 14, cy - 14, cx + 14, cy + 14), fill=rgba((255, 255, 255), 255))
        else:
            # Subdued calm idle planet glow
            od.ellipse((cx - 32, cy - 32, cx + 32, cy + 32), fill=rgba(idle_c, 55))
            od.ellipse((cx - 20, cy - 20, cx + 20, cy + 20), fill=rgba(idle_c, 195), outline=rgba(flare_c, 130))
        canvas.alpha_composite(ov)
        d.text((cx - 62, py0 + 252), ptitle, font=f_sm, fill=rgba(flare_c))
        d.text((cx - 84, py0 + 276), pdesc[:14], font=f_sm, fill=(214, 228, 246))
        if len(pdesc) > 14:
            d.text((cx - 84, py0 + 296), pdesc[14:], font=f_sm, fill=(214, 228, 246))
        tag = "★ 発動中イメージ" if is_flare else "通常時（控えめ）"
        d.text((cx - 58, py0 + 70), tag, font=f_sm, fill=rgba((255, 244, 178) if is_flare else (162, 182, 212)))

    # --- Top-Right: Death Supernova (Heavy Elements) ---
    sx0, sy0, sx1, sy1 = 882, 74, 1456, 412
    d.rounded_rectangle((sx0, sy0, sx1, sy1), radius=10, fill=(10, 10, 26), outline=(255, 216, 120), width=2)
    d.text((sx0 + 18, sy0 + 12), "死亡時：重元素スーパーノヴァ（7秒）", font=f_sec, fill=(255, 224, 148))
    scx, scy = (sx0 + sx1) // 2, sy0 + 178
    rng = random.Random(2026)
    s_ov = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    sd = ImageDraw.Draw(s_ov, "RGBA")
    sd.ellipse((scx - 138, scy - 108, scx + 138, scy + 108), fill=(118, 206, 255, 36))
    sd.ellipse((scx - 94, scy - 78, scx + 94, scy + 78), fill=(255, 216, 120, 56))
    sd.ellipse((scx - 160, scy - 38, scx + 160, scy + 38), outline=(136, 232, 255, 195), width=4)
    sd.ellipse((scx - 126, scy - 54, scx + 126, scy + 54), outline=(255, 204, 118, 175), width=3)
    sd.ellipse((scx - 36, scy - 36, scx + 36, scy + 36), fill=(255, 252, 238, 245))
    spark_cols = [(255, 216, 120), (124, 232, 255), (242, 250, 255), (216, 136, 255)]
    for _ in range(42):
        ang = rng.uniform(0, math.tau)
        dist = rng.uniform(44, 168)
        fx, fy = scx + math.cos(ang) * dist, scy + math.sin(ang) * dist * 0.68
        sz = rng.randint(4, 10)
        sc = rng.choice(spark_cols)
        sd.polygon([(fx - sz, fy), (fx, fy - 2), (fx + sz, fy), (fx, fy + 2)], fill=rgba(sc, 235))
        sd.polygon([(fx, fy - sz), (fx + 2, fy), (fx, fy + sz), (fx - 2, fy)], fill=rgba(sc, 235))
    canvas.alpha_composite(s_ov)
    d.text((sx0 + 26, sy1 - 54), "触れたプレイヤー：HPを少しずつ回復（+2HP / 上限+8HP）", font=f_sm, fill=(168, 248, 214))
    d.text((sx0 + 26, sy1 - 30), "周囲の敵対モブ：重元素バースト18＋持続ダメージ8", font=f_sm, fill=(255, 214, 148))

    # --- Bottom Panel: Drop Items (100% / 15% / 10%) ---
    dx0, dy0, dx1, dy1 = 24, 430, 1456, 718
    d.rounded_rectangle((dx0, dy0, dx1, dy1), radius=10, fill=(12, 12, 28), outline=(255, 216, 120), width=2)
    d.text((dx0 + 20, dy0 + 14), "ドロップ報酬（data/solarion/loot_tables/entities/tzitzimitl.json）", font=f_sec, fill=(255, 224, 138))

    cards = [
        ("疑似・中性子星", "pseudo_neutron_star（新素材）", "100%", (124, 232, 255), ns_frames),
        ("疑似・ブラックホール", "pseudo_black_hole（新素材）", "15%", (255, 198, 96), bh_frames),
        ("スキルの大結晶", "large_skill_crystal（既存アイテム）", "10%", (216, 168, 255), None),
    ]
    for ci, (cname, cid, rate, ccol, frames) in enumerate(cards):
        cx0 = dx0 + 24 + ci * 470
        cy0 = dy0 + 54
        d.rounded_rectangle((cx0, cy0, cx0 + 448, cy0 + 210), radius=8, fill=(16, 18, 40), outline=ccol, width=2)
        d.text((cx0 + 16, cy0 + 12), f"{cname}  【ドロップ率 {rate}】", font=f_sec, fill=ccol)
        d.text((cx0 + 16, cy0 + 38), cid, font=f_sm, fill=(188, 206, 232))
        if frames is not None:
            for fi_idx, fi in enumerate((0, 3, 6, 9)):
                fx = cx0 + 20 + fi_idx * 102
                fy = cy0 + 74
                d.rounded_rectangle((fx - 2, fy - 2, fx + 86, fy + 86), radius=6, fill=(8, 10, 22), outline=(68, 86, 128))
                canvas.alpha_composite(frames[fi].resize((84, 84), Image.Resampling.NEAREST), (fx, fy))
                d.text((fx + 32, fy + 92), f"f{fi}", font=f_sm, fill=(176, 198, 224))
        else:
            d.rounded_rectangle((cx0 + 164, cy0 + 76, cx0 + 284, cy0 + 186), radius=8, fill=(28, 22, 52), outline=ccol, width=2)
            d.polygon([(cx0 + 224, cy0 + 90), (cx0 + 258, cy0 + 131), (cx0 + 224, cy0 + 172), (cx0 + 190, cy0 + 131)],
                      fill=rgba((186, 136, 255)), outline=rgba((246, 228, 255)), width=2)
            d.text((cx0 + 148, cy0 + 188), "既存アイテムを使用", font=f_sm, fill=(214, 198, 240))

    for out in (PREV_BUILD, PREV_ART):
        canvas.save(out / "tzitzimitl_skills_and_drops_preview.png")
    print(f"Saved tzitzimitl_skills_and_drops_preview.png to {PREV_BUILD}")


def main() -> None:
    geo, base, glow = build_tzitzimitl()
    build_boss_bar_assets()
    ns_frames, bh_frames = build_drop_items()
    render_preview(geo, base, glow)
    render_skills_and_drops_preview(ns_frames, bh_frames)
    print("Generated Tzitzimitl 3D model, boss bar, animated drop items & previews.")


if __name__ == "__main__":
    main()
