"""Generate high-resolution 512x512 Victorian Gothic attire texture & emissive glow for
夜翼礼装 (Nocturne Wing Attire), 4 detailed 32x32 2D inventory icons + item models, and a
software-rendered 3D turntable preview (Front / Side / Back / Winged-Flight Spread).
Run from Solarion root: python tools/nocturne_armor_art.py
"""
from __future__ import annotations

import json
import math
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/solarion"
ARMOR_DIR = ASSETS / "textures/models/armor"
ITEM_DIR = ASSETS / "textures/item"
MODEL_DIR = ASSETS / "models/item"
PREVIEW_DIRS = [
    ROOT / "build/weapon_previews",
    Path(r"C:/Users/hosshi/.gemini/antigravity/brain/9d24963a-da7b-4077-93d2-353cf25f61cc/weapon_previews"),
]

for p in (ARMOR_DIR, ITEM_DIR, MODEL_DIR, *PREVIEW_DIRS):
    p.mkdir(parents=True, exist_ok=True)


def clamp(v, lo=0, hi=255):
    return max(lo, min(hi, int(round(v))))


def paint_box_uv(img: Image.Image, u: int, v: int, w: int, h: int, d: int, painter):
    """Paint all 6 Minecraft integer box UV faces with a face-aware shader callback."""
    px = img.load()
    # Minecraft standard box layout:
    # top    : (u + d,         v,     w, d)
    # bottom : (u + d + w,     v,     w, d)
    # right  : (u,             v + d, d, h)
    # front  : (u + d,         v + d, w, h)
    # left   : (u + d + w,     v + d, d, h)
    # back   : (u + d + w + d, v + d, w, h)
    faces = [
        ("top", u + d, v, w, d),
        ("bottom", u + d + w, v, w, d),
        ("right", u, v + d, d, h),
        ("front", u + d, v + d, w, h),
        ("left", u + d + w, v + d, d, h),
        ("back", u + d + w + d, v + d, w, h),
    ]
    for name, fx, fy, fw, fh in faces:
        for ly in range(fh):
            for lx in range(fw):
                col = painter(name, lx, ly, fw, fh)
                if col is not None:
                    px[fx + lx, fy + ly] = col


def make_velvet(base=(24, 15, 28), hi=(42, 26, 48), brocade=(68, 20, 36), gold=(218, 174, 82), trim_bottom=False, trim_top=False, lace_bottom=False):
    def fn(face, x, y, w, h):
        # Soft diagonal Victorian damask brocade weave
        pat = ((x + y) % 6 == 0 and (x - y) % 6 == 0) or ((x % 6 == 3) and (y % 6 == 3))
        grain = ((x * 13 + y * 29) % 7) - 3
        lit = 1.0 - (y / max(1, h - 1)) * 0.25
        if face == "top":
            r, g, b = hi
        elif face == "bottom":
            r, g, b = base[0] - 8, base[1] - 6, base[2] - 8
        else:
            r = base[0] * lit + grain
            g = base[1] * lit + grain * 0.7
            b = base[2] * lit + grain * 1.1
            if pat:
                r = (r + brocade[0]) * 0.52
                g = (g + brocade[1]) * 0.52
                b = (b + brocade[2]) * 0.52
        if trim_top and face in ("front", "back", "left", "right") and y == 0:
            return (*gold, 255)
        if trim_bottom and face in ("front", "back", "left", "right") and y == h - 1:
            return (*gold, 255)
        if lace_bottom and face in ("front", "back", "left", "right") and y == h - 1 and (x % 2 == 0):
            return (242, 232, 224, 255)
        if lace_bottom and face in ("front", "back", "left", "right") and y == h - 2 and (x % 2 == 1):
            return (*gold, 255)
        return (clamp(r), clamp(g), clamp(b), 255)
    return fn


def make_crimson_silk(trim_gold=True):
    def fn(face, x, y, w, h):
        sheen = math.sin((x + y * 0.5) * 0.85) * 14
        r = 126 + sheen - (y / max(1, h)) * 28
        g = 12 + max(0, sheen * 0.3)
        b = 32 + sheen * 0.5
        if trim_gold and face in ("front", "back", "left", "right") and (y == h - 1 or x == 0 or x == w - 1):
            return (218, 174, 84, 255)
        return (clamp(r), clamp(g), clamp(b), 255)
    return fn


def make_lace(alpha=235):
    def fn(face, x, y, w, h):
        if y == h - 1 and (x % 2 == 1):
            return (0, 0, 0, 0)
        if (x + y) % 3 == 0:
            return (206, 194, 198, alpha)
        return (244, 236, 232, alpha)
    return fn


