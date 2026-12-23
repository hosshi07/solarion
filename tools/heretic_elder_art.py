"""Generate Elder Vampire 256x256 texture & emissive glow mask (exact UV match to ElderVampireModel.java),
VFX glow texture, silver gear & crimson gem pixel-art icons, item/egg models, and emissive particle sprites.
Run from Solarion root with Pillow: python tools/heretic_elder_art.py
"""
from PIL import Image, ImageDraw
from pathlib import Path
import json
import math
import random

ASSETS = Path("src/main/resources/assets/solarion")
TEX_ENTITY = ASSETS / "textures/entity"
TEX_ITEM = ASSETS / "textures/item"
TEX_PARTICLE = ASSETS / "textures/particle"
MODELS_ITEM = ASSETS / "models/item"
PARTICLES = ASSETS / "particles"

for p in (TEX_ENTITY, TEX_ITEM, TEX_PARTICLE, MODELS_ITEM, PARTICLES):
    p.mkdir(parents=True, exist_ok=True)


def write_json(path: Path, data: dict):
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def clamp(v: int) -> int:
    return max(0, min(255, v))


def rgba(r: int, g: int, b: int, a: int = 255):
    return (clamp(r), clamp(g), clamp(b), clamp(a))


def tint(base, delta: int):
    return rgba(base[0] + delta, base[1] + delta, base[2] + delta, base[3] if len(base) > 3 else 255)


def paint_rect(px, x0: int, y0: int, w: int, h: int, color, rng=None, noise: int = 0, border: int = 0):
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            n = rng.randint(-noise, noise) if (rng and noise > 0) else 0
            edge = 0
            if border:
                if y == y0 or x == x0:
                    edge = border
                elif y == y0 + h - 1 or x == x0 + w - 1:
                    edge = -border
            px[x, y] = tint(color, n + edge)


