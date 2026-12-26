"""Generate Cataclysm-grade 3D model, animated textures, and 2D icons for Queen Elisabeth's rewards:
  - demon_lord_spear (魔王の槍 / Demon Lord's Spear) — faithful to Elisabeth's Red Devil spear
  - luxurious_wings  (豪華な翼 / Luxurious Wings)
  - elisabeth_heart  (エリザベートの心臓 / Elisabeth's Heart — animated pulsing ornate jewel)

Also validates bounds [-16,32], legal angles, UVs, .mcmeta, and renders studio previews:
  - demon_lord_spear_angles.png
  - demon_lord_spear_contexts.png
  - elisabeth_drops_preview.png
"""
from __future__ import annotations

import json
import math
import random
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

import sys
sys.path.insert(0, str(Path(__file__).resolve().parent))
import render_castle_weapons_preview as rprev

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/solarion"
TEX_ITEM = ASSETS / "textures/item"
MODELS_ITEM = ASSETS / "models/item"
OUT_DIRS = [
    ROOT / "build/weapon_previews",
    Path(r"C:/Users/hosshi/.gemini/antigravity/brain/9d24963a-da7b-4077-93d2-353cf25f61cc/weapon_previews"),
]
for d in (TEX_ITEM, MODELS_ITEM, *OUT_DIRS):
    d.mkdir(parents=True, exist_ok=True)


def clamp(v: float, lo: int = 0, hi: int = 255) -> int:
    return max(lo, min(hi, int(round(v))))


def rgba(h: str, a: int = 255):
    return (int(h[1:3], 16), int(h[3:5], 16), int(h[5:7], 16), a)


def mix(c1, c2, t: float):
    t = max(0.0, min(1.0, t))
    return tuple(clamp(c1[i] * (1 - t) + c2[i] * t) for i in range(4))


def tint(c, d: int):
    return (clamp(c[0] + d), clamp(c[1] + d), clamp(c[2] + d), c[3])


def _tile_metal(px, tx, ty, base, hi, sh, seed, rivets=False, ridge=False):
    rng = random.Random(seed)
    for y in range(16):
        for x in range(16):
            t = (y / 15.0) * 0.42
            c = mix(hi, sh, t)
            if ridge and x in (7, 8):
                c = mix(c, hi, 0.55)
            if x == 0 or y == 0:
                c = mix(c, hi, 0.55)
            elif x == 15 or y == 15:
                c = mix(c, sh, 0.65)
            else:
                c = mix(base, c, 0.65)
            px[tx + x, ty + y] = tint(c, rng.randint(-6, 6))
    if rivets:
        for rx, ry in ((2, 2), (13, 2), (2, 13), (13, 13)):
            px[tx + rx, ty + ry] = hi
            px[tx + rx + (1 if rx == 2 else -1), ty + ry] = sh


def _tile_wrap(px, tx, ty, base, hi, sh, gold, seed):
    rng = random.Random(seed)
    for y in range(16):
        for x in range(16):
            diag = (x + y) % 4
            c = hi if diag == 0 else (sh if diag == 3 else base)
            if y in (0, 15):
                c = gold
            px[tx + x, ty + y] = tint(c, rng.randint(-5, 5))


def _tile_shaft(px, tx, ty, seed):
    rng = random.Random(seed)
    dark = rgba("#140812")
    mid = rgba("#2A1020")
    hi = rgba("#4E2036")
    gold = rgba("#D4A146")
    for y in range(16):
        for x in range(16):
            band = (x * 2 + y) % 6
            c = hi if band == 0 else (dark if band in (2, 4) else mid)
            if y in (0, 7, 15) and x in (3, 4, 11, 12):
                c = gold
            px[tx + x, ty + y] = tint(c, rng.randint(-5, 5))


def _tile_blade(px, tx, ty, seed):
    rng = random.Random(seed)
    edge = rgba("#FF5A78")
    mid = rgba("#A80E2E")
    deep = rgba("#380614")
    spec = rgba("#FFE4EA")
    for y in range(16):
        for x in range(16):
            d = abs(x - 7.5) / 7.5
            c = mix(deep, mid, d * 0.9)
            if d > 0.78:
                c = mix(edge, spec, (d - 0.78) / 0.22 * 0.55)
            elif d < 0.20:
                c = mix(mid, spec, 0.28)
            px[tx + x, ty + y] = tint(c, rng.randint(-5, 5))