def make_solid_metal(base=(214, 172, 82), hi=(252, 224, 138), dark=(144, 102, 38)):
    def fn(face, x, y, w, h):
        if y == 0 or face == "top":
            return (*hi, 255)
        if y == h - 1 or face == "bottom":
            return (*dark, 255)
        return (*base, 255)
    return fn


def build_armor_textures():
    tex = Image.new("RGBA", (512, 512), (0, 0, 0, 0))
    glow = Image.new("RGBA", (512, 512), (0, 0, 0, 0))

    # =====================================================================
    # UV ATLAS LAYOUT (512x512 — zero overlap, matches NocturneArmorModel!)
    # Row 0 (y=0..48): HEAD (Veil headband, sculpted crimson rose, hairpins, chain, rear lace veil)
    # =====================================================================
    # Headband circlet (9, 2, 9) @ (0, 0)
    paint_box_uv(tex, 0, 0, 9, 2, 9, make_velvet((22, 12, 26), (48, 24, 48), (112, 16, 40), trim_bottom=True))
    # Mini fascinator crown trim (5, 2, 3) @ (44, 0)
    paint_box_uv(tex, 44, 0, 5, 2, 3, make_velvet((28, 12, 28), (58, 22, 44), (138, 18, 44), trim_top=True))
    # Crimson rose core & outer petals (3, 3, 2) @ (68, 0) & (5, 4, 2) @ (84, 0)
    def rose_paint(face, x, y, w, h):
        d = math.hypot(x - (w - 1) * 0.5, y - (h - 1) * 0.5)
        if d < 0.7:
            return (248, 48, 86, 255)
        if d < 1.5:
            return (188, 18, 48, 255)
        return (104, 8, 28, 255)
    paint_box_uv(tex, 68, 0, 3, 3, 2, rose_paint)
    paint_box_uv(tex, 84, 0, 5, 4, 2, rose_paint)
    paint_box_uv(glow, 68, 0, 3, 3, 2, lambda f, x, y, w, h: (120, 12, 28, 190) if f == "front" else None)
    # Gold hairpin stems (1, 6, 1) @ (104, 0)
    paint_box_uv(tex, 104, 0, 1, 6, 1, make_solid_metal())
    # Dangling chain + ruby drop (1, 5, 1) @ (116, 0) & (2, 2, 1) @ (126, 0)
    paint_box_uv(tex, 116, 0, 1, 5, 1, make_solid_metal())
    paint_box_uv(tex, 126, 0, 2, 2, 1, lambda f, x, y, w, h: (255, 42, 78, 255))
    paint_box_uv(glow, 126, 0, 2, 2, 1, lambda f, x, y, w, h: (255, 48, 86, 240))
    # Rear flowing Gothic lace veil (9, 13, 1) @ (144, 0) & upper veil drape (9, 4, 4) @ (172, 0)
    def veil_paint(face, x, y, w, h):
        if y == h - 1 and (x % 2 == 1):
            return (0, 0, 0, 0)
        if y >= h - 3:
            return (214, 174, 88, 220) if (x + y) % 2 == 0 else (92, 12, 32, 215)
        edge = (x == 0 or x == w - 1)
        if edge:
            return (206, 162, 76, 225)
        lattice = (x + y) % 3 == 0 or (x - y) % 3 == 0
        return (28, 12, 28, 200) if lattice else (12, 6, 16, 135)
    paint_box_uv(tex, 144, 0, 9, 13, 1, veil_paint)
    paint_box_uv(tex, 172, 0, 9, 4, 4, veil_paint)

    # =====================================================================
    # Row 1 (y=48..112): CHEST Frock Coat, Jabot, Ruby Brooch, High Collar, Swallowtail Cape
    # =====================================================================
    # Coat torso (9, 12, 5) @ (0, 48)
    def coat_torso_paint(face, x, y, w, h):
        base = make_velvet((20, 12, 26), (38, 24, 46), (88, 14, 34), trim_bottom=True)(face, x, y, w, h)
        if face == "front":
            # Vertical crimson silk vest strip + gold corset lacing down center
            if 3 <= x <= 5 and y <= 9:
                if x == 4 and y % 2 == 1:
                    return (226, 182, 92, 255)
                if x in (3, 5) and y == 0:
                    return (236, 198, 108, 255)
                return (116, 14, 34, 255)
            # Gold buttons flanking lapels
            if x in (2, 6) and y in (3, 5, 7):
                return (238, 194, 96, 255)
        if face == "back":
            # Center gold seam & crimson satin diamond emblem
            if x == 4 and y in (2, 3, 4, 5, 6, 7):
                return (224, 178, 86, 255)
            if abs(x - 4) + abs(y - 4) <= 1:
                return (186, 18, 48, 255)
        return base
    paint_box_uv(tex, 0, 48, 9, 12, 5, coat_torso_paint)
    # Ruffled ivory lace jabot (4, 6, 1) @ (34, 48)
    paint_box_uv(tex, 34, 48, 4, 6, 1, make_lace(255))
    # Glowing ruby brooch (2, 2, 1) @ (48, 48) & gold frame (3, 3, 1) @ (58, 48)
    paint_box_uv(tex, 48, 48, 2, 2, 1, lambda f, x, y, w, h: (255, 36, 74, 255))
    paint_box_uv(glow, 48, 48, 2, 2, 1, lambda f, x, y, w, h: (255, 42, 82, 255))
    paint_box_uv(tex, 58, 48, 3, 3, 1, make_solid_metal())
    # High Victorian stand collar back (10, 6, 1) @ (72, 48) & sides (1, 5, 5) @ (98, 48)
    def collar_paint(face, x, y, w, h):
        if face == "front":
            return make_crimson_silk(True)(face, x, y, w, h)
        return make_velvet((22, 10, 26), (48, 20, 42), (124, 16, 40), trim_top=True)(face, x, y, w, h)
    paint_box_uv(tex, 72, 48, 10, 6, 1, collar_paint)
    paint_box_uv(tex, 98, 48, 1, 5, 5, collar_paint)
    # Shoulder mantle capelet (10, 3, 6) @ (116, 48)
    paint_box_uv(tex, 116, 48, 10, 3, 6, make_velvet((26, 12, 30), (50, 22, 48), (118, 16, 42), trim_bottom=True))
    # Crimson-lined split swallowtail cloak (center 8x16x1 @ 156,48; side 4x15x1 @ 180,48)
    def cloak_paint(face, x, y, w, h):
        if face == "front":
            return make_crimson_silk(True)(face, x, y, w, h)
        base = make_velvet((18, 10, 22), (34, 18, 38), (94, 12, 32), trim_bottom=True, lace_bottom=True)(face, x, y, w, h)
        if face == "back" and (x == 0 or x == w - 1):
            return (214, 170, 82, 255)
        return base
    paint_box_uv(tex, 156, 48, 8, 16, 1, cloak_paint)
    paint_box_uv(tex, 180, 48, 4, 15, 1, cloak_paint)

    # =====================================================================
    # Row 2 (y=112..176): Sleek Tailored Sleeves, Bell Cuffs, Ivory Lace Frills
    # =====================================================================
    # Upper sleeve (5, 12, 5) @ (0, 112)
    paint_box_uv(tex, 0, 112, 5, 12, 5, make_velvet((22, 12, 28), (42, 22, 48), (82, 14, 34), trim_bottom=True))
    # Flared crimson velvet cuff (6, 4, 6) @ (24, 112)
    paint_box_uv(tex, 24, 112, 6, 4, 6, make_crimson_silk(True))
    # Ivory lace wrist frill (5, 2, 5) @ (52, 112)
    paint_box_uv(tex, 52, 112, 5, 2, 5, make_lace(255))
    # Gold shoulder brooch/epaulette trim (3, 2, 4) @ (76, 112) — sleek, NOT boxy armor!
    paint_box_uv(tex, 76, 112, 3, 2, 4, make_solid_metal())

    # =====================================================================
    # Row 3 (y=176..240): Waist Sash, Bow, Gold Chains, Bustle Side Drapes, Tailored Slacks
    # =====================================================================
    # Velvet waist sash (9, 3, 6) @ (0, 176)
    paint_box_uv(tex, 0, 176, 9, 3, 6, make_crimson_silk(True))
    # Gold buckle / rose clasp (3, 3, 1) @ (34, 176)
    paint_box_uv(tex, 34, 176, 3, 3, 1, make_solid_metal())
    paint_box_uv(glow, 34, 176, 3, 3, 1, lambda f, x, y, w, h: (230, 34, 68, 220) if (x == 1 and y == 1) else None)
    # Layered side bustle drapes (1, 10, 6) @ (48, 176)
    paint_box_uv(tex, 48, 176, 1, 10, 6, make_velvet((22, 12, 26), (42, 20, 44), (112, 14, 38), trim_bottom=True, lace_bottom=True))
    # Rear bustle bow (7, 4, 2) @ (68, 176) & trailing crimson ribbons (2, 11, 1) @ (92, 176)
    paint_box_uv(tex, 68, 176, 7, 4, 2, make_crimson_silk(True))
    paint_box_uv(tex, 92, 176, 2, 11, 1, make_crimson_silk(True))
    # Tailored dark Gothic slacks / stockings (5, 9, 5) @ (104, 176)
    def slacks_paint(face, x, y, w, h):
        base = make_velvet((18, 12, 24), (32, 20, 40), (62, 12, 28), trim_top=True)(face, x, y, w, h)
        if face == "front" and y == 5 and x in (1, 2, 3):
            return (214, 170, 82, 255)  # subtle gold garter trim
        return base
    paint_box_uv(tex, 104, 176, 5, 9, 5, slacks_paint)
    # Subtle side gold hip-chain accent (1, 8, 2) @ (128, 176)
    paint_box_uv(tex, 128, 176, 1, 8, 2, lambda f, x, y, w, h: (230, 188, 92, 255) if y % 2 == 0 else (112, 18, 40, 255))

    # =====================================================================
    # Row 4 (y=240..288): Lace-up Gothic Heeled Boots
    # =====================================================================
    # Boot shaft (5, 5, 5) @ (0, 240)
    def boot_paint(face, x, y, w, h):
        if face == "front" and x == 2 and y in (0, 2, 4):
            return (224, 182, 92, 255)  # gold corset eyelets
        return (20, 14, 24, 255) if (x + y) % 2 == 0 else (14, 10, 18, 255)
    paint_box_uv(tex, 0, 240, 5, 5, 5, boot_paint)
    # Flared crimson velvet cuff (6, 2, 6) @ (24, 240)
    paint_box_uv(tex, 24, 240, 6, 2, 6, make_crimson_silk(True))
    # Pointed vamp / toe (5, 3, 7) @ (52, 240)
    paint_box_uv(tex, 52, 240, 5, 3, 7, lambda f, x, y, w, h: (214, 170, 82, 255) if (f == "front" and y == 2) else (16, 12, 20, 255))
    # Gold ankle buckle / heel accent (1, 2, 2) @ (80, 240)
    paint_box_uv(tex, 80, 240, 1, 2, 2, make_solid_metal())

    # =====================================================================
    # Row 5 (y=288..420): Articulated Obsidian & Crimson Velvet Bat Wings!
    # =====================================================================
    # Wing bone dark obsidian-gold (2, 2, 10) @ (0, 288) & (2, 2, 13) @ (28, 288) & (1, 1, 11) @ (60, 288)
    def wing_bone_paint(face, x, y, w, h):
        if x == 0 and y == 0:
            return (218, 174, 86, 255)
        return (22, 14, 28, 255) if (x + y) % 3 else (46, 24, 48, 255)
    paint_box_uv(tex, 0, 288, 2, 2, 10, wing_bone_paint)
    paint_box_uv(tex, 28, 288, 2, 2, 13, wing_bone_paint)
    paint_box_uv(tex, 60, 288, 1, 1, 11, wing_bone_paint)
    # Wing claw spike (2, 3, 2) @ (88, 288)
    paint_box_uv(tex, 88, 288, 2, 3, 2, make_solid_metal())

    # Dual-sided bat wing bay membranes: obsidian outer face, glowing deep crimson velvet inner face!
    def wing_mem_paint(face, x, y, w, h):
        # Scalloped curved cutout along lower edge
        u = x / max(1, w - 1)
        scallop = h - 1 - int(round(math.sin(u * math.pi) * (h * 0.24)))
        if y > scallop:
            return (0, 0, 0, 0)
        if y == scallop:
            return (218, 172, 84, 255) if (x % 3 == 0) else (88, 12, 30, 255)
        if face in ("left", "right"):
            # Rich crimson velvet sheen fading toward dark obsidian border
            r = 148 - (y / max(1, h)) * 68 + 26 * math.sin(u * math.pi)
            g = 12 + (1 - y / max(1, h)) * 12
            b = 34 + (1 - y / max(1, h)) * 22
            if x == 0 or y == 0:
                return (34, 14, 30, 255)
            return (clamp(r), clamp(g), clamp(b), 245)
        return (26, 12, 28, 245)

    def wing_mem_glow(face, x, y, w, h):
        u = x / max(1, w - 1)
        scallop = h - 1 - int(round(math.sin(u * math.pi) * (h * 0.24)))
        if y > scallop or y < 2:
            return None
        # Subtle glowing crimson veins radiating across the wing web
        if abs((x * 2) - y) % 5 == 0:
            a = clamp(150 * (1.0 - y / max(1, h)) + 45)
            return (210, 24, 58, a)
        return None

    paint_box_uv(tex, 0, 320, 1, 14, 10, wing_mem_paint)    # inner bay
    paint_box_uv(glow, 0, 320, 1, 14, 10, wing_mem_glow)
    paint_box_uv(tex, 32, 320, 1, 16, 12, wing_mem_paint)   # mid bay
    paint_box_uv(glow, 32, 320, 1, 16, 12, wing_mem_glow)
    paint_box_uv(tex, 64, 320, 1, 18, 13, wing_mem_paint)   # outer bay
    paint_box_uv(glow, 64, 320, 1, 18, 13, wing_mem_glow)

    tex.save(ARMOR_DIR / "nocturne_armor_3d.png")
    glow.save(ARMOR_DIR / "nocturne_armor_3d_glow.png")
    return tex, glow