def box_uv(px, u: int, v: int, w: int, h: int, d: int, color, rng=None, noise: int = 5, bevel: int = 8):
    top = (u + d, v, w, d)
    bot = (u + d + w, v, w, d)
    s1 = (u, v + d, d, h)
    front = (u + d, v + d, w, h)
    s2 = (u + d + w, v + d, d, h)
    back = (u + 2 * d + w, v + d, w, h)

    paint_rect(px, *top, tint(color, 10), rng, noise, bevel // 2)
    paint_rect(px, *bot, tint(color, -18), rng, noise, 0)
    paint_rect(px, *s1, tint(color, -6), rng, noise, bevel // 2)
    paint_rect(px, *front, color, rng, noise, bevel)
    paint_rect(px, *s2, tint(color, -6), rng, noise, bevel // 2)
    paint_rect(px, *back, tint(color, -12), rng, noise, bevel // 2)
    return {"top": top, "bot": bot, "s1": s1, "front": front, "s2": s2, "back": back}


# ---------------------------------------------------------------------------
# 1. Elder Vampire 256x256 Texture + Emissive Glow Mask
# ---------------------------------------------------------------------------
def make_elder_vampire():
    rng = random.Random(301)
    img = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    glow = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    px = img.load()
    gpx = glow.load()

    coat = rgba(22, 18, 28)
    coat_hi = rgba(46, 38, 56)
    crimson = rgba(146, 12, 34)
    crimson_hi = rgba(220, 26, 56)
    gold = rgba(228, 192, 92)
    gold_hi = rgba(252, 232, 146)
    white_silk = rgba(238, 236, 244)
    hair_white = rgba(228, 232, 242)
    hair_hi = rgba(250, 252, 255)
    hair_shade = rgba(176, 182, 198)
    pale = rgba(222, 218, 228)
    eye_red = rgba(255, 22, 54)
    eye_core = rgba(255, 190, 200)

    # Row 1: torso(8,12,5)@(0,0), chest_armor(9,6,6)@(30,0), jabot(4,6,1)@(64,0),
    #        brooch(2,2,1)@(78,0), sash(9,2,6)@(88,0), epaulet(4,2,5)@(122,0),
    #        tailcoat_left(4,10,1)@(144,0), tailcoat_right(4,10,1)@(158,0)
    torso = box_uv(px, 0, 0, 8, 12, 5, coat, rng, 4, 8)
    tx, ty, tw, th = torso["front"]
    paint_rect(px, tx + 2, ty + 1, 4, th - 2, crimson, rng, 4, 0)
    for y in (ty + 3, ty + 6, ty + 9):
        px[tx + 3, y] = gold_hi
        px[tx + 4, y] = gold
    for y in range(ty, ty + th):
        px[tx + 1, y] = gold
        px[tx + tw - 2, y] = gold

    chest = box_uv(px, 30, 0, 9, 6, 6, coat, rng, 4, 8)
    cx, cy, cw, ch = chest["front"]
    paint_rect(px, cx + 2, cy, 5, ch, crimson, rng, 4, 0)
    for y in range(cy, cy + ch):
        px[cx + 1, y] = gold
        px[cx + cw - 2, y] = gold
    for x in range(cx, cx + cw):
        px[x, cy + ch - 1] = gold

    jabot = box_uv(px, 64, 0, 4, 6, 1, white_silk, rng, 3, 6)
    jx, jy, jw, jh = jabot["front"]
    for y in range(jy + 1, jy + jh, 2):
        px[jx + 1, y] = rgba(204, 200, 214)
        px[jx + 2, y] = rgba(204, 200, 214)

    brooch = box_uv(px, 78, 0, 2, 2, 1, gold_hi, rng, 2, 4)
    bx, by, _, _ = brooch["front"]
    px[bx, by] = crimson_hi
    px[bx + 1, by + 1] = crimson_hi
    gpx[bx, by] = rgba(255, 42, 72)
    gpx[bx + 1, by + 1] = rgba(255, 165, 185)

    sash = box_uv(px, 88, 0, 9, 2, 6, tint(crimson, -16), rng, 3, 6)
    sx, sy, sw, _ = sash["front"]
    paint_rect(px, sx + 3, sy, 3, 2, gold_hi, rng, 2, 0)
    px[sx + 4, sy] = crimson_hi
    gpx[sx + 4, sy] = rgba(255, 30, 62)

    ep = box_uv(px, 122, 0, 4, 2, 5, gold, rng, 3, 6)
    paint_rect(px, ep["top"][0], ep["top"][1], ep["top"][2], ep["top"][3], gold_hi, rng, 2, 4)
    for x in range(ep["front"][0], ep["front"][0] + ep["front"][2]):
        px[x, ep["front"][1] + 1] = rgba(176, 138, 48)

    for u in (144, 158):
        tc = box_uv(px, u, 0, 4, 10, 1, coat, rng, 4, 6)
        paint_rect(px, tc["front"][0], tc["front"][1], tc["front"][2], tc["front"][3], crimson, rng, 5, 0)
        for face in ("front", "back"):
            fx, fy, fw, fh = tc[face]
            for x in range(fx, fx + fw):
                px[x, fy + fh - 1] = gold
            for y in range(fy, fy + fh):
                px[fx, y] = gold if face == "back" else gold_hi

    # Row 2: collar_back(10,7,1)@(0,32), collar_side(1,6,5)@(26,32),
    #        cape_center(10,22,1)@(44,32), cape_left(9,21,1)@(72,32), cape_right(9,21,1)@(98,32)
    cb = box_uv(px, 0, 32, 10, 7, 1, coat, rng, 4, 6)
    cfx, cfy, cfw, cfh = cb["front"]
    paint_rect(px, cfx + 1, cfy + 1, cfw - 2, cfh - 1, crimson_hi, rng, 4, 0)
    for x in range(cfx, cfx + cfw):
        px[x, cfy] = gold_hi
    for x in range(cb["back"][0], cb["back"][0] + cb["back"][2]):
        px[x, cb["back"][1]] = gold_hi

    cs = box_uv(px, 26, 32, 1, 6, 5, coat, rng, 4, 6)
    paint_rect(px, cs["s1"][0], cs["s1"][1], cs["s1"][2], cs["s1"][3], crimson, rng, 4, 0)
    for x in range(cs["s1"][0], cs["s1"][0] + cs["s1"][2]):
        px[x, cs["s1"][1]] = gold_hi

    cc = box_uv(px, 44, 32, 10, 22, 1, coat, rng, 4, 6)
    paint_rect(px, cc["front"][0], cc["front"][1], cc["front"][2], cc["front"][3], crimson, rng, 6, 6)
    for x in range(cc["back"][0], cc["back"][0] + cc["back"][2]):
        px[x, cc["back"][1] + cc["back"][3] - 1] = gold_hi
        px[x, cc["back"][1] + cc["back"][3] - 2] = crimson_hi
    for x in range(cc["front"][0], cc["front"][0] + cc["front"][2]):
        px[x, cc["front"][1] + cc["front"][3] - 1] = gold_hi
        gpx[x, cc["front"][1] + cc["front"][3] - 1] = rgba(255, 24, 54, 160)

    for u in (72, 98):
        cw = box_uv(px, u, 32, 9, 21, 1, coat, rng, 4, 6)
        paint_rect(px, cw["front"][0], cw["front"][1], cw["front"][2], cw["front"][3], crimson_hi, rng, 6, 6)
        for face in ("front", "back"):
            wx, wy, ww, wh = cw[face]
            for x in range(wx, wx + ww):
                if (x - wx) in (2, 6):
                    px[x, wy + wh - 1] = rgba(0, 0, 0, 0)
                else:
                    px[x, wy + wh - 1] = gold
                if face == "front" and (x - wx) in (1, 4, 7):
                    gpx[x, wy + wh - 2] = rgba(255, 28, 58, 175)

    # Row 3: head(8,8,8)@(0,64), hair_top(8,2,9)@(38,64), hair_crest(8,2,3)@(78,64),
    #        hair_side(1,6,7)@(106,64), hair_back(8,10,2)@(128,64), hair_tip(6,6,1)@(154,64), fang(1,2,1)@(174,64)
    head = box_uv(px, 0, 64, 8, 8, 8, pale, rng, 3, 6)
    hx, hy, hw, hh = head["front"]
    # Refined silver-white slicked-back hairline (widow's peak)
    paint_rect(px, hx, hy, hw, 1, hair_white, rng, 3, 0)
    px[hx + 3, hy + 1] = hair_shade
    px[hx + 4, hy + 1] = hair_shade
    px[hx, hy + 1] = hair_white
    px[hx + hw - 1, hy + 1] = hair_white
    # Sharp dark arched brows & piercing glowing crimson eyes
    for x in (hx + 1, hx + 2, hx + 5, hx + 6):
        px[x, hy + 2] = rgba(120, 124, 138)
    px[hx + 1, hy + 3] = white_silk
    px[hx + 2, hy + 3] = eye_red
    px[hx + 5, hy + 3] = eye_red
    px[hx + 6, hy + 3] = white_silk
    gpx[hx + 1, hy + 3] = eye_red
    gpx[hx + 2, hy + 3] = eye_core
    gpx[hx + 5, hy + 3] = eye_core
    gpx[hx + 6, hy + 3] = eye_red
    # Subtle cheekbones & sinister smirk
    px[hx + 1, hy + 5] = rgba(196, 190, 204)
    px[hx + 6, hy + 5] = rgba(196, 190, 204)
    paint_rect(px, hx + 2, hy + 6, 4, 1, rgba(112, 34, 48))
    px[hx + 3, hy + 6] = white_silk
    px[hx + 4, hy + 6] = white_silk

    # Slicked-back white hair with crisp front-to-back combed strand shading
    def paint_hair_strands(u, v, w, h, d):
        huv = box_uv(px, u, v, w, h, d, hair_white, rng, 3, 4)
        for face in ("top", "back", "s1", "s2"):
            fx, fy, fw, fh = huv[face]
            for x in range(fx, fx + fw):
                stripe = hair_hi if (x % 3 == 0) else (hair_shade if (x % 3 == 1) else hair_white)
                for y in range(fy, fy + fh):
                    px[x, y] = tint(stripe, rng.randint(-4, 4))
        return huv

    paint_hair_strands(38, 64, 8, 2, 9)
    paint_hair_strands(78, 64, 8, 2, 3)
    paint_hair_strands(106, 64, 1, 6, 7)
    hb = paint_hair_strands(128, 64, 8, 10, 2)
    for x in range(hb["back"][0], hb["back"][0] + hb["back"][2]):
        if (x - hb["back"][0]) in (0, 3, 7):
            px[x, hb["back"][1] + hb["back"][3] - 1] = rgba(0, 0, 0, 0)
    ht = paint_hair_strands(154, 64, 6, 6, 1)
    for x in range(ht["back"][0], ht["back"][0] + ht["back"][2]):
        if (x - ht["back"][0]) in (1, 4):
            px[x, ht["back"][1] + ht["back"][3] - 1] = rgba(0, 0, 0, 0)
    box_uv(px, 174, 64, 1, 2, 1, white_silk, rng, 1, 2)

    # Row 4: upper_arm(3,8,3)@(0,96), forearm(3,7,3)@(18,96), cuff(4,2,4)@(36,96),
    #        claw(1,3,1)@(58,96), leg(4,13,4)@(68,96), boot(4,4,6)@(90,96)
    box_uv(px, 0, 96, 3, 8, 3, coat, rng, 3, 6)
    fa = box_uv(px, 18, 96, 3, 7, 3, coat_hi, rng, 3, 6)
    for face in ("front", "back", "s1", "s2"):
        paint_rect(px, fa[face][0], fa[face][1] + 5, fa[face][2], 1, gold)
    box_uv(px, 36, 96, 4, 2, 4, white_silk, rng, 3, 4)
    cl = box_uv(px, 58, 96, 1, 3, 1, crimson_hi, rng, 2, 4)
    for face in ("front", "back", "s1", "s2"):
        cx, cy, _, ch = cl[face]
        gpx[cx, cy + ch - 1] = rgba(255, 42, 72)
        gpx[cx, cy + ch - 2] = rgba(255, 18, 48, 190)
    box_uv(px, 68, 96, 4, 13, 4, rgba(32, 28, 38), rng, 3, 6)
    boot = box_uv(px, 90, 96, 4, 4, 6, rgba(16, 14, 20), rng, 3, 6)
    px[boot["front"][0] + 1, boot["front"][1] + 1] = gold_hi
    px[boot["front"][0] + 2, boot["front"][1] + 1] = gold_hi

    img.save(TEX_ENTITY / "elder_vampire.png")
    glow.save(TEX_ENTITY / "elder_vampire_glow.png")


# ---------------------------------------------------------------------------
# 2. Emissive VFX Texture + Particle Sprites
# ---------------------------------------------------------------------------
def make_vfx_and_particles():
    vfx = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    vpx = vfx.load()
    for y in range(64):
        for x in range(64):
            dx = (x - 31.5) / 31.5
            dy = (y - 31.5) / 31.5
            edge_x = 1.0 - abs(dx) ** 2.2
            edge_y = 1.0 - abs(dy) ** 2.2
            a = max(0.0, min(1.0, edge_x * edge_y))
            vpx[x, y] = rgba(255, 255, 255, int(255 * (0.28 + 0.72 * a)))
    vfx.save(TEX_ENTITY / "vfx_glow.png")

    for idx, pts in enumerate([
        [(3, 0), (3, 1), (3, 2), (2, 3), (3, 3), (4, 3), (0, 3), (1, 3), (5, 3), (6, 3), (3, 4), (3, 5), (3, 6)],
        [(1, 1), (2, 2), (3, 2), (2, 3), (3, 3), (4, 3), (3, 4), (4, 4), (5, 5)],
    ]):
        img = Image.new("RGBA", (8, 8), (0, 0, 0, 0))
        p = img.load()
        for x, y in pts:
            core = (x in (2, 3, 4) and y in (2, 3, 4))
            p[x, y] = rgba(255, 225, 232, 255) if core else rgba(255, 48, 76, 220)
        img.save(TEX_PARTICLE / f"crimson_glyph_{idx}.png")

    for idx, pts in enumerate([
        [(3, 0), (3, 1), (3, 2), (3, 3), (3, 4), (3, 5), (3, 6), (1, 3), (2, 3), (4, 3), (5, 3)],
        [(3, 1), (3, 2), (2, 3), (3, 3), (4, 3), (3, 4), (3, 5), (2, 2), (4, 4)],
    ]):
        img = Image.new("RGBA", (8, 8), (0, 0, 0, 0))
        p = img.load()
        for x, y in pts:
            core = (x == 3 and y == 3)
            p[x, y] = rgba(255, 255, 255, 255) if core else rgba(170, 230, 255, 235)
        img.save(TEX_PARTICLE / f"silver_spark_{idx}.png")

    write_json(PARTICLES / "crimson_glyph.json", {"textures": ["solarion:crimson_glyph_0", "solarion:crimson_glyph_1"]})
    write_json(PARTICLES / "silver_spark.json", {"textures": ["solarion:silver_spark_0", "solarion:silver_spark_1"]})


# ---------------------------------------------------------------------------
# 3. Item Icons (24x24 scaled crisp nearest to 48x48) + Item & Egg Models
# ---------------------------------------------------------------------------
def make_item_icon(name: str, draw_fn, parent: str = "minecraft:item/generated"):
    img = Image.new("RGBA", (24, 24), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    draw_fn(d)
    img.resize((48, 48), Image.Resampling.NEAREST).save(TEX_ITEM / f"{name}.png")
    write_json(MODELS_ITEM / f"{name}.json", {
        "parent": parent,
        "textures": {"layer0": f"solarion:item/{name}"}
    })


def draw_silver_ingot(d: ImageDraw.ImageDraw):
    # Distinct bright cool blue-silver ingot with crisp mirror bevel & star glint
    d.polygon([(3, 15), (9, 7), (20, 7), (21, 12), (15, 19), (4, 19)], fill="#7d9cb8", outline="#1d2d40")
    d.polygon([(5, 14), (10, 8), (19, 8), (14, 14)], fill="#d4ebff")
    d.polygon([(7, 13), (11, 9), (16, 9), (13, 13)], fill="#ffffff")
    d.polygon([(5, 15), (14, 15), (14, 18), (5, 18)], fill="#9ec2e0")
    d.polygon([(15, 14), (20, 9), (20, 12), (15, 18)], fill="#6384a3")
    # Engraved cross sparkle distinguishing it immediately from iron
    d.line([(12, 10), (12, 12)], fill="#527da3", width=1)
    d.line([(11, 11), (13, 11)], fill="#527da3", width=1)
    d.line([(19, 3), (19, 7)], fill="#b0e6ff", width=1)
    d.line([(17, 5), (21, 5)], fill="#b0e6ff", width=1)
    d.point((19, 5), fill="#ffffff")


def draw_crimson_gem(d: ImageDraw.ImageDraw):
    # Faceted glowing crimson vampire jewel
    d.polygon([(12, 2), (19, 7), (19, 16), (12, 22), (5, 16), (5, 7)], fill="#7a071d", outline="#28020b")
    d.polygon([(12, 3), (18, 8), (12, 11), (6, 8)], fill="#f2294e")
    d.polygon([(6, 8), (12, 11), (12, 20), (6, 15)], fill="#bd1231")
    d.polygon([(18, 8), (12, 11), (12, 20), (18, 15)], fill="#8a0922")
    d.polygon([(12, 4), (15, 7), (12, 9), (9, 7)], fill="#ff94a8")
    d.point((11, 6), fill="#ffffff")
    d.line([(3, 4), (5, 4)], fill="#ff5474", width=1)
    d.line([(4, 3), (4, 5)], fill="#ff5474", width=1)


def draw_silver_knife(d: ImageDraw.ImageDraw):
    # Sleek 2D Gothic silver hunting knife (diagonal bottom-left grip to top-right blade)
    # Handle & pommel
    d.polygon([(3, 19), (5, 21), (9, 17), (7, 15)], fill="#3d2b24", outline="#1a1210")
    d.polygon([(2, 19), (4, 22), (5, 20), (3, 18)], fill="#b8d4ec")
    # Ornate silver crossguard
    d.polygon([(6, 13), (11, 18), (12, 17), (7, 12)], fill="#9cbdd9", outline="#223447")
    d.point((9, 15), fill="#ffffff")
    # Razor radiant silver blade
    d.polygon([(9, 14), (19, 3), (21, 3), (20, 6), (11, 16)], fill="#a9cae8", outline="#223447")
    d.polygon([(10, 14), (19, 4), (20, 4), (11, 15)], fill="#eaf6ff")
    d.line([(12, 12), (19, 4)], fill="#ffffff", width=1)


def draw_silver_bullet(d: ImageDraw.ImageDraw):
    # Radiant arcane silver bullet with glowing diamond core
    d.polygon([(4, 17), (9, 12), (17, 4), (21, 3), (20, 7), (12, 15), (7, 20)], fill="#7ea1c2", outline="#1b2c40")
    d.polygon([(5, 16), (16, 5), (19, 4), (18, 7), (8, 17)], fill="#d8eeff")
    d.line([(8, 13), (17, 4)], fill="#ffffff", width=1)
    # Arcane blue-white electric ring around casing
    d.line([(4, 12), (12, 20)], fill="#58d5ff", width=2)
    d.point((19, 4), fill="#ffffff")
    d.line([(16, 15), (20, 15)], fill="#94e8ff", width=1)
    d.line([(18, 13), (18, 17)], fill="#94e8ff", width=1)


def draw_holy_cross(d: ImageDraw.ImageDraw):
    # Ornate Gothic silver & grave-ash protective cross
    # Outer aura glow dots
    for p in [(12, 1), (12, 22), (4, 8), (19, 8)]:
        d.point(p, fill="#a8e8ff")
    # Horizontal & vertical silver beams
    d.rectangle([10, 2, 13, 21], fill="#c7e2f7", outline="#24384c")
    d.rectangle([5, 7, 18, 10], fill="#c7e2f7", outline="#24384c")
    d.rectangle([11, 3, 12, 20], fill="#f0f9ff")
    d.rectangle([6, 8, 17, 9], fill="#f0f9ff")
    # Flared tips & ash-toned engraved corners
    for rect in ([9, 2, 14, 4], [9, 19, 14, 21], [4, 6, 6, 11], [17, 6, 19, 11]):
        d.rectangle(rect, fill="#8ba2b8", outline="#24384c")
    # Glowing center diamond
    d.polygon([(12, 6), (14, 8), (12, 11), (9, 8)], fill="#7de4ff", outline="#284c66")
    d.point((12, 8), fill="#ffffff")


if __name__ == "__main__":
    make_elder_vampire()
    make_vfx_and_particles()
    make_item_icon("silver_ingot", draw_silver_ingot)
    make_item_icon("crimson_gem", draw_crimson_gem)
    make_item_icon("silver_knife", draw_silver_knife, parent="minecraft:item/handheld")
    make_item_icon("silver_bullet", draw_silver_bullet)
    make_item_icon("holy_cross", draw_holy_cross)
    write_json(MODELS_ITEM / "elder_vampire_spawn_egg.json", {"parent": "minecraft:item/template_spawn_egg"})
    print("Generated Elder Vampire textures, glow mask, VFX textures, particles, and silver item icons.")