def _tile32_damascus(px, tx, ty, seed):
    """Smooth brushed obsidian-plum Damascus steel (ZERO corner dots, ZERO harsh border)."""
    rng = random.Random(seed)
    c0 = rgba("#120912")
    c1 = rgba("#261224")
    c2 = rgba("#421E36")
    hi = rgba("#683250")
    for y in range(32):
        for x in range(32):
            # Subtle flowing Damascus wave ripples + satin vertical sheen
            swirl = math.sin(y * 0.24 + math.sin(x * 0.30) * 1.45)
            sheen = 0.5 + 0.5 * math.cos((x - 12.0) / 14.0 * math.pi)
            t = 0.5 + 0.5 * swirl
            c = mix(c0, c1, t)
            if t > 0.72:
                c = mix(c, c2, (t - 0.72) / 0.28)
            c = mix(c, hi, sheen * 0.24)
            px[tx + x, ty + y] = tint(c, rng.randint(-3, 3))


def _tile32_crimson_silk(px, tx, ty, seed):
    """Royal crimson leather/silk diagonal wrap with fine gold seam threads (no corner dots)."""
    rng = random.Random(seed)
    deep = rgba("#3A0414")
    mid = rgba("#7E0C2A")
    hi = rgba("#C81E46")
    sheen = rgba("#EA4A6E")
    gold = rgba("#E8BD68")
    for y in range(32):
        for x in range(32):
            # Smooth overlapping diagonal cord contour
            pos = ((x + y * 1.15) % 8.0) / 8.0
            ridge = math.sin(pos * math.pi)
            c = mix(deep, mid, ridge)
            if ridge > 0.65:
                c = mix(c, hi, (ridge - 0.65) / 0.35 * 0.85)
            if ridge > 0.90:
                c = mix(c, sheen, 0.45)
            if pos < 0.08:
                c = mix(c, gold, 0.65)
            px[tx + x, ty + y] = tint(c, rng.randint(-2, 2))


def _tile32_royal_gold(px, tx, ty, seed):
    """Artisan burnished champagne-to-bronze royal gold with subtle filigree sheen — ZERO corner dots!"""
    rng = random.Random(seed)
    bronze = rgba("#7A4C16")
    mid = rgba("#CA9436")
    bright = rgba("#F6CD70")
    spec = rgba("#FFF3CA")
    for y in range(32):
        for x in range(32):
            # Smooth cylindrical metallic reflection across surface
            u = x / 31.0
            v = y / 31.0
            band = 0.5 + 0.5 * math.cos((u * 1.6 + v * 0.45 - 0.55) * math.pi)
            grain = math.sin(x * 0.5 + y * 0.2) * 0.04
            t = max(0.0, min(1.0, band + grain))
            if t < 0.45:
                c = mix(bronze, mid, t / 0.45)
            elif t < 0.85:
                c = mix(mid, bright, (t - 0.45) / 0.40)
            else:
                c = mix(bright, spec, (t - 0.85) / 0.15)
            # Delicate brushed horizontal hairline finish (no dots, no dark box frame!)
            if y % 6 == 0:
                c = mix(c, bright, 0.16)
            px[tx + x, ty + y] = tint(c, rng.randint(-2, 2))


def _tile32_obsidian_satin(px, tx, ty, seed):
    """Satin violet-obsidian forged plate with silky beveled specular highlight — ZERO corner dots!"""
    rng = random.Random(seed)
    dark = rgba("#110A14")
    mid = rgba("#26182C")
    hi = rgba("#543A60")
    edge = rgba("#765684")
    for y in range(32):
        for x in range(32):
            u = x / 31.0
            v = y / 31.0
            grad = max(0.0, min(1.0, 1.0 - abs(u * 0.7 + v * 0.3 - 0.36) * 1.75))
            c = mix(dark, mid, grad * 0.85)
            if grad > 0.62:
                c = mix(c, hi, (grad - 0.62) / 0.38 * 0.75)
            if grad > 0.88:
                c = mix(c, edge, (grad - 0.88) / 0.12 * 0.60)
            px[tx + x, ty + y] = tint(c, rng.randint(-2, 2))


def _tile32_lance_crimson(px, tx, ty, seed):
    """Forged crimson-obsidian lance steel: dark fuller transitioning smoothly to vivid scarlet edge."""
    rng = random.Random(seed)
    core = rgba("#2E0512")
    mid = rgba("#A20D30")
    edge = rgba("#F4365E")
    spec = rgba("#FFD8E2")
    for y in range(32):
        for x in range(32):
            d = abs(x - 15.5) / 15.5
            sheen = 0.5 + 0.5 * math.sin(y * 0.25)
            c = mix(core, mid, min(1.0, d * 1.15))
            if d > 0.68:
                c = mix(c, edge, (d - 0.68) / 0.32)
            if d > 0.88:
                c = mix(c, spec, (d - 0.88) / 0.12 * (0.65 + 0.35 * sheen))
            elif d < 0.18:
                c = mix(c, edge, 0.25 * sheen)
            px[tx + x, ty + y] = tint(c, rng.randint(-2, 2))


