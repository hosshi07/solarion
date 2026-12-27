#!/usr/bin/env python3
"""Generate gothic Ashen Wood textures, UV-mapped chest atlases, and 3D preview sheet."""
from __future__ import annotations

import math
import os
import random
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
TEX_BLOCK = ROOT / "src/main/resources/assets/solarion/textures/block"
TEX_ITEM = ROOT / "src/main/resources/assets/solarion/textures/item"
TEX_CHEST = ROOT / "src/main/resources/assets/solarion/textures/entity/chest"
PREV_BUILD = ROOT / "build/weapon_previews"
PREV_ART = Path(r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc\weapon_previews")

for d in (TEX_BLOCK, TEX_ITEM, TEX_CHEST, PREV_BUILD, PREV_ART):
    d.mkdir(parents=True, exist_ok=True)

# Gothic Ashen Wood & Wrought-Iron Palette
ASH_DEEP = (38, 40, 46, 255)
ASH_DARK = (54, 57, 64, 255)
ASH_MID = (74, 78, 86, 255)
ASH_LIGHT = (98, 102, 112, 255)
ASH_PALE = (126, 130, 140, 255)

STRIP_DARK = (86, 88, 96, 255)
STRIP_MID = (108, 110, 119, 255)
STRIP_LIGHT = (130, 133, 143, 255)
STRIP_PALE = (152, 155, 165, 255)

IRON_DEEP = (18, 19, 24, 255)
IRON_DARK = (30, 32, 40, 255)
IRON_MID = (48, 52, 62, 255)
IRON_HI = (78, 84, 98, 255)
IRON_SPEC = (118, 126, 144, 255)

GOLD_DARK = (118, 88, 34, 255)
GOLD_MID = (176, 136, 56, 255)
GOLD_HI = (224, 186, 94, 255)

RUBY_DEEP = (92, 10, 26, 255)
RUBY_MID = (168, 20, 46, 255)
RUBY_BRIGHT = (232, 46, 76, 255)
RUBY_SPEC = (255, 168, 186, 255)


def clamp(v: float, lo: float = 0.0, hi: float = 255.0) -> int:
    return int(max(lo, min(hi, round(v))))


def blend(c, factor: float):
    return (clamp(c[0] * factor), clamp(c[1] * factor), clamp(c[2] * factor), c[3])


def make_stripped_log():
    rng = random.Random(401)
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for x in range(16):
        grain = math.sin(x * 1.1) * 0.5 + math.cos(x * 2.3) * 0.3
        for y in range(16):
            wave = math.sin((y + x * 0.3) * 0.9) * 0.25
            n = (rng.random() - 0.5) * 0.2 + grain * 0.25 + wave * 0.15
            if n < -0.22:
                c = STRIP_DARK
            elif n < 0.06:
                c = STRIP_MID
            elif n < 0.26:
                c = STRIP_LIGHT
            else:
                c = STRIP_PALE
            # Subtle vertical fiber groove
            if x in (4, 10, 14) and (y + x) % 5 != 0:
                c = blend(c, 0.88)
            px[x, y] = c
    img.save(TEX_BLOCK / "stripped_ashen_log.png")

    top = Image.new("RGBA", (16, 16))
    tpx = top.load()
    for y in range(16):
        for x in range(16):
            edge = x in (0, 15) or y in (0, 15)
            d = max(abs(x - 7.5), abs(y - 7.5))
            if edge:
                c = ASH_MID if (x + y) % 3 != 0 else ASH_DARK
            else:
                ring = int(d * 1.15) % 2
                base = STRIP_LIGHT if ring == 0 else STRIP_MID
                if d < 1.8:
                    base = STRIP_DARK
                c = blend(base, 0.92 + rng.random() * 0.14)
            tpx[x, y] = c
    top.save(TEX_BLOCK / "stripped_ashen_log_top.png")


def paint_wood_panel(draw: ImageDraw.ImageDraw, x0: int, y0: int, x1: int, y1: int,
                     seed: int = 1, vertical: bool = False):
    rng = random.Random(seed)
    w = max(1, x1 - x0)
    h = max(1, y1 - y0)
    for dy in range(h):
        for dx in range(w):
            # Recessed bevel border
            edge = min(dx, dy, w - 1 - dx, h - 1 - dy)
            g_pos = dx if vertical else dy
            p_pos = dy if vertical else dx
            seam = (g_pos % 6 == 0)
            grain = math.sin(p_pos * 0.5 + g_pos * 1.4 + seed) * 0.12 + (rng.random() - 0.5) * 0.12
            if edge == 0:
                c = ASH_DEEP
            elif seam:
                c = blend(ASH_DEEP, 1.05)
            elif edge == 1:
                c = ASH_LIGHT if (dx == 1 or dy == 1) else ASH_DARK
            else:
                f = 1.0 + grain
                c = blend(ASH_MID, f)
            draw.point((x0 + dx, y0 + dy), fill=c)


def paint_iron_band(draw: ImageDraw.ImageDraw, x0: int, y0: int, x1: int, y1: int, rivets: bool = True):
    w = max(1, x1 - x0)
    h = max(1, y1 - y0)
    for dy in range(h):
        for dx in range(w):
            edge = min(dx, dy, w - 1 - dx, h - 1 - dy)
            if edge == 0:
                c = IRON_DEEP
            elif dy == 1 or dx == 1:
                c = IRON_HI
            else:
                c = IRON_DARK if (dx + dy) % 3 == 0 else IRON_MID
            draw.point((x0 + dx, y0 + dy), fill=c)
    if rivets and w >= 3 and h >= 3:
        for rx in (x0 + 1, x1 - 2):
            for ry in (y0 + 1, y1 - 2):
                draw.point((rx, ry), fill=IRON_SPEC)


def make_door_textures():
    # Top half: 32x32 gothic lancet-arch window grille with wrought-iron bars & transparent cutouts
    top = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(top)
    paint_wood_panel(d, 0, 0, 32, 32, seed=701, vertical=True)
    # Lancet arched cutout opening
    for y in range(4, 29):
        if y < 12:
            t = (y - 4) / 8.0
            hw = int(2 + t * 8.0)
        else:
            hw = 10
        for x in range(16 - hw, 16 + hw):
            top.putpixel((x, y), (0, 0, 0, 0))
    # Iron arch border around opening
    for y in range(3, 30):
        if y < 12:
            t = max(0.0, (y - 3) / 9.0)
            hw = int(2 + t * 8.0)
            for dx in (16 - hw - 1, 16 - hw, 16 + hw, 16 + hw + 1):
                if 0 <= dx < 32:
                    d.point((dx, y), fill=IRON_DARK if abs(dx - 16) > hw else IRON_HI)
        else:
            d.point((5, y), fill=IRON_DARK)
            d.point((6, y), fill=IRON_HI)
            d.point((25, y), fill=IRON_HI)
            d.point((26, y), fill=IRON_DARK)
    # Wrought-iron gothic vertical spears + crossbars + diamond mullion
    for x in (15, 16):
        d.line((x, 4, x, 28), fill=IRON_MID if x == 15 else IRON_HI)
    for x in (10, 21):
        d.line((x, 9, x, 28), fill=IRON_DARK)
    d.line((6, 17, 25, 17), fill=IRON_MID)
    d.line((6, 18, 25, 18), fill=IRON_DEEP)
    d.line((6, 24, 25, 24), fill=IRON_DARK)
    # Diamond rose tracery in upper lancet
    pts = [(16, 12), (20, 17), (16, 22), (12, 17)]
    d.polygon(pts, outline=GOLD_MID)
    d.point((16, 17), fill=RUBY_BRIGHT)
    d.point((15, 17), fill=RUBY_MID)
    d.point((17, 17), fill=RUBY_MID)
    d.point((16, 16), fill=RUBY_SPEC)
    d.point((16, 18), fill=RUBY_DEEP)
    # Outer wrought-iron frame & corner brackets
    paint_iron_band(d, 0, 0, 32, 3, rivets=True)
    paint_iron_band(d, 0, 0, 3, 32, rivets=False)
    paint_iron_band(d, 29, 0, 32, 32, rivets=False)
    paint_iron_band(d, 0, 29, 32, 32, rivets=True)
    # Upper hinge strap on left
    paint_iron_band(d, 0, 6, 9, 10, rivets=True)
    top.save(TEX_BLOCK / "ashen_door_top.png")

    # Bottom half: 32x32 carved gothic recessed cathedral panel + iron straps + handle
    bot = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    db = ImageDraw.Draw(bot)
    paint_wood_panel(db, 0, 0, 32, 32, seed=702, vertical=True)
    # Inner carved gothic diamond recessed framing
    db.rectangle((5, 4, 26, 27), outline=IRON_DEEP)
    db.rectangle((6, 5, 25, 26), outline=ASH_PALE)
    db.rectangle((7, 6, 24, 25), fill=ASH_DEEP)
    paint_wood_panel(db, 8, 7, 24, 25, seed=703, vertical=True)
    # Gothic pointed diamond boss
    db.polygon([(16, 9), (21, 16), (16, 23), (11, 16)], outline=IRON_HI, fill=IRON_DARK)
    db.polygon([(16, 11), (19, 16), (16, 21), (13, 16)], outline=GOLD_MID, fill=ASH_DARK)
    db.rectangle((15, 15, 16, 16), fill=RUBY_MID)
    # Outer wrought-iron borders & heavy hinges
    paint_iron_band(db, 0, 0, 32, 3, rivets=True)
    paint_iron_band(db, 0, 0, 3, 32, rivets=False)
    paint_iron_band(db, 29, 0, 32, 32, rivets=False)
    paint_iron_band(db, 0, 28, 32, 32, rivets=True)
    paint_iron_band(db, 0, 19, 11, 23, rivets=True)
    # Ornate ring handle plate (right side)
    paint_iron_band(db, 23, 3, 28, 10, rivets=False)
    db.ellipse((24, 5, 27, 9), outline=GOLD_HI)
    bot.save(TEX_BLOCK / "ashen_door_bottom.png")

    # 32x32 item icon (full miniature gothic door)
    icon = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    t_small = top.resize((16, 16), Image.Resampling.NEAREST)
    b_small = bot.resize((16, 16), Image.Resampling.NEAREST)
    icon.alpha_composite(t_small, (8, 0))
    icon.alpha_composite(b_small, (8, 16))
    # Crisp gothic silhouette outline
    idraw = ImageDraw.Draw(icon)
    idraw.rectangle((7, 0, 24, 31), outline=IRON_DEEP)
    idraw.point((7, 0), fill=(0, 0, 0, 0))
    idraw.point((24, 0), fill=(0, 0, 0, 0))
    # Subtle brass crest highlight on arch
    idraw.point((15, 8), fill=RUBY_BRIGHT)
    idraw.point((16, 8), fill=RUBY_SPEC)
    icon.save(TEX_ITEM / "ashen_door.png")


def make_trapdoor_texture():
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    paint_wood_panel(d, 0, 0, 32, 32, seed=710, vertical=False)
    # 4 gothic cutout panes
    for px0, py0 in ((6, 6), (18, 6), (6, 18), (18, 18)):
        d.rectangle((px0, py0, px0 + 7, py0 + 7), fill=(0, 0, 0, 0), outline=IRON_DARK)
        # Diagonal iron filigree bar
        d.line((px0 + 1, py0 + 3, px0 + 6, py0 + 3), fill=IRON_MID)
        d.line((px0 + 3, py0 + 1, px0 + 3, py0 + 6), fill=IRON_HI)
    # Central iron cross-bar & outer iron trim
    paint_iron_band(d, 0, 0, 32, 4, rivets=True)
    paint_iron_band(d, 0, 28, 32, 32, rivets=True)
    paint_iron_band(d, 0, 0, 4, 32, rivets=False)
    paint_iron_band(d, 28, 0, 32, 32, rivets=False)
    paint_iron_band(d, 14, 0, 18, 32, rivets=False)
    paint_iron_band(d, 0, 14, 32, 18, rivets=False)
    d.rectangle((14, 14, 17, 17), fill=GOLD_MID, outline=IRON_DEEP)
    d.rectangle((15, 15, 16, 16), fill=RUBY_BRIGHT)
    img.save(TEX_BLOCK / "ashen_trapdoor.png")


def make_fence_detail_texture():
    """32x32 atlas: left half ash timber, top-right wrought iron, bottom-right brass/spear metal."""
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # (0..16, 0..32): rich carved ash wood grain
    paint_wood_panel(d, 0, 0, 16, 32, seed=720, vertical=True)
    # (16..32, 0..16): dark wrought iron with rivets & sheen
    paint_iron_band(d, 16, 0, 32, 16, rivets=True)
    d.line((18, 4, 29, 4), fill=IRON_HI)
    d.line((18, 11, 29, 11), fill=IRON_SPEC)
    # (16..32, 16..32): brushed pewter/gold-accented finial metal
    for y in range(16, 32):
        for x in range(16, 32):
            e = min(x - 16, y - 16, 31 - x, 31 - y)
            if e == 0:
                c = IRON_DEEP
            elif e == 1:
                c = IRON_SPEC
            elif x + y < 44:
                c = IRON_HI
            elif (x + y) % 5 == 0:
                c = GOLD_MID
            else:
                c = IRON_MID
            d.point((x, y), fill=c)
    img.save(TEX_BLOCK / "ashen_fence_detail.png")


def paint_box_net(draw: ImageDraw.ImageDraw, u: int, v: int, w: int, h: int, d_len: int,
                  painter, top_painter=None):
    w_i, h_i, d_i = max(1, int(round(w))), max(1, int(round(h))), max(1, int(round(d_len)))
    tp = top_painter if top_painter else painter
    # Minecraft box UV net:
    # Top/Bottom faces: [u+d, v, u+d+w, v+d] and [u+d+w, v, u+d+2w, v+d]
    tp(draw, u + d_i, v, u + d_i + w_i, v + d_i)
    tp(draw, u + d_i + w_i, v, u + d_i + 2 * w_i, v + d_i)
    # 4 vertical sides: [u, v+d, u+2d+2w, v+d+h]
    painter(draw, u, v + d_i, u + d_i, v + d_i + h_i)
    painter(draw, u + d_i, v + d_i, u + d_i + w_i, v + d_i + h_i)
    painter(draw, u + d_i + w_i, v + d_i, u + 2 * d_i + w_i, v + d_i + h_i)
    painter(draw, u + 2 * d_i + w_i, v + d_i, u + 2 * d_i + 2 * w_i, v + d_i + h_i)


def make_iron_face(dr, x0, y0, x1, y1):
    paint_iron_band(dr, x0, y0, x1, y1, rivets=(x1 - x0 >= 4 and y1 - y0 >= 4))


def make_ruby_face(dr, x0, y0, x1, y1):
    w, h = max(1, x1 - x0), max(1, y1 - y0)
    for dy in range(h):
        for dx in range(w):
            e = min(dx, dy, w - 1 - dx, h - 1 - dy)
            if e == 0:
                c = RUBY_DEEP
            elif dx == 0 or dy == 0 or (dx == 1 and dy == 1):
                c = RUBY_SPEC
            else:
                c = RUBY_BRIGHT if (dx + dy) < (w + h) // 2 else RUBY_MID
            dr.point((x0 + dx, y0 + dy), fill=c)


def make_gold_iron_face(dr, x0, y0, x1, y1):
    paint_iron_band(dr, x0, y0, x1, y1, rivets=False)
    if x1 - x0 >= 3 and y1 - y0 >= 3:
        dr.rectangle((x0 + 1, y0 + 1, x1 - 2, y1 - 2), outline=GOLD_MID)
        dr.point((x0 + 1, y0 + 1), fill=GOLD_HI)


def make_wood_gothic_face(dr, x0, y0, x1, y1):
    paint_wood_panel(dr, x0, y0, x1, y1, seed=x0 * 7 + y0 * 13 + 31, vertical=True)
    if x1 - x0 >= 10 and y1 - y0 >= 6:
        # Subtle recessed gothic border + brass corner studs
        dr.rectangle((x0 + 2, y0 + 2, x1 - 3, y1 - 3), outline=IRON_DARK)
        dr.point((x0 + 2, y0 + 2), fill=GOLD_MID)
        dr.point((x1 - 3, y0 + 2), fill=GOLD_MID)
        dr.point((x0 + 2, y1 - 3), fill=GOLD_MID)
        dr.point((x1 - 3, y1 - 3), fill=GOLD_MID)


def make_chest_textures():
    # Single chest (128x128) matching AshenWoodClient.buildSingleRig()
    single = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    ds = ImageDraw.Draw(single)
    paint_box_net(ds, 0, 0, 14, 9, 14, make_wood_gothic_face, lambda dr, a, b, c, e: paint_wood_panel(dr, a, b, c, e, seed=801))
    paint_box_net(ds, 0, 26, 15, 1, 15, make_iron_face)
    paint_box_net(ds, 58, 0, 14, 3, 14, make_wood_gothic_face, lambda dr, a, b, c, e: paint_wood_panel(dr, a, b, c, e, seed=802))
    paint_box_net(ds, 58, 20, 15, 1, 15, make_iron_face)
    paint_box_net(ds, 58, 38, 11, 2, 11, make_wood_gothic_face, lambda dr, a, b, c, e: paint_wood_panel(dr, a, b, c, e, seed=803))
    paint_box_net(ds, 0, 56, 3, 1, 3, make_iron_face)
    paint_box_net(ds, 20, 56, 2, 9, 2, make_iron_face)
    paint_box_net(ds, 32, 56, 4, 4, 1, make_gold_iron_face)
    paint_box_net(ds, 0, 68, 10, 1, 4, make_gold_iron_face)
    paint_box_net(ds, 44, 68, 1, 5, 15, make_iron_face)
    paint_box_net(ds, 0, 82, 1, 2, 1, make_gold_iron_face)
    paint_box_net(ds, 14, 82, 3, 4, 1, make_gold_iron_face)
    paint_box_net(ds, 30, 82, 2, 2, 1, make_ruby_face)
    single.save(TEX_CHEST / "ashen_single.png")

    # Double chest (256x128) matching AshenWoodClient.buildDoubleRig()
    dbl = Image.new("RGBA", (256, 128), (0, 0, 0, 0))
    dd = ImageDraw.Draw(dbl)
    paint_box_net(dd, 0, 0, 30, 9, 14, make_wood_gothic_face, lambda dr, a, b, c, e: paint_wood_panel(dr, a, b, c, e, seed=901))
    paint_box_net(dd, 0, 26, 31, 1, 15, make_iron_face)
    paint_box_net(dd, 94, 0, 30, 3, 14, make_wood_gothic_face, lambda dr, a, b, c, e: paint_wood_panel(dr, a, b, c, e, seed=902))
    paint_box_net(dd, 94, 20, 31, 1, 15, make_iron_face)
    paint_box_net(dd, 94, 38, 26, 2, 11, make_wood_gothic_face, lambda dr, a, b, c, e: paint_wood_panel(dr, a, b, c, e, seed=903))
    paint_box_net(dd, 0, 56, 3, 1, 3, make_iron_face)
    paint_box_net(dd, 20, 56, 2, 9, 2, make_iron_face)
    paint_box_net(dd, 34, 56, 6, 4, 1, make_gold_iron_face)
    paint_box_net(dd, 0, 68, 24, 1, 4, make_gold_iron_face)
    paint_box_net(dd, 100, 68, 2, 5, 15, make_iron_face)
    paint_box_net(dd, 0, 84, 2, 2, 2, make_gold_iron_face)
    paint_box_net(dd, 16, 84, 4, 4, 1, make_gold_iron_face)
    paint_box_net(dd, 34, 84, 2, 2, 1, make_ruby_face)
    dbl.save(TEX_CHEST / "ashen_double.png")


# --- Simple isometric software renderer for crisp 3D preview sheet ---
def iso_render_boxes(img: Image.Image, boxes, cx: int, cy: int, scale: float,
                     yaw_deg: float = -34.0, pitch_deg: float = 24.0):
    draw = ImageDraw.Draw(img)
    yaw = math.radians(yaw_deg)
    pitch = math.radians(pitch_deg)
    cyw, syw = math.cos(yaw), math.sin(yaw)
    cp, sp = math.cos(pitch), math.sin(pitch)

    def proj(x, y, z):
        x1 = x * cyw - z * syw
        z1 = x * syw + z * cyw
        y2 = y * cp - z1 * sp
        z2 = y * sp + z1 * cp
        return (cx + x1 * scale, cy - y2 * scale, z2)

    faces = []
    for (x0, y0, z0, dx, dy, dz, color) in boxes:
        x1, y1, z1 = x0 + dx, y0 + dy, z0 + dz
        quads = [
            ([(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], 1.15),  # top
            ([(x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)], 0.96),  # front +Z
            ([(x1, y0, z0), (x0, y0, z0), (x0, y1, z0), (x1, y1, z0)], 0.72),  # back -Z
            ([(x1, y0, z1), (x1, y0, z0), (x1, y1, z0), (x1, y1, z1)], 0.80),  # right +X
            ([(x0, y0, z0), (x0, y0, z1), (x0, y1, z1), (x0, y1, z0)], 0.68),  # left -X
        ]
        for pts3, shade in quads:
            pts2 = [proj(*p) for p in pts3]
            depth = sum(p[2] for p in pts2) / 4.0
            c = (clamp(color[0] * shade), clamp(color[1] * shade), clamp(color[2] * shade), 255)
            out = (clamp(c[0] * 0.45), clamp(c[1] * 0.45), clamp(c[2] * 0.45), 255)
            faces.append((depth, [(p[0], p[1]) for p in pts2], c, out))
    faces.sort(key=lambda f: f[0])
    for _, pts, c, out in faces:
        draw.polygon(pts, fill=c, outline=out)


def render_preview():
    canvas = Image.new("RGBA", (1180, 620), (20, 22, 30, 255))
    d = ImageDraw.Draw(canvas)
    # Subtle gothic grid backdrop
    for gx in range(0, 1180, 40):
        d.line((gx, 0, gx, 620), fill=(28, 30, 40, 255))
    for gy in range(0, 620, 40):
        d.line((0, gy, 1180, gy), fill=(28, 30, 40, 255))

    def card(x0, y0, x1, y1, title):
        d.rounded_rectangle((x0, y0, x1, y1), radius=10, fill=(30, 32, 42, 240), outline=(88, 92, 110, 255), width=2)
        d.text((x0 + 14, y0 + 10), title, fill=(224, 226, 238, 255))

    card(20, 20, 320, 310, "Ashen Gothic Chest (Single)")
    card(340, 20, 740, 310, "Ashen Gothic Chest (Double)")
    card(760, 20, 1160, 310, "Ashen Door (3D Arched + Iron Grille)")
    card(20, 330, 360, 600, "Ashen Fence (Finial + Iron Spears)")
    card(380, 330, 780, 600, "Ashen Fence Gate (Arched Double)")
    card(800, 330, 1160, 600, "Generated Textures")

    WOOD = (78, 82, 92)
    IRON = (36, 39, 48)
    GOLD = (182, 142, 62)
    RUBY = (212, 36, 68)

    # Single chest
    s_boxes = [
        (-7, -7, -7, 2.5, 1.2, 2.5, IRON), (4.5, -7, -7, 2.5, 1.2, 2.5, IRON),
        (-7, -7, 4.5, 2.5, 1.2, 2.5, IRON), (4.5, -7, 4.5, 2.5, 1.2, 2.5, IRON),
        (-7, -6, -7, 14, 8.8, 14, WOOD),
        (-7.4, 1.8, -7.4, 14.8, 1.2, 14.8, IRON),
        (-7, 2.8, -7, 14, 3.4, 14, WOOD),
        (-7.4, 2.65, -7.4, 14.8, 1.15, 14.8, IRON),
        (-5.5, 6.1, -5.6, 11, 1.8, 11.2, WOOD),
        (-4.8, 7.7, -1.8, 9.6, 1.0, 3.6, GOLD),
        (-4.2, 2.75, -7.3, 1.4, 3.65, 14.6, IRON),
        (2.8, 2.75, -7.3, 1.4, 3.65, 14.6, IRON),
        (-4.2, 6.05, -5.85, 1.4, 2.0, 11.7, IRON),
        (2.8, 6.05, -5.85, 1.4, 2.0, 11.7, IRON),
        (-4.2, 7.65, -2.05, 1.4, 1.2, 4.1, IRON),
        (2.8, 7.65, -2.05, 1.4, 1.2, 4.1, IRON),
        (-7.2, 6.0, -7.2, 1.4, 1.6, 1.4, GOLD), (5.8, 6.0, -7.2, 1.4, 1.6, 1.4, GOLD),
        (-7.2, 6.0, 5.8, 1.4, 1.6, 1.4, GOLD), (5.8, 6.0, 5.8, 1.4, 1.6, 1.4, GOLD),
        (-1.5, 1.0, 7.0, 3.0, 3.8, 0.9, GOLD),
        (-0.8, 2.0, 7.5, 1.6, 1.8, 0.8, RUBY),
    ]
    iso_render_boxes(canvas, s_boxes, 170, 178, 9.6)

    # Double chest
    d_boxes = [
        (-15, -7, -7, 2.6, 1.2, 2.6, IRON), (12.4, -7, -7, 2.6, 1.2, 2.6, IRON),
        (-15, -7, 4.4, 2.6, 1.2, 2.6, IRON), (12.4, -7, 4.4, 2.6, 1.2, 2.6, IRON),
        (-15, -6, -7, 30, 8.8, 14, WOOD),
        (-15.4, 1.8, -7.4, 30.8, 1.2, 14.8, IRON),
        (-15, 2.8, -7, 30, 3.4, 14, WOOD),
        (-15.4, 2.65, -7.4, 30.8, 1.15, 14.8, IRON),
        (-13.2, 6.1, -5.6, 26.4, 1.85, 11.2, WOOD),
        (-12.2, 7.75, -1.9, 24.4, 1.05, 3.8, GOLD),
        (-11.8, 2.75, -7.3, 1.5, 3.65, 14.6, IRON),
        (-0.75, 2.75, -7.3, 1.5, 3.65, 14.6, IRON),
        (10.3, 2.75, -7.3, 1.5, 3.65, 14.6, IRON),
        (-11.8, 6.05, -5.85, 1.5, 2.05, 11.7, IRON),
        (-0.75, 6.05, -5.85, 1.5, 2.05, 11.7, IRON),
        (10.3, 6.05, -5.85, 1.5, 2.05, 11.7, IRON),
        (-11.8, 7.7, -2.1, 1.5, 1.2, 4.2, IRON),
        (-0.75, 7.7, -2.1, 1.5, 1.2, 4.2, IRON),
        (10.3, 7.7, -2.1, 1.5, 1.2, 4.2, IRON),
        (-15.2, 6.0, -7.2, 1.5, 1.7, 1.5, GOLD), (13.7, 6.0, -7.2, 1.5, 1.7, 1.5, GOLD),
        (-15.2, 6.0, 5.7, 1.5, 1.7, 1.5, GOLD), (13.7, 6.0, 5.7, 1.5, 1.7, 1.5, GOLD),
        (-2.2, 0.8, 7.0, 4.4, 4.2, 1.0, GOLD),
        (-1.1, 1.9, 7.6, 2.2, 2.1, 0.9, RUBY),
    ]
    iso_render_boxes(canvas, d_boxes, 540, 178, 8.2, yaw_deg=-28.0)

    # Door (3D front + side silhouette)
    door_boxes = [
        # Outer frame
        (-8, -16, -1.6, 3, 32, 3.2, WOOD),
        (5, -16, -1.6, 3, 32, 3.2, WOOD),
        (-5, -16, -1.6, 10, 3, 3.2, WOOD),
        (-5, -2, -1.6, 10, 4, 3.2, WOOD),
        (-5, 13, -1.6, 10, 3, 3.2, WOOD),
        # Lower solid recessed panel + diamond boss
        (-5, -13, -1.0, 10, 11, 2.0, (56, 59, 68)),
        (-2, -10, -1.5, 4, 5, 3.0, IRON),
        (-0.8, -8.8, -1.7, 1.6, 2.6, 3.4, RUBY),
        # Upper gothic iron grille bars
        (-0.5, 2, -0.5, 1.0, 11, 1.0, IRON),
        (-3.0, 2, -0.4, 0.8, 10, 0.8, IRON),
        (2.2, 2, -0.4, 0.8, 10, 0.8, IRON),
        (-5, 7, -0.5, 10, 1.0, 1.0, IRON),
        # Upper iron corner brackets + handle
        (-7.9, 8, -1.85, 4.4, 1.6, 3.7, IRON),
        (-7.9, -11, -1.85, 4.4, 1.6, 3.7, IRON),
        (4.8, -4.5, -2.15, 2.0, 3.4, 4.3, GOLD),
    ]
    iso_render_boxes(canvas, door_boxes, 940, 175, 6.2, yaw_deg=-26.0, pitch_deg=18.0)

    # Fence (post + side rail + iron spears)
    fence_boxes = [
        # Center post
        (-2.5, -8, -2.5, 5, 2, 5, IRON),
        (-2.0, -6, -2.0, 4, 15, 4, WOOD),
        (-2.3, 6, -2.3, 4.6, 1.4, 4.6, IRON),
        (-1.4, 9, -1.4, 2.8, 2.2, 2.8, IRON),
        (-0.7, 11.2, -0.7, 1.4, 2.4, 1.4, GOLD),
        # Right post
        (11.5, -8, -2.5, 5, 2, 5, IRON),
        (12.0, -6, -2.0, 4, 15, 4, WOOD),
        (11.7, 6, -2.3, 4.6, 1.4, 4.6, IRON),
        (12.6, 9, -1.4, 2.8, 2.2, 2.8, IRON),
        (13.3, 11.2, -0.7, 1.4, 2.4, 1.4, GOLD),
        # Horizontal ash rails
        (2, -3, -1, 10, 2, 2, WOOD),
        (2, 5, -1, 10, 2, 2, WOOD),
        # Vertical wrought-iron spears
        (3.5, -5, -0.5, 1.0, 14, 1.0, IRON),
        (6.5, -5, -0.5, 1.0, 15, 1.0, IRON),
        (9.5, -5, -0.5, 1.0, 14, 1.0, IRON),
        (6.3, 9.5, -0.7, 1.4, 1.8, 1.4, GOLD),
    ]
    iso_render_boxes(canvas, fence_boxes, 145, 488, 6.2, yaw_deg=-24.0, pitch_deg=18.0)

    # Fence gate (arched double leaves)
    gate_boxes = [
        (-8, -8, -1.5, 3, 14, 3, WOOD),
        (-8.3, 4, -1.8, 3.6, 1.5, 3.6, IRON),
        (-7.3, 6, -0.8, 1.6, 2.5, 1.6, GOLD),
        (5, -8, -1.5, 3, 14, 3, WOOD),
        (4.7, 4, -1.8, 3.6, 1.5, 3.6, IRON),
        (5.7, 6, -0.8, 1.6, 2.5, 1.6, GOLD),
        # Stepped arch double leaves
        (-5, -5, -1.0, 10, 2.2, 2.0, WOOD),
        (-5, 3, -1.0, 4.5, 2.2, 2.0, WOOD),
        (0.5, 3, -1.0, 4.5, 2.2, 2.0, WOOD),
        (-2.5, 5.2, -1.0, 5.0, 2.0, 2.0, WOOD),
        (-1.2, -5, -1.2, 1.0, 12.2, 2.4, IRON),
        (0.2, -5, -1.2, 1.0, 12.2, 2.4, IRON),
        (-3.6, -3, -0.6, 1.0, 8, 1.2, IRON),
        (2.6, -3, -0.6, 1.0, 8, 1.2, IRON),
        (-1.0, 0.5, -1.5, 2.0, 2.2, 3.0, GOLD),
    ]
    iso_render_boxes(canvas, gate_boxes, 580, 488, 9.2, yaw_deg=-22.0, pitch_deg=18.0)

    # Texture swatches
    swatches = [
        ("stripped_log", TEX_BLOCK / "stripped_ashen_log.png"),
        ("stripped_top", TEX_BLOCK / "stripped_ashen_log_top.png"),
        ("door_top", TEX_BLOCK / "ashen_door_top.png"),
        ("door_bottom", TEX_BLOCK / "ashen_door_bottom.png"),
        ("door_item", TEX_ITEM / "ashen_door.png"),
        ("trapdoor", TEX_BLOCK / "ashen_trapdoor.png"),
    ]
    for i, (label, path) in enumerate(swatches):
        sx = 824 + (i % 3) * 110
        sy = 376 + (i // 3) * 108
        tex = Image.open(path).convert("RGBA").resize((68, 68), Image.Resampling.NEAREST)
        canvas.alpha_composite(tex, (sx, sy))
        d.rectangle((sx - 1, sy - 1, sx + 68, sy + 68), outline=(90, 96, 114, 255))
        d.text((sx, sy + 72), label[:14], fill=(195, 200, 214, 255))

    for out_dir in (PREV_BUILD, PREV_ART):
        canvas.save(out_dir / "ashen_wood_preview.png")
    print("Saved ashen_wood_preview.png to build and artifacts directories.")


def main():
    make_stripped_log()
    make_door_textures()
    make_trapdoor_texture()
    make_fence_detail_texture()
    make_chest_textures()
    render_preview()
    print("Generated all Ashen Wood textures successfully.")


if __name__ == "__main__":
    main()
