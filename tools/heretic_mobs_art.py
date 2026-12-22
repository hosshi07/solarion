"""Generate high-detail 256x256 entity textures (exact integer box-UV matching HereticModel.java)
plus item pixel-art icons and item/spawn-egg models for Heretic Forest mobs.
Run from Solarion root with Pillow: python tools/heretic_mobs_art.py
"""
from PIL import Image, ImageDraw
from pathlib import Path
import json
import random

ASSETS = Path("src/main/resources/assets/solarion")
TEX_ENTITY = ASSETS / "textures/entity"
TEX_ITEM = ASSETS / "textures/item"
MODELS_ITEM = ASSETS / "models/item"

for p in (TEX_ENTITY, TEX_ITEM, MODELS_ITEM):
    p.mkdir(parents=True, exist_ok=True)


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


def box_uv(px, u: int, v: int, w: int, h: int, d: int, color, rng=None, noise: int = 8, bevel: int = 10):
    # Top, Bottom, Side1, Front, Side2, Back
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


def write_json(path: Path, data: dict):
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


# ---------------------------------------------------------------------------
# 1. Frankenstein's Monster (256x256)
# ---------------------------------------------------------------------------
def make_frankenstein():
    rng = random.Random(201)
    img = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    px = img.load()

    skin = rgba(102, 120, 96)
    skin_dark = rgba(70, 86, 68)
    coat = rgba(52, 50, 56)
    coat_hi = rgba(72, 70, 78)
    shirt = rgba(76, 74, 68)
    iron = rgba(78, 86, 98)
    iron_hi = rgba(138, 152, 168)
    bolt_glow = rgba(142, 224, 255)
    leather = rgba(64, 46, 36)
    scar = rgba(44, 34, 36)
    eye = rgba(235, 226, 130)

    # Row 1: chest(14,14,8)@(0,0), shoulders(16,6,8)@(48,0), belt(15,3,9)@(100,0), coat_hem(15,7,9)@(152,0)
    chest = box_uv(px, 0, 0, 14, 14, 8, coat, rng, 7, 8)
    fx, fy, fw, fh = chest["front"]
    # Open coat showing stitched corpse chest underneath
    paint_rect(px, fx + 4, fy, 6, fh, shirt, rng, 6, 0)
    paint_rect(px, fx + 5, fy + 1, 4, 7, skin, rng, 6, 0)
    # Surgical Y-scar + iron staples
    for y in range(fy + 1, fy + 9):
        px[fx + 7, y] = scar
        if y % 2 == 0:
            px[fx + 6, y] = iron_hi
            px[fx + 8, y] = iron_hi
    # Coat lapels & brass buttons
    for y in range(fy, fy + fh):
        px[fx + 3, y] = coat_hi
        px[fx + 10, y] = coat_hi
    for y in (fy + 3, fy + 7, fy + 11):
        px[fx + 2, y] = iron_hi
        px[fx + 11, y] = iron_hi
    # Back stitching
    bx, by, bw, bh = chest["back"]
    for y in range(by + 2, by + bh - 2, 2):
        px[bx + bw // 2, y] = scar
        px[bx + bw // 2 - 1, y] = coat_hi

    sh = box_uv(px, 48, 0, 16, 6, 8, coat_hi, rng, 7, 10)
    sfx, sfy, sfw, sfh = sh["front"]
    paint_rect(px, sfx + 5, sfy, 6, sfh, skin_dark, rng, 5, 0)
    # Shoulder iron rivets
    for dx in (1, 3, sfw - 4, sfw - 2):
        px[sfx + dx, sfy + 2] = iron_hi
        px[sfx + dx, sfy + 4] = iron

    belt = box_uv(px, 100, 0, 15, 3, 9, leather, rng, 6, 8)
    bfx, bfy, bfw, _ = belt["front"]
    paint_rect(px, bfx + 6, bfy, 3, 3, iron_hi, rng, 3, 6)
    px[bfx + 7, bfy + 1] = rgba(40, 44, 52)

    hem = box_uv(px, 152, 0, 15, 7, 9, tint(coat, -8), rng, 8, 8)
    # Tattered lower coat edge
    for face in ("front", "back", "s1", "s2"):
        hx, hy, hw, hh = hem[face]
        for x in range(hx, hx + hw):
            if (x * 7) % 5 == 0:
                px[x, hy + hh - 1] = rgba(0, 0, 0, 0)
                if x % 3 == 0:
                    px[x, hy + hh - 2] = rgba(0, 0, 0, 0)
            else:
                px[x, hy + hh - 1] = tint(coat, -18)

    # Row 2: head(10,10,10)@(0,32), brow(10,2,1)@(44,32), jaw(9,3,9)@(72,32),
    #        bolt_shaft(3,2,2)@(116,32), bolt_cap(2,4,4)@(132,32), staple(2,1,1)@(150,32)
    head = box_uv(px, 0, 32, 10, 10, 10, skin, rng, 8, 8)
    hfx, hfy, hfw, hfh = head["front"]
    # Flat dark stitched hair cap
    paint_rect(px, hfx, hfy, hfw, 2, rgba(28, 30, 34), rng, 4, 0)
    for x in range(hfx, hfx + hfw):
        if x % 2 == 0:
            px[x, hfy + 2] = rgba(28, 30, 34)
    # Forehead scar & staples
    for x in range(hfx + 2, hfx + 8):
        px[x, hfy + 3] = scar
    for x in (hfx + 3, hfx + 5, hfx + 7):
        px[x, hfy + 2] = iron_hi
        px[x, hfy + 4] = iron_hi
    # Deep sunken eyes with dim electric-yellow glow
    paint_rect(px, hfx + 1, hfy + 5, 3, 2, rgba(32, 36, 32))
    paint_rect(px, hfx + 6, hfy + 5, 3, 2, rgba(32, 36, 32))
    px[hfx + 2, hfy + 5] = eye
    px[hfx + 7, hfy + 5] = eye
    px[hfx + 2, hfy + 6] = rgba(164, 156, 70)
    px[hfx + 7, hfy + 6] = rgba(164, 156, 70)
    # Cheek stitches & nose
    px[hfx + 4, hfy + 6] = skin_dark
    px[hfx + 5, hfy + 6] = skin_dark
    px[hfx + 4, hfy + 7] = skin_dark
    for y in range(hfy + 7, hfy + 10):
        px[hfx + 8, y] = scar
    # Top scalp seam
    htx, hty, htw, htd = head["top"]
    paint_rect(px, htx, hty, htw, htd, rgba(28, 30, 34), rng, 4, 0)
    for x in range(htx + 1, htx + htw - 1):
        px[x, hty + 5] = scar
        if x % 2 == 0:
            px[x, hty + 4] = iron_hi
            px[x, hty + 6] = iron_hi

    box_uv(px, 44, 32, 10, 2, 1, skin_dark, rng, 5, 8)
    jaw = box_uv(px, 72, 32, 9, 3, 9, tint(skin, -8), rng, 6, 6)
    jfx, jfy, jfw, _ = jaw["front"]
    for x in range(jfx + 2, jfx + 7):
        px[x, jfy + 1] = scar
    for x in (jfx + 3, jfx + 5):
        px[x, jfy + 1] = rgba(190, 188, 170)

    box_uv(px, 116, 32, 3, 2, 2, iron, rng, 4, 8)
    bcap = box_uv(px, 132, 32, 2, 4, 4, iron_hi, rng, 4, 10)
    for face in ("front", "back", "s1", "s2"):
        cx, cy, cw, ch = bcap[face]
        if cw >= 2 and ch >= 2:
            px[cx + cw // 2, cy + ch // 2] = bolt_glow
    box_uv(px, 150, 32, 2, 1, 1, iron_hi, rng, 2, 4)

    # Row 3: upper_arm(6,10,6)@(0,64), forearm(6,9,6)@(30,64), shackle(7,2,7)@(60,64), fist(7,5,7)@(94,64), chain(1,3,2)@(128,64)
    uarm = box_uv(px, 0, 64, 6, 10, 6, coat, rng, 7, 8)
    for face in ("front", "s1", "s2"):
        ax, ay, aw, ah = uarm[face]
        paint_rect(px, ax, ay + ah - 2, aw, 2, skin_dark, rng, 4, 0)
    farm = box_uv(px, 30, 64, 6, 9, 6, skin, rng, 7, 8)
    ffx, ffy, ffw, ffh = farm["front"]
    for x in range(ffx + 1, ffx + ffw - 1):
        px[x, ffy + 4] = scar
        if x % 2 == 0:
            px[x, ffy + 3] = iron_hi
    box_uv(px, 60, 64, 7, 2, 7, iron_hi, rng, 5, 10)
    fist = box_uv(px, 94, 64, 7, 5, 7, tint(skin, -6), rng, 7, 10)
    fxf, fyf, fwf, fhf = fist["front"]
    for dx in (1, 3, 5):
        px[fxf + dx, fyf + fhf - 2] = skin_dark
        px[fxf + dx, fyf + fhf - 1] = rgba(38, 42, 36)
    box_uv(px, 128, 64, 1, 3, 2, iron, rng, 3, 4)

    # Row 4: leg(6,11,6)@(0,96), boot(7,4,9)@(30,96)
    box_uv(px, 0, 96, 6, 11, 6, rgba(44, 44, 48), rng, 7, 8)
    boot = box_uv(px, 30, 96, 7, 4, 9, rgba(30, 28, 30), rng, 5, 8)
    bxf, byf, bwf, bhf = boot["front"]
    paint_rect(px, bxf, byf + bhf - 1, bwf, 1, iron, rng, 3, 0)
    for dx in (1, 3, 5):
        px[bxf + dx, byf + 1] = iron_hi

    img.save(TEX_ENTITY / "frankenstein.png")


# ---------------------------------------------------------------------------
# 2. Werewolf (256x256)
# ---------------------------------------------------------------------------
def make_werewolf():
    rng = random.Random(202)
    img = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    px = img.load()

    fur = rgba(68, 64, 62)
    fur_dark = rgba(42, 39, 38)
    fur_hi = rgba(108, 102, 98)
    belly = rgba(96, 88, 82)
    nose = rgba(26, 22, 24)
    eye = rgba(255, 196, 46)
    eye_hi = rgba(255, 244, 168)
    mouth = rgba(124, 24, 34)
    fang = rgba(232, 226, 212)
    claw = rgba(196, 186, 174)
    scar = rgba(138, 42, 48)

    # Row 1: torso(10,11,8)@(0,0), pelvis(8,6,7)@(40,0), mane(12,6,9)@(76,0), back_spike(2,4,3)@(124,0)
    torso = box_uv(px, 0, 0, 10, 11, 8, fur, rng, 10, 8)
    tx, ty, tw, th = torso["front"]
    paint_rect(px, tx + 2, ty + 1, 6, th - 2, belly, rng, 9, 0)
    # Battle claw scar across chest
    for i in range(5):
        px[tx + 2 + i, ty + 2 + i] = scar
    box_uv(px, 40, 0, 8, 6, 7, fur_dark, rng, 9, 6)
    mane = box_uv(px, 76, 0, 12, 6, 9, fur_dark, rng, 11, 10)
    for face in ("front", "back", "s1", "s2"):
        mx, my, mw, mh = mane[face]
        for x in range(mx, mx + mw):
            if (x * 5) % 3 == 0:
                px[x, my + mh - 1] = fur_hi
    box_uv(px, 124, 0, 2, 4, 3, fur_hi, rng, 8, 8)

    # Row 2: head(9,8,9)@(0,32), snout(5,3,5)@(42,32), jaw(5,2,5)@(68,32), fang(1,2,1)@(94,32), ear(2,5,2)@(104,32)
    head = box_uv(px, 0, 32, 9, 8, 9, fur, rng, 9, 8)
    hx, hy, hw, hh = head["front"]
    # Fur cheek tufts
    paint_rect(px, hx, hy + 4, 2, 4, fur_hi, rng, 6, 0)
    paint_rect(px, hx + hw - 2, hy + 4, 2, 4, fur_hi, rng, 6, 0)
    # Fierce amber predator eyes
    paint_rect(px, hx + 1, hy + 2, 3, 2, nose)
    paint_rect(px, hx + 5, hy + 2, 3, 2, nose)
    px[hx + 2, hy + 2] = eye_hi
    px[hx + 3, hy + 3] = eye
    px[hx + 6, hy + 2] = eye_hi
    px[hx + 5, hy + 3] = eye
    # Dark brow ridge
    for x in range(hx + 1, hx + hw - 1):
        px[x, hy + 1] = fur_dark

    snout = box_uv(px, 42, 32, 5, 3, 5, tint(fur, 14), rng, 8, 8)
    sx, sy, sw, sh = snout["front"]
    paint_rect(px, sx + 1, sy, 3, 2, nose, rng, 3, 0)
    px[sx + 2, sy] = rgba(68, 60, 62)

    jaw = box_uv(px, 68, 32, 5, 2, 5, fur_dark, rng, 6, 6)
    jx, jy, jw, jh = jaw["top"]
    paint_rect(px, jx + 1, jy + 1, jw - 2, jh - 1, mouth, rng, 5, 0)

    box_uv(px, 94, 32, 1, 2, 1, fang, rng, 2, 4)
    ear = box_uv(px, 104, 32, 2, 5, 2, fur_dark, rng, 7, 6)
    ex, ey, ew, eh = ear["front"]
    paint_rect(px, ex, ey + 2, 1, 3, rgba(132, 74, 78))

    # Row 3: upper_arm(5,9,5)@(0,64), forearm(4,9,4)@(26,64), claw(1,4,1)@(48,64),
    #        thigh(5,9,6)@(58,64), shin(4,8,4)@(86,64), paw(5,2,7)@(108,64)
    box_uv(px, 0, 64, 5, 9, 5, fur, rng, 9, 8)
    box_uv(px, 26, 64, 4, 9, 4, fur_dark, rng, 9, 8)
    cuv = box_uv(px, 48, 64, 1, 4, 1, claw, rng, 4, 4)
    for face in ("front", "back", "s1", "s2"):
        cx, cy, cw, ch = cuv[face]
        px[cx, cy + ch - 1] = rgba(142, 32, 36)  # blood-tipped claws
    box_uv(px, 58, 64, 5, 9, 6, fur, rng, 9, 8)
    box_uv(px, 86, 64, 4, 8, 4, fur_dark, rng, 9, 8)
    box_uv(px, 108, 64, 5, 2, 7, fur_dark, rng, 8, 6)

    # Row 4: tail_base(3,3,7)@(0,96), tail_tip(4,4,7)@(28,96)
    box_uv(px, 0, 96, 3, 3, 7, fur_dark, rng, 9, 6)
    tt = box_uv(px, 28, 96, 4, 4, 7, fur, rng, 10, 8)
    tx, ty, tw, th = tt["back"]
    paint_rect(px, tx, ty, tw, th, fur_hi, rng, 8, 0)

    img.save(TEX_ENTITY / "werewolf.png")


# ---------------------------------------------------------------------------
# 3. Vampire Lord (256x256)
# ---------------------------------------------------------------------------
def make_vampire():
    rng = random.Random(203)
    img = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    px = img.load()

    suit = rgba(26, 24, 32)
    suit_hi = rgba(46, 42, 56)
    crimson = rgba(138, 18, 38)
    crimson_hi = rgba(202, 34, 62)
    gold = rgba(208, 174, 86)
    pale = rgba(208, 206, 214)
    hair = rgba(20, 18, 26)
    white = rgba(232, 228, 238)
    eye = rgba(238, 26, 52)

    # Row 1: torso(8,12,5)@(0,0), tailcoat(8,8,1)@(32,0), jabot(4,5,1)@(56,0),
    #        brooch(2,2,1)@(72,0), collar_back(10,6,1)@(84,0), collar_side(1,5,5)@(112,0)
    torso = box_uv(px, 0, 0, 8, 12, 5, suit, rng, 4, 8)
    tx, ty, tw, th = torso["front"]
    # Crimson waistcoat vest & gold buttons
    paint_rect(px, tx + 2, ty + 1, 4, th - 2, crimson, rng, 4, 0)
    for y in (ty + 3, ty + 6, ty + 9):
        px[tx + 3, y] = gold
        px[tx + 4, y] = gold
    # Lapel trim
    for y in range(ty, ty + th):
        px[tx + 1, y] = suit_hi
        px[tx + tw - 2, y] = suit_hi
    # Sash belt
    paint_rect(px, tx, ty + th - 2, tw, 2, tint(crimson, -20), rng, 3, 0)
    px[tx + 3, ty + th - 2] = gold
    px[tx + 4, ty + th - 2] = gold

    tc = box_uv(px, 32, 0, 8, 8, 1, suit, rng, 4, 6)
    tcx, tcy, tcw, tch = tc["back"]
    # Split swallowtail silhouette
    paint_rect(px, tcx + 3, tcy + 3, 2, 5, rgba(0, 0, 0, 0))
    for y in range(tcy, tcy + tch):
        px[tcx, y] = crimson
        px[tcx + tcw - 1, y] = crimson

    box_uv(px, 56, 0, 4, 5, 1, white, rng, 4, 6)
    brooch = box_uv(px, 72, 0, 2, 2, 1, gold, rng, 2, 6)
    bfx, bfy, _, _ = brooch["front"]
    px[bfx, bfy] = crimson_hi
    px[bfx + 1, bfy + 1] = crimson_hi

    cb = box_uv(px, 84, 0, 10, 6, 1, suit, rng, 4, 8)
    cfx, cfy, cfw, cfh = cb["front"]
    paint_rect(px, cfx + 1, cfy + 1, cfw - 2, cfh - 1, crimson, rng, 4, 0)
    for x in range(cfx, cfx + cfw):
        px[x, cfy] = gold

    cs = box_uv(px, 112, 0, 1, 5, 5, suit, rng, 4, 6)
    paint_rect(px, cs["s1"][0], cs["s1"][1], cs["s1"][2], cs["s1"][3], crimson, rng, 4, 0)

    # Row 2: cape_center(10,20,1)@(0,32), cape_wing(8,19,1)@(28,32)
    cc = box_uv(px, 0, 32, 10, 20, 1, suit, rng, 4, 6)
    paint_rect(px, cc["front"][0], cc["front"][1], cc["front"][2], cc["front"][3], crimson, rng, 6, 6)
    for x in range(cc["back"][0], cc["back"][0] + cc["back"][2]):
        px[x, cc["back"][1] + cc["back"][3] - 1] = gold if x % 2 == 0 else suit_hi

    cw = box_uv(px, 28, 32, 8, 19, 1, suit, rng, 4, 6)
    paint_rect(px, cw["front"][0], cw["front"][1], cw["front"][2], cw["front"][3], crimson_hi, rng, 6, 8)
    # Tattered bat-wing bottom scallop
    for face in ("front", "back"):
        wx, wy, ww, wh = cw[face]
        for x in range(wx, wx + ww):
            if (x - wx) in (2, 5):
                px[x, wy + wh - 1] = rgba(0, 0, 0, 0)
            elif (x - wx) in (0, ww - 1):
                px[x, wy + wh - 1] = gold

    # Row 3: head(8,8,8)@(0,64), hair_top(8,2,9)@(38,64), hair_back(8,5,2)@(78,64), fang(1,2,1)@(104,64)
    head = box_uv(px, 0, 64, 8, 8, 8, pale, rng, 4, 6)
    hx, hy, hw, hh = head["front"]
    # Widow's peak hairline
    paint_rect(px, hx, hy, hw, 1, hair)
    px[hx, hy + 1] = hair
    px[hx + hw - 1, hy + 1] = hair
    px[hx + 3, hy + 1] = hair
    px[hx + 4, hy + 1] = hair
    # Piercing crimson eyes & dark arched brows
    for x in (hx + 1, hx + 2, hx + 5, hx + 6):
        px[x, hy + 2] = hair
    px[hx + 1, hy + 3] = white
    px[hx + 2, hy + 3] = eye
    px[hx + 5, hy + 3] = eye
    px[hx + 6, hy + 3] = white
    # Thin sinister mouth
    paint_rect(px, hx + 2, hy + 6, 4, 1, rgba(96, 36, 46))
    px[hx + 3, hy + 6] = white
    px[hx + 4, hy + 6] = white

    box_uv(px, 38, 64, 8, 2, 9, hair, rng, 4, 6)
    box_uv(px, 78, 64, 8, 5, 2, hair, rng, 4, 6)
    box_uv(px, 104, 64, 1, 2, 1, white, rng, 1, 2)

    # Row 4: arm(3,12,3)@(0,96), cuff(4,2,4)@(18,96), claw(1,3,1)@(40,96), leg(4,12,4)@(50,96), boot(4,3,6)@(72,96)
    box_uv(px, 0, 96, 3, 12, 3, suit, rng, 4, 6)
    box_uv(px, 18, 96, 4, 2, 4, white, rng, 3, 4)
    box_uv(px, 40, 96, 1, 3, 1, pale, rng, 2, 4)
    box_uv(px, 50, 96, 4, 12, 4, suit_hi, rng, 4, 6)
    boot = box_uv(px, 72, 96, 4, 3, 6, rgba(16, 14, 20), rng, 3, 6)
    px[boot["front"][0] + 1, boot["front"][1] + 1] = gold
    px[boot["front"][0] + 2, boot["front"][1] + 1] = gold

    img.save(TEX_ENTITY / "vampire.png")


# ---------------------------------------------------------------------------
# 4. Ghoul (256x256)
# ---------------------------------------------------------------------------
def make_ghoul():
    rng = random.Random(204)
    img = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    px = img.load()

    flesh = rgba(114, 122, 102)
    flesh_dark = rgba(76, 84, 68)
    bone = rgba(188, 182, 162)
    rag = rgba(68, 66, 62)
    rag_dark = rgba(46, 44, 42)
    rot = rgba(62, 74, 48)
    eye = rgba(188, 224, 126)

    # Row 1: torso(8,10,6)@(0,0), rib_cage(9,5,6)@(34,0), spine(2,3,2)@(70,0), rag(8,7,6)@(84,0)
    torso = box_uv(px, 0, 0, 8, 10, 6, flesh, rng, 9, 8)
    tx, ty, tw, th = torso["front"]
    # Dark rot cavity on abdomen
    paint_rect(px, tx + 2, ty + 5, 4, 4, rot, rng, 7, 0)
    rib = box_uv(px, 34, 0, 9, 5, 6, flesh_dark, rng, 8, 6)
    rx, ry, rw, rh = rib["front"]
    for y in (ry, ry + 2, ry + 4):
        paint_rect(px, rx + 1, y, rw - 2, 1, bone, rng, 4, 0)
    for x in (rx + 4,):
        for y in range(ry, ry + rh):
            px[x, y] = bone

    box_uv(px, 70, 0, 2, 3, 2, bone, rng, 5, 6)
    rag_uv = box_uv(px, 84, 0, 8, 7, 6, rag, rng, 9, 6)
    for face in ("front", "back", "s1", "s2"):
        gx, gy, gw, gh = rag_uv[face]
        for x in range(gx, gx + gw):
            if (x * 5) % 3 == 0:
                px[x, gy + gh - 1] = rgba(0, 0, 0, 0)
                px[x, gy + gh - 2] = rag_dark

    # Row 2: head(7,7,7)@(0,32), jaw(6,3,6)@(34,32), tooth(1,2,1)@(64,32)
    head = box_uv(px, 0, 32, 7, 7, 7, flesh, rng, 9, 8)
    hx, hy, hw, hh = head["front"]
    # Hollow rotting eye sockets with sickly green pinpoint glow
    paint_rect(px, hx + 1, hy + 2, 2, 2, rgba(24, 28, 22))
    paint_rect(px, hx + 4, hy + 2, 2, 2, rgba(24, 28, 22))
    px[hx + 1, hy + 2] = eye
    px[hx + 5, hy + 2] = eye
    # Dark nasal cavity & patchy grime
    px[hx + 3, hy + 4] = rgba(36, 40, 32)
    paint_rect(px, hx + 1, hy + 5, 5, 2, rgba(44, 34, 32), rng, 5, 0)

    jaw = box_uv(px, 34, 32, 6, 3, 6, flesh_dark, rng, 8, 6)
    jx, jy, jw, jh = jaw["front"]
    paint_rect(px, jx + 1, jy, jw - 2, 1, rgba(64, 26, 28))
    box_uv(px, 64, 32, 1, 2, 1, bone, rng, 3, 4)

    # Row 3: upper_arm(3,10,3)@(0,64), forearm(3,11,3)@(18,64), claw(1,4,1)@(36,64)
    box_uv(px, 0, 64, 3, 10, 3, flesh, rng, 9, 6)
    fa = box_uv(px, 18, 64, 3, 11, 3, flesh_dark, rng, 9, 6)
    paint_rect(px, fa["front"][0], fa["front"][1] + 8, 3, 3, rot, rng, 6, 0)
    box_uv(px, 36, 64, 1, 4, 1, bone, rng, 5, 6)

    # Row 4: leg(3,10,3)@(0,96), foot(4,2,5)@(18,96)
    box_uv(px, 0, 96, 3, 10, 3, flesh_dark, rng, 9, 6)
    box_uv(px, 18, 96, 4, 2, 5, rot, rng, 8, 6)

    img.save(TEX_ENTITY / "ghoul.png")


# ---------------------------------------------------------------------------
# Item Icons (24x24 scaled crisp nearest to 48x48) + Item & Spawn Egg Models
# ---------------------------------------------------------------------------
def make_item_icon(name: str, draw_fn):
    img = Image.new("RGBA", (24, 24), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    draw_fn(d)
    img.resize((48, 48), Image.Resampling.NEAREST).save(TEX_ITEM / f"{name}.png")
    write_json(MODELS_ITEM / f"{name}.json", {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": f"solarion:item/{name}"}
    })


def draw_voltaic_bolt(d: ImageDraw.ImageDraw):
    # Heavy iron bolt with crackling cyan electric arc
    d.polygon([(5, 16), (14, 7), (17, 10), (8, 19)], fill="#586475", outline="#20252e")
    d.line([(6, 16), (14, 8)], fill="#b2c2d6", width=1)
    d.polygon([(12, 5), (16, 2), (21, 7), (18, 11)], fill="#8192a8", outline="#20252e")
    d.polygon([(14, 5), (16, 4), (19, 7), (17, 9)], fill="#d4e6f5")
    # Electric arcs
    d.line([(3, 10), (7, 11), (6, 14), (10, 13)], fill="#6fe0ff", width=1)
    d.line([(16, 14), (19, 13), (18, 17), (21, 16)], fill="#6fe0ff", width=1)
    d.point([(7, 11), (18, 13), (16, 6)], fill="#f2feff")


def draw_silvered_fang(d: ImageDraw.ImageDraw):
    # Curved razor wolf fang with silver sheen and crimson tip
    d.polygon([(7, 4), (13, 3), (17, 9), (19, 17), (16, 21), (12, 16), (8, 10)], fill="#bfc8d4", outline="#24222c")
    d.polygon([(9, 5), (12, 5), (15, 10), (16, 16), (13, 13), (10, 9)], fill="#f0f6ff")
    d.polygon([(15, 15), (19, 17), (16, 21), (14, 18)], fill="#a81d30")
    d.point([(11, 7), (14, 11), (17, 19)], fill="#ffffff")
    # Leather cord wrap at base
    d.line([(7, 5), (13, 4)], fill="#6b4432", width=2)


def draw_crimson_vial(d: ImageDraw.ImageDraw):
    # Ornate gothic glass vial filled with glowing crimson blood
    d.rectangle([10, 2, 13, 5], fill="#805038", outline="#2b1814")
    d.rectangle([8, 5, 15, 7], fill="#c8a654", outline="#382510")
    d.polygon([(9, 7), (14, 7), (19, 15), (18, 20), (14, 22), (9, 22), (5, 20), (4, 15)],
              fill="#3d2438", outline="#1a0d1c")
    d.polygon([(6, 14), (17, 14), (18, 19), (14, 21), (9, 21), (5, 19)], fill="#a8142e")
    d.polygon([(7, 15), (13, 15), (11, 20), (7, 19)], fill="#e62a4b")
    d.line([(7, 11), (6, 16), (8, 19)], fill="#ff9fb2", width=1)
    d.point([(8, 16), (11, 14)], fill="#ffe6ec")


def draw_grave_ash(d: ImageDraw.ImageDraw):
    # Eerie pale grey ash mound with spectral green-blue wisps
    d.polygon([(3, 19), (6, 13), (11, 10), (17, 12), (21, 19), (16, 21), (8, 21)],
              fill="#6f756e", outline="#292c28")
    d.polygon([(6, 16), (11, 11), (15, 14), (18, 18), (11, 19)], fill="#9ea69c")
    d.polygon([(9, 15), (12, 13), (14, 15), (11, 17)], fill="#cfd6cc")
    # Spectral soul wisps floating upward
    d.line([(8, 10), (7, 7), (9, 4)], fill="#8cd2c8", width=1)
    d.line([(15, 10), (16, 6), (14, 3)], fill="#8cd2c8", width=1)
    d.point([(9, 4), (14, 3), (12, 8)], fill="#e6fffb")


def make_spawn_egg_models():
    for name in ("frankenstein", "werewolf", "vampire", "ghoul"):
        write_json(MODELS_ITEM / f"{name}_spawn_egg.json", {
            "parent": "minecraft:item/template_spawn_egg"
        })


if __name__ == "__main__":
    make_frankenstein()
    make_werewolf()
    make_vampire()
    make_ghoul()
    make_item_icon("voltaic_bolt", draw_voltaic_bolt)
    make_item_icon("silvered_fang", draw_silvered_fang)
    make_item_icon("crimson_vial", draw_crimson_vial)
    make_item_icon("grave_ash", draw_grave_ash)
    make_spawn_egg_models()
    print("Generated Heretic Forest 256x256 entity textures, item icons, and models.")