def _tile32_rose_silver(px, tx, ty, seed):
    """Honed pearlescent rose-silver razor bevel sheen."""
    rng = random.Random(seed)
    sh = rgba("#88223C")
    mid = rgba("#DA7A94")
    hi = rgba("#FCE4EC")
    spec = rgba("#FFFFFF")
    for y in range(32):
        for x in range(32):
            u = abs(x - 15.5) / 15.5
            s = 0.5 + 0.5 * math.cos((y / 31.0 - 0.35) * math.pi * 1.4)
            t = max(0.0, min(1.0, u * 0.65 + s * 0.45))
            c = mix(sh, mid, min(1.0, t * 1.3))
            if t > 0.65:
                c = mix(c, hi, (t - 0.65) / 0.35)
            if t > 0.90:
                c = mix(c, spec, (t - 0.90) / 0.10 * 0.8)
            px[tx + x, ty + y] = tint(c, rng.randint(-2, 2))


def _tile32_carmine_enamel(px, tx, ty, seed):
    """Deep carmine lacquered Gothic horn enamel with warm crimson-gold gloss."""
    rng = random.Random(seed)
    dark = rgba("#300412")
    mid = rgba("#8E0E2E")
    hi = rgba("#E22854")
    gold = rgba("#F8CC78")
    for y in range(32):
        for x in range(32):
            u = y / 31.0
            glint = math.exp(-((x / 31.0 - 0.35) ** 2) / 0.08)
            c = mix(dark, mid, 1.0 - u * 0.65)
            c = mix(c, hi, glint * 0.65)
            if u < 0.18:
                c = mix(c, gold, (0.18 - u) / 0.18 * 0.45)
            px[tx + x, ty + y] = tint(c, rng.randint(-2, 2))