# -------------------------------------------------------------------------
# 4 High-Detail 32x32 2D Inventory Icons
# -------------------------------------------------------------------------
def draw_veil_icon() -> Image.Image:
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    # Rear dark lace veil drape
    veil = [(7, 13), (25, 13), (27, 27), (22, 24), (16, 28), (10, 24), (5, 27)]
    d.polygon(veil, fill=(28, 12, 30, 215), outline=(146, 22, 48, 235))
    for i in range(7, 25, 3):
        d.line([(i, 15), (i + (i - 16) // 4, 24)], fill=(86, 24, 48, 180))
    # Open obsidian-velvet & gold headband arch
    d.arc([6, 6, 25, 22], 190, 350, fill=(230, 184, 88, 255), width=3)
    d.arc([7, 7, 24, 21], 192, 348, fill=(38, 16, 40, 255), width=2)
    # Twin thorn gold hairpins
    d.line([(7, 10), (3, 4)], fill=(242, 200, 102, 255))
    d.line([(24, 10), (28, 4)], fill=(242, 200, 102, 255))
    # Left dangling gold-ruby chain
    d.line([(8, 14), (7, 22)], fill=(236, 192, 92, 255))
    d.rectangle([6, 22, 8, 24], fill=(255, 42, 82, 255))
    # Sculpted crimson rose ornament on right temple
    d.ellipse([18, 6, 26, 14], fill=(168, 16, 44, 255), outline=(58, 6, 18, 255))
    d.ellipse([20, 8, 24, 12], fill=(248, 48, 86, 255))
    d.point((21, 9), fill=(255, 196, 206, 255))
    return im


def draw_coat_icon() -> Image.Image:
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    # Spread obsidian-crimson bat wings behind the coat!
    lwing = [(11, 11), (4, 4), (1, 10), (3, 18), (7, 16), (10, 20)]
    rwing = [(20, 11), (27, 4), (30, 10), (28, 18), (24, 16), (21, 20)]
    d.polygon(lwing, fill=(116, 14, 38, 245), outline=(218, 174, 84, 255))
    d.polygon(rwing, fill=(116, 14, 38, 245), outline=(218, 174, 84, 255))
    d.line([(11, 11), (4, 5)], fill=(24, 12, 26, 255), width=2)
    d.line([(20, 11), (27, 5)], fill=(24, 12, 26, 255), width=2)
    # High crimson-lined Victorian stand collar
    d.polygon([(11, 5), (16, 8), (20, 5), (21, 10), (10, 10)], fill=(142, 16, 42, 255), outline=(232, 188, 92, 255))
    # Tailored Gothic frock coat body & swallowtails
    body = [(9, 10), (22, 10), (24, 22), (20, 29), (17, 23), (14, 23), (11, 29), (7, 22)]
    d.polygon(body, fill=(26, 14, 30, 255), outline=(10, 6, 14, 255))
    # Gold lapel edging
    d.line([(12, 10), (10, 21)], fill=(224, 178, 88, 255))
    d.line([(19, 10), (21, 21)], fill=(224, 178, 88, 255))
    # Ivory lace jabot & ruby brooch
    d.polygon([(14, 10), (17, 10), (16, 19), (15, 19)], fill=(244, 234, 228, 255))
    d.rectangle([15, 11, 16, 12], fill=(255, 42, 82, 255))
    return im


def draw_slacks_icon() -> Image.Image:
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    # Slim dark slacks
    d.polygon([(10, 8), (21, 8), (23, 28), (17, 28), (16, 16), (14, 28), (8, 28)],
              fill=(22, 13, 28, 255), outline=(8, 4, 12, 255))
    # Layered crimson-lined Gothic bustle side drapes
    d.polygon([(9, 9), (13, 9), (10, 24), (6, 21)], fill=(122, 14, 38, 245), outline=(218, 174, 84, 255))
    d.polygon([(22, 9), (18, 9), (21, 24), (25, 21)], fill=(122, 14, 38, 245), outline=(218, 174, 84, 255))
    # Crimson velvet waist sash & gold bow clasp
    d.rectangle([9, 5, 22, 8], fill=(156, 18, 44, 255), outline=(232, 188, 92, 255))
    d.rectangle([14, 5, 17, 8], fill=(246, 204, 106, 255))
    d.rectangle([15, 6, 16, 7], fill=(255, 46, 86, 255))
    # Gold hip chain
    d.arc([10, 8, 21, 16], 10, 170, fill=(232, 188, 92, 255))
    return im


def draw_boots_icon() -> Image.Image:
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    for ox, flip in [(2, False), (15, True)]:
        # Boot shaft
        d.rectangle([ox + 3, 9, ox + 9, 21], fill=(22, 14, 26, 255), outline=(8, 4, 12, 255))
        # Crimson velvet turned-down cuff
        d.rectangle([ox + 2, 7, ox + 10, 10], fill=(148, 16, 42, 255), outline=(232, 188, 92, 255))
        # Vamp & pointed heel silhouette
        toe = (ox + 1, 21, ox + 9, 25) if flip else (ox + 3, 21, ox + 11, 25)
        d.rectangle([toe[0], toe[1], toe[2], toe[3]], fill=(18, 12, 22, 255), outline=(8, 4, 12, 255))
        # Gold eyelets & ankle buckle
        for y in (12, 15, 18):
            d.point((ox + 6, y), fill=(232, 192, 96, 255))
        d.line([(ox + 2, 25), (ox + 10, 25)], fill=(214, 170, 82, 255))
    return im


def make_icons_and_models():
    items = {
        "nocturne_veil": draw_veil_icon(),
        "nocturne_coat": draw_coat_icon(),
        "nocturne_slacks": draw_slacks_icon(),
        "nocturne_boots": draw_boots_icon(),
    }
    for name, im in items.items():
        im.save(ITEM_DIR / f"{name}.png")
        (MODEL_DIR / f"{name}.json").write_text(
            json.dumps({
                "parent": "minecraft:item/generated",
                "textures": {"layer0": f"solarion:item/{name}"},
            }, indent=2) + "\n",
            encoding="utf-8",
        )
    return items


# -------------------------------------------------------------------------
# Software 3D Turntable Renderer for Nocturne Armor Preview
# -------------------------------------------------------------------------
def build_preview_boxes(wing_spread: float = 0.25):
    """Return list of (box_min, box_max, color_rgb, emissive) matching NocturneArmorModel silhouette."""
    velvet = (36, 20, 44)
    velvet_dark = (22, 12, 28)
    crimson = (158, 18, 44)
    crimson_glow = (255, 44, 84)
    ivory = (242, 232, 226)
    gold = (224, 178, 86)
    wing_bone = (28, 16, 32)
    boxes = []

    def add(x, y, z, w, h, d, col, em=False):
        boxes.append(((x, y, z), (x + w, y + h, z + d), col, em))

    # Head: Open lace veil headband + crimson rose + hairpins + rear lace veil
    add(-4.5, -8.8, -4.5, 9, 2, 9, velvet)
    add(-4.5, -7.2, -4.6, 9, 0.7, 9.2, gold)
    add(-2.5, -10.2, -4.7, 5, 1.8, 2.0, velvet_dark)
    add(-5.5, -11.4, -3.2, 2.4, 2.4, 1.6, crimson, True)     # right temple rose
    add(-4.8, -10.8, -3.6, 1.2, 1.2, 1.0, crimson_glow, True)
    add(4.6, -7.0, -3.2, 0.8, 4.8, 0.8, gold)                 # left gold chain
    add(4.3, -2.5, -3.3, 1.4, 1.4, 1.0, crimson_glow, True)   # ruby drop
    add(-4.5, -8.5, 4.0, 9, 13, 0.9, (52, 22, 46))            # rear lace veil

    # Body: Tailored Gothic frock coat + ivory lace jabot + ruby brooch + high crimson collar
    add(-4.5, 0, -2.5, 9, 12, 5, velvet)
    add(-1.9, 0.4, -3.3, 3.8, 6.2, 0.9, ivory)                # jabot
    add(-1.0, 1.2, -3.9, 2.0, 2.0, 0.8, crimson_glow, True)   # brooch
    add(-5.0, -0.6, -2.9, 10, 2.6, 5.8, velvet_dark)          # mantle
    add(-5.0, -5.6, 2.1, 10, 5.6, 1.0, crimson)               # high collar back
    add(-5.2, -4.6, -2.0, 1.0, 4.6, 4.8, crimson)             # high collar R
    add(4.2, -4.6, -2.0, 1.0, 4.6, 4.8, crimson)              # high collar L
    add(-4.2, 1.0, 2.6, 8.4, 16.0, 0.9, velvet_dark)          # swallowtail center
    add(-7.6, 2.0, 2.8, 3.6, 15.0, 0.8, crimson)              # left tail flare
    add(4.0, 2.0, 2.8, 3.6, 15.0, 0.8, crimson)               # right tail flare

    # Sleeves + flared crimson velvet bell cuffs + ivory frills (NO chunky pauldrons!)
    for s in (-1, 1):
        ax = -8.5 if s < 0 else 4.5
        add(ax, -0.2, -2.4, 4.2, 11.2, 4.8, velvet)
        add(ax - 0.5, 6.6, -2.8, 5.2, 3.0, 5.6, crimson)
        add(ax - 0.2, 9.4, -2.5, 4.6, 1.4, 5.0, ivory)

    # Legs: Waist sash, bow, gold hip chains, bustle side drapes, tailored slacks
    add(-4.6, 10.0, -3.0, 9.2, 2.6, 6.0, crimson)
    add(-1.4, 9.8, -3.4, 2.8, 2.8, 0.8, gold)
    add(-3.4, 11.0, 2.8, 6.8, 3.6, 1.4, crimson)              # back bustle bow
    for s in (-1, 1):
        add(s * 4.8 - (0.6 if s < 0 else 0.4), 11.4, -2.8, 1.0, 9.5, 5.6, crimson)  # side drapes
        lx = -4.2 if s < 0 else 0.2
        add(lx, 12.0, -2.3, 4.0, 8.2, 4.6, velvet_dark)       # slacks
        # Lace-up Gothic heeled boots + crimson velvet cuff
        add(lx - 0.3, 19.2, -2.6, 4.6, 1.6, 5.2, crimson)
        add(lx, 20.6, -2.4, 4.0, 4.0, 4.8, (20, 14, 24))
        add(lx, 22.8, -3.8, 4.0, 1.8, 6.4, (16, 10, 20))
        add(lx - 0.1, 24.1, -3.9, 4.2, 0.6, 6.6, gold)

    # Articulated Bat Wings (spread scales horizontally cleanly!)
    span = 7.0 + wing_spread * 16.0
    lift = -3.0 - wing_spread * 6.5
    for s in (-1, 1):
        # Upper wing arm
        for i in range(6):
            t = i / 5.0
            wx = s * (2.6 + t * span * 0.50)
            wy = 1.6 + t * lift
            wz = 3.2 + t * (2.2 - wing_spread * 1.4)
            add(wx - 0.8, wy - 0.8, wz - 0.6, 1.6, 1.6, 1.2, wing_bone)
            add(wx - 0.9, wy + 0.4, wz - 0.3, 1.8, 8.0 + t * 5.0, 0.6, crimson)
        # Outer wing tip fingers & crimson velvet membranes
        for i in range(6):
            t = i / 5.0
            wx = s * (2.6 + span * 0.50 + t * span * 0.50)
            wy = 1.6 + lift + t * (2.8 - wing_spread * 3.2)
            wz = 3.2 + (2.2 - wing_spread * 1.4) + t * 1.2
            add(wx - 0.7, wy - 0.7, wz - 0.5, 1.4, 1.4, 1.0, wing_bone)
            h_mem = 12.0 * (1.0 - t * 0.65)
            add(wx - 0.8, wy + 0.4, wz - 0.2, 1.7, h_mem, 0.5, crimson if i < 4 else velvet_dark)
        add(s * (2.6 + span * 0.50) - 0.8, 1.6 + lift - 2.2, 4.2, 1.6, 2.2, 1.2, gold)  # wing claw

    return boxes


def render_turntable_panel(draw: ImageDraw.ImageDraw, cx: int, cy: int, scale: float, yaw_deg: float, pitch_deg: float, wing_spread: float):
    yaw = math.radians(yaw_deg)
    pitch = math.radians(pitch_deg)
    cyw, syw = math.cos(yaw), math.sin(yaw)
    cp, sp = math.cos(pitch), math.sin(pitch)
    light = np.array([-0.4, -0.6, -0.7])
    light = light / np.linalg.norm(light)

    boxes = build_preview_boxes(wing_spread)
    quads = []

    def proj(v):
        x, y, z = v[0], v[1] - 7.5, v[2]
        x1 = x * cyw + z * syw
        z1 = -x * syw + z * cyw
        y2 = y * cp - z1 * sp
        z2 = y * sp + z1 * cp
        return (cx + x1 * scale, cy + y2 * scale, z2)

    for (x0, y0, z0), (x1, y1, z1), col, em in boxes:
        verts = [
            (x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0),
            (x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1),
        ]
        faces = [
            ((0, 1, 2, 3), np.array([0, 0, -1])),
            ((5, 4, 7, 6), np.array([0, 0, 1])),
            ((4, 0, 3, 7), np.array([-1, 0, 0])),
            ((1, 5, 6, 2), np.array([1, 0, 0])),
            ((4, 5, 1, 0), np.array([0, -1, 0])),
            ((3, 2, 6, 7), np.array([0, 1, 0])),
        ]
        for idxs, n in faces:
            p = [proj(verts[i]) for i in idxs]
            avg_z = sum(q[2] for q in p) / 4.0
            nx = n[0] * cyw + n[2] * syw
            nz = -n[0] * syw + n[2] * cyw
            ny = n[1] * cp - nz * sp
            nz2 = n[1] * sp + nz * cp
            shade = 1.0 if em else (0.52 + 0.56 * max(0.0, float(np.dot(np.array([nx, ny, nz2]), light))))
            c = (clamp(col[0] * shade), clamp(col[1] * shade), clamp(col[2] * shade), 255)
            quads.append((avg_z, [(q[0], q[1]) for q in p], c))

    quads.sort(key=lambda t: t[0], reverse=True)
    for _, pts, c in quads:
        draw.polygon(pts, fill=c, outline=(14, 8, 18, 110))


def load_font(size):
    for p in (r"C:\Windows\Fonts\meiryob.ttc", r"C:\Windows\Fonts\msgothic.ttc", r"C:\Windows\Fonts\arialbd.ttf"):
        if Path(p).exists():
            return ImageFont.truetype(p, size)
    return ImageFont.load_default()


def make_preview(icons):
    W, H = 1320, 760
    canvas = Image.new("RGBA", (W, H), (14, 9, 20, 255))
    d = ImageDraw.Draw(canvas)
    title_f = load_font(22)
    sec_f = load_font(15)
    lbl_f = load_font(12)

    d.text((28, 18), "夜翼礼装 (Nocturne Wing Attire) — Evolved Gothic 3D Attire & Winged Flight Preview",
           fill=(255, 218, 166), font=title_f)
    d.text((28, 48), "常闇装備上位進化 (豪華な翼＋常闇＋ノスフェラトゥの宝珠＋α)  |  512x512 UV  |  防具感ゼロのゴシック礼装  |  耐久無限",
           fill=(196, 178, 208), font=lbl_f)

    # Top row: 4 turntable panels
    panels = [
        ("正面 (Front)", 0, 8, 0.22),
        ("側面 (Side)", 72, 8, 0.22),
        ("背面 (Back)", 180, 10, 0.26),
        ("飛行時・翼展開 (Flight)", 152, 12, 1.0),
    ]
    for i, (label, yaw, pitch, spread) in enumerate(panels):
        x0 = 28 + i * 318
        d.rounded_rectangle([x0, 84, x0 + 306, 470], radius=10, fill=(22, 14, 30, 255), outline=(138, 36, 62, 255), width=2)
        sc = 5.4 if i == 3 else 8.8
        render_turntable_panel(d, x0 + 153, 286, sc, yaw, pitch, spread)
        d.text((x0 + 153, 442), label, fill=(255, 216, 208), font=sec_f, anchor="mt")

    # Bottom row: 4 zoomed 2D inventory icons
    d.rounded_rectangle([28, 490, 1292, 736], radius=10, fill=(22, 14, 30, 255), outline=(138, 36, 62, 255), width=2)
    d.text((48, 502), "2D Inventory Icons (32x32 -> x4.5 Zoom) & Evolved Stats vs 常闇装備", fill=(255, 204, 216), font=sec_f)
    meta = [
        ("nocturne_veil", "夜翼のヴェール (頭)", "防御5 / MP回復2.5倍 / 弱体・暗闇・盲目・衰弱浄化"),
        ("nocturne_coat", "夜翼のコート (胴・翼付き)", "防御11 / HP+10 / 混沌耐性40% / 一定低速飛行"),
        ("nocturne_slacks", "夜翼のドレープパンツ (脚)", "防御9 / KB耐性50% / 遠距離耐性35%"),
        ("nocturne_boots", "夜翼のヒールブーツ (足)", "防御5 / 移動速度+24% / 落下軽減65%"),
    ]
    for i, (key, title, desc) in enumerate(meta):
        bx = 48 + i * 310
        d.rounded_rectangle([bx, 536, bx + 294, 718], radius=8, fill=(32, 20, 40, 255), outline=(108, 38, 58, 255), width=2)
        ix, iy = bx + 16, 558
        for cy in range(0, 112, 14):
            for cx in range(0, 112, 14):
                c = (44, 30, 52, 255) if ((cx // 14 + cy // 14) % 2 == 0) else (28, 18, 36, 255)
                d.rectangle([ix + cx, iy + cy, ix + cx + 13, iy + cy + 13], fill=c)
        canvas.alpha_composite(icons[key].resize((112, 112), Image.Resampling.NEAREST), (ix, iy))
        d.text((bx + 140, 566), title, fill=(255, 224, 212), font=lbl_f)
        d.multiline_text((bx + 140, 594), desc.replace(" / ", "\n"), fill=(202, 188, 216), font=lbl_f, spacing=6)

    out = canvas.convert("RGB")
    for p in PREVIEW_DIRS:
        out.save(p / "nocturne_armor_preview.png")
    print("Saved nocturne_armor_preview.png")


if __name__ == "__main__":
    build_armor_textures()
    icons = make_icons_and_models()
    make_preview(icons)