def build_demon_lord_spear():
    # 1. Next-rank seamless 128x128 RGBA atlas (4x4 grid of 32x32 tiles, ZERO corner dots!)
    atlas = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    px = atlas.load()
    _tile32_damascus(px, 0, 0, 201)         # tile 0: brushed Damascus obsidian shaft
    _tile32_crimson_silk(px, 32, 0, 202)    # tile 1: royal crimson silk wrap
    _tile32_royal_gold(px, 64, 0, 203)      # tile 2: burnished royal gold (NO rivets/dots)
    _tile32_obsidian_satin(px, 96, 0, 204)  # tile 3: satin obsidian plate (NO rivets/dots)
    _tile32_lance_crimson(px, 0, 32, 205)   # tile 4: forged crimson-obsidian lance steel
    _tile32_rose_silver(px, 32, 32, 206)    # tile 5: honed rose-silver razor bevel
    _tile32_carmine_enamel(px, 64, 32, 207) # tile 6: carmine lacquered horn enamel
    _tile32_royal_gold(px, 96, 32, 208)     # tile 7: warm gold trim
    atlas.save(TEX_ITEM / "demon_lord_spear.png")

    # 2. Animated 64x512 emissive FX strip (8 frames, 2x2 grid of 32x32 tiles per frame)
    frames = 8
    fx = Image.new("RGBA", (64, 64 * frames), (0, 0, 0, 0))
    fpx = fx.load()
    for f in range(frames):
        ph = f / frames * math.tau
        fy = f * 64
        pulse = 0.5 + 0.5 * math.sin(ph)
        # FX tile 0 (0,0): luminous multi-faceted pulsing ruby core gem
        for y in range(32):
            for x in range(32):
                d = math.hypot((x - 15.5) / 15.5, (y - 15.5) / 15.5)
                facet = 0.14 * math.cos(math.atan2(y - 15.5, x - 15.5) * 4.0)
                c = mix(rgba("#FF1C46"), rgba("#FFF0F4"), max(0.0, 1.0 - d * (1.28 - 0.34 * pulse) + facet))
                if d > 0.72:
                    c = mix(c, rgba("#66061E"), min(1.0, (d - 0.72) / 0.36))
                fpx[x, fy + y] = c
        # FX tile 1 (32,0): silky flowing crimson-gold energy vein plasma
        for y in range(32):
            for x in range(32):
                w = 0.5 + 0.5 * math.sin(y * 0.28 - ph + x * 0.16)
                center = 1.0 - abs(x - 15.5) / 15.5
                c = mix(rgba("#B80A2E"), rgba("#FFD47E"), w * 0.65)
                c = mix(c, rgba("#FFF4F7"), max(0.0, (center - 0.45) * 1.8 * (0.45 + 0.55 * w)))
                fpx[32 + x, fy + y] = c
        # FX tile 2 (0,32): razor-bright scarlet-to-white lance edge aura
        for y in range(32):
            for x in range(32):
                v = 0.5 + 0.5 * math.sin(y * 0.42 - ph)
                d = 1.0 - abs(x - 15.5) / 15.5
                c = mix(rgba("#A80A2C"), rgba("#FF4C72"), max(0.0, d))
                c = mix(c, rgba("#FFF2F6"), max(0.0, (d - 0.50) * 2.0 * (0.45 + 0.55 * v)))
                fpx[x, fy + 32 + y] = c
    fx.save(TEX_ITEM / "demon_lord_spear_fx.png")
    Path(str(TEX_ITEM / "demon_lord_spear_fx.png") + ".mcmeta").write_text(
        json.dumps({"animation": {"frametime": 3, "interpolate": True}}, indent=2) + "\n", encoding="utf-8")

    # Safe interior UVs avoiding any tile seam bleed
    def uv_main(idx):
        tx, ty = (idx % 4) * 4.0, (idx // 4) * 4.0
        return [tx + 0.25, ty + 0.25, tx + 3.75, ty + 3.75]

    def uv_fx(idx):
        tx, ty = (idx % 2) * 8.0, (idx // 2) * 8.0
        return [tx + 0.4, ty + 0.4, tx + 7.6, ty + 7.6]

    def box(name, lo, hi, tex, uv, rot=None, glow=0):
        faces = {d: {"texture": f"#{tex}", "uv": uv} for d in ("north", "south", "east", "west", "up", "down")}
        el = {"name": name, "from": lo, "to": hi, "faces": faces}
        if rot:
            el["rotation"] = rot
        if glow > 0:
            el["forge_data"] = {"block_light": glow}
        return el

    # Sleek, slender, lethal Gothic War Spear inside legal [-16, 32] bounds: y = -15.0 .. +32.0
    # Narrow needle-like spearhead (14.5 units tall!) + clean curved devil horns + streamlined shaft
    els = [
        # Lower counter-weight obsidian-gold pommel & needle butt-spike (-15.0 .. -9.2)
        box("pommel_spike", [7.72, -15.0, 7.72], [8.28, -11.6, 8.28], "main", uv_main(5)),
        box("pommel_cap", [7.15, -11.8, 7.15], [8.85, -10.1, 8.85], "main", uv_main(2)),
        box("pommel_gem", [7.38, -11.4, 6.90], [8.62, -10.4, 9.10], "fx", uv_fx(0), glow=15),
        box("pommel_collar", [6.95, -10.2, 6.95], [9.05, -9.3, 9.05], "main", uv_main(3)),

        # Slender Damascus obsidian shaft (-9.3 .. +14.8) with silk grip & sleek gold rings
        box("shaft_lower", [7.38, -9.3, 7.38], [8.62, 1.4, 8.62], "main", uv_main(0)),
        box("band_low", [7.08, -3.4, 7.08], [8.92, -2.55, 8.92], "main", uv_main(2)),
        box("grip_wrap", [7.18, 1.4, 7.18], [8.82, 8.4, 8.82], "main", uv_main(1)),
        box("band_grip_bot", [6.96, 1.05, 6.96], [9.04, 1.85, 9.04], "main", uv_main(2)),
        box("band_grip_top", [6.96, 8.05, 6.96], [9.04, 8.85, 9.04], "main", uv_main(2)),
        box("shaft_upper", [7.36, 8.85, 7.36], [8.64, 14.8, 8.64], "main", uv_main(0)),
        box("energy_vein_f", [7.72, -8.4, 7.26], [8.28, 14.6, 8.74], "fx", uv_fx(1), glow=12),
        box("energy_vein_s", [7.26, 9.2, 7.72], [8.74, 14.6, 8.28], "fx", uv_fx(1), glow=12),

        # Streamlined Gothic socket housing & faceted glowing ruby heart core (14.4 .. 18.2)
        box("socket_base", [6.80, 14.3, 6.80], [9.20, 15.5, 9.20], "main", uv_main(3)),
        box("socket_gold", [6.50, 15.2, 6.90], [9.50, 16.9, 9.10], "main", uv_main(2)),
        box("socket_frame", [6.88, 15.8, 6.55], [9.12, 18.1, 9.45], "main", uv_main(3)),
        box("ruby_core", [7.18, 16.0, 6.38], [8.82, 17.9, 9.62], "fx", uv_fx(0), glow=15),
        box("ruby_core_dia", [7.02, 16.15, 7.02], [8.98, 17.75, 8.98], "fx", uv_fx(0),
            rot={"origin": [8.0, 16.95, 8.0], "axis": "z", "angle": 45}, glow=15),

        # Sleek sculpted Devil-Horn crossguard wings hugging the lance base gracefully (x = 3.9 .. 12.1)
        box("horn_l_base", [5.35, 15.75, 7.38], [7.25, 16.95, 8.62], "main", uv_main(2)),
        box("horn_l_curve", [4.15, 16.10, 7.46], [5.85, 17.25, 8.54], "main", uv_main(2),
            rot={"origin": [5.75, 16.45, 8.0], "axis": "z", "angle": -22.5}),
        box("horn_l_rise", [3.95, 16.80, 7.56], [4.95, 19.35, 8.44], "main", uv_main(6)),
        box("horn_l_tip", [4.18, 18.90, 7.68], [4.82, 21.10, 8.32], "fx", uv_fx(2),
            rot={"origin": [4.50, 19.10, 8.0], "axis": "z", "angle": -22.5}, glow=14),

        box("horn_r_base", [8.75, 15.75, 7.38], [10.65, 16.95, 8.62], "main", uv_main(2)),
        box("horn_r_curve", [10.15, 16.10, 7.46], [11.85, 17.25, 8.54], "main", uv_main(2),
            rot={"origin": [10.25, 16.45, 8.0], "axis": "z", "angle": 22.5}),
        box("horn_r_rise", [11.05, 16.80, 7.56], [12.05, 19.35, 8.44], "main", uv_main(6)),
        box("horn_r_tip", [11.18, 18.90, 7.68], [11.82, 21.10, 8.32], "fx", uv_fx(2),
            rot={"origin": [11.50, 19.10, 8.0], "axis": "z", "angle": 22.5}, glow=14),

        # Slender front/back gilded spearhead cheek fins
        box("guard_crest_f", [7.30, 15.4, 6.20], [8.70, 16.6, 6.80], "main", uv_main(2)),
        box("guard_crest_b", [7.30, 15.4, 9.20], [8.70, 16.6, 9.80], "main", uv_main(2)),

        # Slender elongated piercing crimson-crystal lance blade (17.8 .. 32.0, full 14.2 units!)
        # 1) Narrow diamond leaf-base (17.8 .. 21.4)
        box("blade_base_spine", [7.05, 17.8, 7.48], [8.95, 21.4, 8.52], "main", uv_main(4)),
        box("blade_base_wing_l", [6.20, 18.3, 7.68], [7.22, 20.9, 8.32], "fx", uv_fx(2),
            rot={"origin": [7.15, 19.6, 8.0], "axis": "z", "angle": -22.5}, glow=14),
        box("blade_base_wing_r", [8.78, 18.3, 7.68], [9.80, 20.9, 8.32], "fx", uv_fx(2),
            rot={"origin": [8.85, 19.6, 8.0], "axis": "z", "angle": 22.5}, glow=14),

        # 2) Sleek tapered mid-lance (21.0 .. 25.8)
        box("blade_mid_core", [7.28, 21.0, 7.56], [8.72, 25.8, 8.44], "main", uv_main(4)),
        box("blade_mid_edge_l", [6.80, 21.1, 7.72], [7.42, 25.2, 8.28], "main", uv_main(5)),
        box("blade_mid_edge_r", [8.58, 21.1, 7.72], [9.20, 25.2, 8.28], "main", uv_main(5)),
        box("blade_mid_glow", [7.72, 18.6, 7.42], [8.28, 28.8, 8.58], "fx", uv_fx(1), glow=15),

        # 3) Long razor-thin piercing needle point (25.4 .. 32.0) — unmistakable spear silhouette!
        box("tip_taper_1", [7.44, 25.4, 7.64], [8.56, 28.0, 8.36], "main", uv_main(5)),
        box("tip_taper_2", [7.60, 27.6, 7.72], [8.40, 29.9, 8.28], "fx", uv_fx(2), glow=15),
        box("tip_needle", [7.76, 29.5, 7.80], [8.24, 31.3, 8.20], "fx", uv_fx(0), glow=15),
        box("tip_point", [7.86, 31.0, 7.86], [8.14, 32.0, 8.14], "fx", uv_fx(0), glow=15),
        box("tip_ridge", [7.78, 21.8, 7.36], [8.22, 29.6, 8.64], "main", uv_main(5)),
    ]

    model = {
        "textures": {
            "main": "solarion:item/demon_lord_spear",
            "fx": "solarion:item/demon_lord_spear_fx",
            "particle": "solarion:item/demon_lord_spear",
        },
        "elements": els,
        "display": {
            "thirdperson_righthand": {
                "rotation": [0, 90, 0],
                "translation": [0, 2.5, 2.0],
                "scale": [0.78, 0.78, 0.78],
            },
            "thirdperson_lefthand": {
                "rotation": [0, -90, 0],
                "translation": [0, 2.5, 2.0],
                "scale": [0.78, 0.78, 0.78],
            },
            "firstperson_righthand": {
                "rotation": [-12, 86, 6],
                "translation": [1.8, 2.0, 0.5],
                "scale": [0.62, 0.62, 0.62],
            },
            "firstperson_lefthand": {
                "rotation": [-12, -86, -6],
                "translation": [-1.8, 2.0, 0.5],
                "scale": [0.62, 0.62, 0.62],
            },
            "gui": {
                "rotation": [0, 0, -45],
                "translation": [0.2, -0.2, 0],
                "scale": [0.36, 0.36, 0.36],
            },
            "ground": {
                "rotation": [0, 0, 45],
                "translation": [0, 4.5, 0],
                "scale": [0.44, 0.44, 0.44],
            },
            "fixed": {
                "rotation": [0, 0, 0],
                "translation": [0, 0, 0],
                "scale": [0.62, 0.62, 0.62],
            },
        },
    }
    (MODELS_ITEM / "demon_lord_spear.json").write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8")


def build_luxurious_wings():
    """32x32 ornate obsidian-and-crimson Gothic bat wings with gold articulated bones & ruby brooch."""
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)

    OBS_OUT = (16, 4, 12, 255)
    CRIM_DK = (96, 8, 28, 255)
    CRIM_MID = (188, 18, 48, 255)
    CRIM_HI = (248, 62, 92, 255)
    GOLD_DK = (122, 78, 22, 255)
    GOLD_MID = (212, 158, 56, 255)
    GOLD_HI = (255, 228, 134, 255)
    RUBY_HI = (255, 198, 212, 255)

    wing_l = Image.new("RGBA", (16, 32), (0, 0, 0, 0))
    wl = ImageDraw.Draw(wing_l)
    for y in range(4, 28):
        for x in range(1, 16):
            dx = 15 - x
            dy = 15 - y
            ang = math.atan2(dy, dx)
            dist = math.hypot(dx, dy * 1.1)
            upper = 16.5 * math.exp(-((ang - 0.56) ** 2) / 0.24)
            mid = 13.5 * math.exp(-((ang - 0.04) ** 2) / 0.16)
            low = 10.5 * math.exp(-((ang + 0.52) ** 2) / 0.22)
            scallop = 1.0 - 0.25 * max(0.0, math.sin((ang + 0.3) * 8.5)) if ang < 0.2 else 1.0
            env = max(upper, mid, low) * scallop
            if 1.0 <= dist <= env:
                u = dist / max(1.0, env)
                bone = abs(ang - 0.52) < 0.11 or abs(ang - 0.06) < 0.09 or abs(ang + 0.36) < 0.08
                if u > 0.87:
                    c = OBS_OUT
                elif bone:
                    c = GOLD_HI if (u < 0.65 and y < 14) else GOLD_MID
                else:
                    t = max(0.0, min(1.0, 1.0 - abs(u - 0.5) * 1.7))
                    c = mix(CRIM_DK, CRIM_HI, t * 0.78)
                wing_l.putpixel((x, y), c)
    # Sharp golden wing-thumb claw
    wl.line([(7, 9), (5, 6)], fill=GOLD_HI)
    wing_l.putpixel((5, 6), RUBY_HI)

    img.paste(wing_l, (0, 0))
    img.paste(wing_l.transpose(Image.FLIP_LEFT_RIGHT), (16, 0))

    # Central sculpted gold & ruby heart clasp uniting the pair
    d.polygon([(16, 12), (20, 16), (16, 20), (12, 16)], fill=GOLD_MID, outline=OBS_OUT)
    d.polygon([(16, 13), (18, 16), (16, 18), (14, 16)], fill=CRIM_HI)
    d.point((15, 15), fill=RUBY_HI)
    d.line([(13, 15), (15, 13)], fill=GOLD_HI)
    d.line([(16, 21), (16, 22)], fill=GOLD_MID)
    d.point((16, 23), fill=GOLD_HI)

    img.save(TEX_ITEM / "luxurious_wings.png")
    (MODELS_ITEM / "luxurious_wings.json").write_text(json.dumps({
        "parent": "item/generated",
        "textures": {"layer0": "solarion:item/luxurious_wings"}
    }, indent=2) + "\n", encoding="utf-8")


def build_elisabeth_heart():
    """32x256 8-frame animated ornate crimson heart-shaped jewel cradled in gold Gothic filigree."""
    frames = 8
    strip = Image.new("RGBA", (32, 32 * frames), (0, 0, 0, 0))

    OBS_OUT = (22, 4, 14, 255)
    GOLD_DK = (128, 82, 24, 255)
    GOLD_MID = (214, 158, 56, 255)
    GOLD_HI = (255, 230, 138, 255)

    for f in range(frames):
        ph = f / frames * math.tau
        beat = 0.5 + 0.5 * math.sin(ph) ** 2
        frame = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        d = ImageDraw.Draw(frame)

        # Crisp hand-crafted Gothic heart-shaped ruby gemstone silhouette (unmistakable V-cleft & point!)
        heart_rows = {
            8:  (9, 13, 18, 22),   # Two crisp upper lobe peaks
            9:  (7, 14, 17, 24),
            10: (6, 25),           # Dramatic upper V-cleft filled at y=10
            11: (5, 26),
            12: (5, 26),
            13: (5, 26),
            14: (5, 26),
            15: (6, 25),
            16: (6, 25),
            17: (7, 24),
            18: (8, 23),
            19: (9, 22),
            20: (10, 21),
            21: (11, 20),
            22: (12, 19),
            23: (13, 18),
            24: (14, 17),
            25: (15, 16),
        }
        pts = {}
        for y, spans in heart_rows.items():
            ranges = [(spans[0], spans[1]), (spans[2], spans[3])] if len(spans) == 4 else [(spans[0], spans[1])]
            for x0, x1 in ranges:
                for x in range(x0, x1 + 1):
                    # Distance-ish highlight: glowing ruby core, deep faceted crimson edges, pulsing beat
                    dx = (x - 15.5) / 10.5
                    dy = (y - 14.5) / 10.5
                    dist = math.hypot(dx, dy)
                    is_edge = (x == x0 or x == x1 or y == 25)
                    if is_edge:
                        col = (78, 4, 22, 255)
                    else:
                        core = max(0.0, min(1.0, 1.0 - dist * 0.95 + beat * 0.35))
                        col = mix((142, 8, 36, 255), (255, 58, 96, 255), core)
                        # Faceted diamond cut bevel lines
                        if abs(x - 15.5) < 1.2 and 12 <= y <= 22:
                            col = mix(col, (255, 168, 192, 255), 0.35 + beat * 0.35)
                        # Glossy upper-left heart lobe specular highlights
                        if (x, y) in ((9, 10), (10, 10), (9, 11), (10, 11), (8, 12), (9, 12)):
                            col = mix(col, (255, 240, 244, 255), 0.85)
                        elif (x, y) in ((20, 10), (21, 11)):
                            col = mix(col, (255, 206, 218, 255), 0.65)
                    pts[(x, y)] = col
        # Dark obsidian outline cleanly hugging the heart shape
        for (x, y) in list(pts.keys()):
            for ox, oy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                nb = (x + ox, y + oy)
                if nb not in pts and 0 <= nb[0] < 32 and 0 <= nb[1] < 32:
                    frame.putpixel(nb, OBS_OUT)
        for (x, y), col in pts.items():
            frame.putpixel((x, y), col)

        # Tiny ornate burnished gold crown jewel nestled neatly above the V-cleft
        d.polygon([(13, 9), (14, 4), (16, 6), (18, 4), (19, 9)], fill=GOLD_MID, outline=OBS_OUT)
        d.point((14, 5), fill=GOLD_HI)
        d.point((18, 5), fill=GOLD_HI)
        d.point((16, 7), fill=(255, 198, 212, 255))

        # Sculpted gold cradle filigree wrapping the lower heart curve
        for side in (-1, 1):
            pts_arm = [(15 + side * 2, 26), (15 + side * 7, 22), (15 + side * 11, 16), (15 + side * 11, 11)]
            for i in range(len(pts_arm) - 1):
                d.line([pts_arm[i], pts_arm[i + 1]], fill=OBS_OUT, width=3)
            for i in range(len(pts_arm) - 1):
                d.line([pts_arm[i], pts_arm[i + 1]], fill=GOLD_HI if i == 2 else GOLD_MID, width=1)
        # Bottom gold teardrop pendant
        d.polygon([(14, 26), (18, 26), (16, 30)], fill=GOLD_MID, outline=OBS_OUT)
        d.point((16, 27), fill=GOLD_HI)
        # Heartbeat radiant glint sparkle in Frame 3-5
        if beat > 0.60:
            d.line([(13, 14), (19, 14)], fill=(255, 236, 240, 230))
            d.line([(16, 11), (16, 17)], fill=(255, 236, 240, 230))
        d.point((15, 26), fill=GOLD_DK)

        strip.paste(frame, (0, f * 32))

    strip.save(TEX_ITEM / "elisabeth_heart.png")
    Path(str(TEX_ITEM / "elisabeth_heart.png") + ".mcmeta").write_text(
        json.dumps({"animation": {"frametime": 4, "interpolate": True}}, indent=2) + "\n", encoding="utf-8")
    (MODELS_ITEM / "elisabeth_heart.json").write_text(json.dumps({
        "parent": "item/generated",
        "textures": {"layer0": "solarion:item/elisabeth_heart"}
    }, indent=2) + "\n", encoding="utf-8")


def _load_font(size: int):
    for p in (r"C:\Windows\Fonts\meiryob.ttc", r"C:\Windows\Fonts\msgothic.ttc", r"C:\Windows\Fonts\arialbd.ttf"):
        if Path(p).exists():
            return ImageFont.truetype(p, size)
    return ImageFont.load_default()


def render_drops_preview():
    W, H = 980, 440
    img = Image.new("RGBA", (W, H), (14, 10, 20, 255))
    d = ImageDraw.Draw(img)
    title_f = _load_font(20)
    sec_f = _load_font(15)
    lbl_f = _load_font(12)

    d.text((26, 18), "Queen Elisabeth — Boss Reward Drop Materials Preview", fill=(255, 218, 166), font=title_f)
    d.text((26, 46), "Drops: 大結晶1-2(100%) / 豪華な翼1(100%) / 魔王の槍1(100%) / エリザベートの心臓1(30%) / エメラルド24-40(100%)",
           fill=(206, 188, 212), font=lbl_f)

    wings = Image.open(TEX_ITEM / "luxurious_wings.png").convert("RGBA")
    heart_strip = Image.open(TEX_ITEM / "elisabeth_heart.png").convert("RGBA")
    heart_f0 = heart_strip.crop((0, 0, 32, 32))
    heart_f4 = heart_strip.crop((0, 4 * 32, 32, 5 * 32))

    cards = [
        (26, 84, 448, 330, "豪華な翼 (luxurious_wings)", wings, None, "100% ドロップ ×1 (素材・32×32)"),
        (506, 84, 448, 330, "エリザベートの心臓 (elisabeth_heart)", heart_f0, heart_f4, "30% ドロップ ×1 (素材・32×256 アニメ8F)"),
    ]
    for x, y, w, h, title, icon, icon2, desc in cards:
        d.rounded_rectangle([x, y, x + w, y + h], radius=10, fill=(24, 14, 30), outline=(124, 52, 76), width=2)
        d.text((x + 16, y + 12), title, fill=(255, 204, 214), font=sec_f)
        if icon2 is None:
            big = icon.resize((192, 192), Image.NEAREST)
            img.alpha_composite(big, (x + 28, y + 54))
            mid = icon.resize((64, 64), Image.NEAREST)
            img.alpha_composite(mid, (x + 260, y + 90))
            sm = icon.resize((32, 32), Image.NEAREST)
            img.alpha_composite(sm, (x + 356, y + 106))
            d.text((x + 258, y + 168), "64px", fill=(188, 174, 198), font=lbl_f)
            d.text((x + 354, y + 168), "32px", fill=(188, 174, 198), font=lbl_f)
        else:
            b1 = icon.resize((148, 148), Image.NEAREST)
            b2 = icon2.resize((148, 148), Image.NEAREST)
            img.alpha_composite(b1, (x + 22, y + 66))
            img.alpha_composite(b2, (x + 188, y + 66))
            d.text((x + 62, y + 222), "Frame 0", fill=(198, 182, 206), font=lbl_f)
            d.text((x + 226, y + 222), "Frame 4 (脈動)", fill=(255, 168, 184), font=lbl_f)
            img.alpha_composite(icon.resize((32, 32), Image.NEAREST), (x + 368, y + 116))
            d.text((x + 364, y + 158), "32px", fill=(188, 174, 198), font=lbl_f)
        d.text((x + 18, y + 292), desc, fill=(224, 212, 232), font=lbl_f)

    for out_dir in OUT_DIRS:
        img.save(out_dir / "elisabeth_drops_preview.png")
    print("Saved elisabeth_drops_preview.png")


def render_spear_previews():
    rprev.render_weapon("demon_lord_spear", "魔王の槍 / Demon Lord's Spear (demon_lord_spear)")


if __name__ == "__main__":
    build_demon_lord_spear()
    build_luxurious_wings()
    build_elisabeth_heart()
    render_drops_preview()
    render_spear_previews()
