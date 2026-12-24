"""Generate high-detail 256x256 entity textures & emissive glow masks (exact UV match to CastleMobsClient.java)
for Dark Knight, Eima, Arcane Tome, Agra, Guapal, and Abyssal Demon.
Satarat (satarat.png / satarat_glow.png) and reward icons are kept untouched.
Run from solarion root with Pillow: python tools/castle_mobs_art.py
"""
from PIL import Image, ImageDraw
from pathlib import Path
import json
import math
import random

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/solarion"
TEX_E = ASSETS / "textures/entity"
TEX_I = ASSETS / "textures/item"
MOD_I = ASSETS / "models/item"
for p in (TEX_E, TEX_I, MOD_I):
    p.mkdir(parents=True, exist_ok=True)


def wjson(path: Path, data: dict):
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def clamp(v: int) -> int:
    return max(0, min(255, int(v)))


def rgba(h: str, a: int = 255):
    return (int(h[1:3], 16), int(h[3:5], 16), int(h[5:7], 16), a)


def tint(c, d: int):
    return (clamp(c[0] + d), clamp(c[1] + d), clamp(c[2] + d), c[3])


def mix(c1, c2, t: float):
    t = max(0.0, min(1.0, t))
    return (
        clamp(c1[0] * (1 - t) + c2[0] * t),
        clamp(c1[1] * (1 - t) + c2[1] * t),
        clamp(c1[2] * (1 - t) + c2[2] * t),
        clamp(c1[3] * (1 - t) + c2[3] * t),
    )


def rect(px, x0: int, y0: int, w: int, h: int, col, rng=None, noise: int = 0, border: int = 0):
    c = rgba(col) if isinstance(col, str) else col
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            n = rng.randint(-noise, noise) if (rng and noise > 0) else 0
            e = 0
            if border and w >= 3 and h >= 3:
                if x == x0 or y == y0:
                    e = border
                elif x == x0 + w - 1 or y == y0 + h - 1:
                    e = -border
            px[x, y] = tint(c, n + e)


def box(px, u: int, v: int, w: int, h: int, d: int, col, rng=None, noise: int = 4, bevel: int = 8):
    """Standard Mojang box UV painter matching ModelPart.Cube layout."""
    c = rgba(col) if isinstance(col, str) else col
    top = (u + d, v, w, d)
    bot = (u + d + w, v, w, d)
    s1 = (u, v + d, d, h)
    front = (u + d, v + d, w, h)
    s2 = (u + d + w, v + d, d, h)
    back = (u + 2 * d + w, v + d, w, h)
    rect(px, *top, tint(c, 12), rng, noise, bevel // 2)
    rect(px, *bot, tint(c, -18), rng, noise, 0)
    rect(px, *s1, tint(c, -5), rng, noise, bevel // 2)
    rect(px, *front, tint(c, 3), rng, noise, bevel)
    rect(px, *s2, tint(c, -7), rng, noise, bevel // 2)
    rect(px, *back, tint(c, -10), rng, noise, bevel // 2)
    return {"top": top, "bot": bot, "s1": s1, "front": front, "s2": s2, "back": back}


def paint_armor(px, uv, base, hi, sh, gold=None, rng=None, rivets=True, scratch=False):
    for name, (fx, fy, fw, fh) in uv.items():
        if name == "bot":
            rect(px, fx, fy, fw, fh, tint(sh, -6), rng, 3)
            continue
        for y in range(fh):
            ty = y / max(1, fh - 1)
            for x in range(fw):
                c = mix(hi if name == "top" else base, sh, ty * 0.55)
                if fw >= 3 and fh >= 3:
                    if x == 0 or y == 0:
                        c = mix(c, hi, 0.55)
                    elif x == fw - 1 or y == fh - 1:
                        c = mix(c, sh, 0.65)
                n = rng.randint(-4, 4) if rng else 0
                px[fx + x, fy + y] = tint(c, n)
        if rivets and fw >= 4 and fh >= 4 and name in ("front", "back", "s1", "s2"):
            for rx in (fx + 1, fx + fw - 2):
                for ry in (fy + 1, fy + fh - 2):
                    px[rx, ry] = gold if gold else hi
        if scratch and rng and fw >= 5 and fh >= 5 and name in ("front", "s1", "s2"):
            sx = fx + rng.randint(1, fw - 3)
            sy = fy + rng.randint(1, fh - 3)
            px[sx, sy] = hi
            px[sx + 1, sy + 1] = tint(hi, 12)


def paint_cloth(px, uv, base, hi, sh, rng=None, pleat_step=2, hem_col=None):
    for name, (fx, fy, fw, fh) in uv.items():
        for y in range(fh):
            ty = y / max(1, fh - 1)
            for x in range(fw):
                fold = 0.14 if (pleat_step and x % pleat_step == 0) else (-0.12 if (pleat_step and x % pleat_step == pleat_step - 1) else 0.0)
                c = mix(base, sh, ty * 0.38 - min(0.0, fold))
                if fold > 0:
                    c = mix(c, hi, 0.22)
                n = rng.randint(-3, 3) if rng else 0
                px[fx + x, fy + y] = tint(c, n)
        if hem_col and name in ("front", "back", "s1", "s2") and fh >= 3:
            for x in range(fx, fx + fw):
                px[x, fy + fh - 1] = hem_col


def paint_hair(px, uv, base, hi, sh, rng=None, taper_bottom=False, faces=("top", "back", "front", "s1", "s2")):
    for name in faces:
        fx, fy, fw, fh = uv[name]
        for x in range(fw):
            m = x % 3
            stripe = hi if m == 0 else (sh if m == 1 else base)
            for y in range(fh):
                ty = y / max(1, fh - 1)
                # Silky horizontal sheen band around upper-middle third
                sheen = max(0.0, 1.0 - abs(ty - 0.30) * 5.0)
                c = mix(stripe, hi, sheen * 0.55)
                c = mix(c, sh, ty * 0.35)
                n = rng.randint(-4, 4) if rng else 0
                px[fx + x, fy + y] = tint(c, n)
        if taper_bottom and name in ("front", "back", "s1", "s2") and fh >= 4 and fw >= 3:
            for x in range(fw):
                if (x % 3 == 0 and x != fw // 2) or (fw >= 6 and (x == 0 or x == fw - 1)):
                    px[fx + x, fy + fh - 1] = (0, 0, 0, 0)
                    if fh >= 8 and x in (0, fw - 1):
                        px[fx + x, fy + fh - 2] = (0, 0, 0, 0)


def paint_lace_hem(px, fx, fy, fw, fh, lace, shadow):
    for x in range(fx, fx + fw):
        if fh >= 2:
            px[x, fy + fh - 2] = lace if (x % 2 == 0) else shadow
        px[x, fy + fh - 1] = lace if (x % 2 == 0) else (0, 0, 0, 0)


def paint_bark(px, uv, dark, mid, hi, rng):
    for name, (fx, fy, fw, fh) in uv.items():
        for y in range(fh):
            for x in range(fw):
                ridge = ((x * 3 + y) % 5 == 0)
                fissure = ((x + (y // 2)) % 4 == 0)
                c = hi if ridge else (dark if fissure else mid)
                px[fx + x, fy + y] = tint(c, rng.randint(-6, 6))


def paint_reaper_eye(px, gx, fx, fy, fw, fh, lid, iris, glow_iris, pupil, glint):
    rect(px, fx, fy, fw, fh, lid, border=6)
    cx = fx + fw / 2.0 - 0.5
    cy = fy + fh / 2.0 - 0.5
    for y in range(fh):
        for x in range(fw):
            dx = (fx + x - cx) / max(1.0, fw * 0.45)
            dy = (fy + y - cy) / max(1.0, fh * 0.36)
            dist = dx * dx + dy * dy
            if dist <= 0.92:
                px[fx + x, fy + y] = iris
                gx[fx + x, fy + y] = glow_iris
            if dist <= 0.45:
                px[fx + x, fy + y] = tint(glow_iris, 25)
                gx[fx + x, fy + y] = tint(glow_iris, 45)
            if abs(dx) < 0.28 and abs(dy) < 0.65:
                px[fx + x, fy + y] = pupil
                gx[fx + x, fy + y] = (0, 0, 0, 0)
    # Specular glint
    if fw >= 3 and fh >= 3:
        px[fx + 1, fy + 1] = glint
        gx[fx + 1, fy + 1] = glint


def save_entity(name: str, img: Image.Image, glow: Image.Image):
    img.save(TEX_E / f"{name}.png")
    glow.save(TEX_E / f"{name}_glow.png")
    wjson(MOD_I / f"{name}_spawn_egg.json", {"parent": "minecraft:item/template_spawn_egg"})


# ---------------------------------------------------------------------------
# 1. DARK KNIGHT (broad obsidian-steel Gothic dread-knight)
# ---------------------------------------------------------------------------
def make_dark_knight():
    rng = random.Random(401)
    img, gl = Image.new("RGBA", (256, 256)), Image.new("RGBA", (256, 256))
    px, gx = img.load(), gl.load()

    steel = rgba("#302c3d")
    steel_hi = rgba("#5f5a75")
    steel_sh = rgba("#15121d")
    obsidian = rgba("#1d1826")
    obs_hi = rgba("#3d3550")
    gold = rgba("#c9993a")
    gold_hi = rgba("#f5d778")
    gold_sh = rgba("#7a581c")
    crimson = rgba("#8a112a")
    crimson_hi = rgba("#e6254a")
    crimson_glow = rgba("#ff2f55")
    horn_base = rgba("#473d4a")
    horn_hi = rgba("#7f727d")
    horn_sh = rgba("#211b24")

    # Row 1 (y=0): torso, breastplate, ridge, spine, gorget, belt, tassets, hip
    torso = box(px, 0, 0, 10, 13, 6, obsidian, rng)
    paint_armor(px, torso, obsidian, obs_hi, steel_sh, gold, rng, rivets=True)
    # Chainmail texture under torso sides
    for face in ("s1", "s2"):
        fx, fy, fw, fh = torso[face]
        for y in range(fy, fy + fh):
            for x in range(fx, fx + fw):
                px[x, y] = rgba("#464252") if ((x + y) % 2 == 0) else rgba("#221f2b")

    bp = box(px, 36, 0, 11, 7, 7, steel, rng)
    paint_armor(px, bp, steel, steel_hi, steel_sh, gold_hi, rng, rivets=True, scratch=True)
    # Engraved gilded Gothic cross on chest
    fx, fy, fw, fh = bp["front"]
    for y in range(fy, fy + fh):
        px[fx + fw // 2, y] = gold_hi
    for x in range(fx + 2, fx + fw - 2):
        px[x, fy + 2] = gold
    # Crimson border along lower cuirass
    for x in range(fx, fx + fw):
        px[x, fy + fh - 1] = gold_hi

    ridge = box(px, 76, 0, 3, 8, 1, gold, rng)
    paint_armor(px, ridge, gold, gold_hi, gold_sh, None, rng, rivets=False)
    rfx, rfy, _, rfh = ridge["front"]
    rect(px, rfx + 1, rfy + 2, 1, 3, crimson_hi)
    rect(gx, rfx + 1, rfy + 2, 1, 3, crimson_glow)

    spine = box(px, 88, 0, 4, 10, 1, steel, rng)
    paint_armor(px, spine, steel, steel_hi, steel_sh, gold, rng, rivets=True)
    for y in range(spine["back"][1] + 1, spine["back"][1] + 9, 2):
        px[spine["back"][0] + 1, y] = gold_hi
        px[spine["back"][0] + 2, y] = gold

    gorget = box(px, 102, 0, 7, 3, 6, steel, rng)
    paint_armor(px, gorget, steel, steel_hi, steel_sh, gold_hi, rng, rivets=True)
    for x in range(gorget["front"][0], gorget["front"][0] + gorget["front"][2]):
        px[x, gorget["front"][1]] = gold_hi

    belt = box(px, 132, 0, 11, 3, 7, rgba("#2e181e"), rng)
    paint_armor(px, belt, rgba("#381c22"), rgba("#5c2e36"), rgba("#1a0c10"), gold, rng, rivets=False)
    bfx, bfy, bfw, _ = belt["front"]
    rect(px, bfx + 4, bfy, 3, 3, gold_hi, border=10)
    px[bfx + 5, bfy + 1] = crimson_hi
    gx[bfx + 5, bfy + 1] = crimson_glow

    for u in (172, 186):
        tas = box(px, u, 0, 4, 6, 1, steel, rng)
        paint_armor(px, tas, steel, steel_hi, steel_sh, gold, rng, rivets=True)
        for face in ("front", "back"):
            tx, ty, tw, th = tas[face]
            rect(px, tx + 1, ty + 1, tw - 2, th - 2, crimson, rng, 3)
            px[tx + 1, ty + 2] = gold_hi
            px[tx + 2, ty + 2] = gold

    hip = box(px, 200, 0, 2, 5, 6, steel, rng)
    paint_armor(px, hip, steel, steel_hi, steel_sh, gold, rng, rivets=True)

    # Row 2 (y=32): 3-panel crimson-lined cape with gold Gothic hem
    for u, cw, ch in ((0, 10, 20), (26, 8, 19), (48, 8, 19)):
        cp = box(px, u, 32, cw, ch, 1, obsidian, rng)
        paint_cloth(px, cp, rgba("#22121f"), rgba("#3d2236"), rgba("#0e070d"), rng, pleat_step=2, hem_col=gold)
        # Rich crimson velvet inner lining on front face!
        fx, fy, fw, fh = cp["front"]
        for y in range(fh):
            for x in range(fw):
                c = mix(crimson_hi, rgba("#470815"), y / max(1, fh - 1) * 0.72)
                if x % 2 == 0:
                    c = tint(c, 10)
                px[fx + x, fy + y] = tint(c, rng.randint(-4, 4))
        for x in range(fx, fx + fw):
            px[x, fy + fh - 1] = gold_hi
            if (x - fx) in (0, fw - 1):
                px[x, fy + fh - 2] = gold
            if u == 0 and (x - fx) in (3, 4, 5, 6):
                px[x, fy + fh - 3] = crimson_hi
                gx[x, fy + fh - 3] = rgba("#ff2e55", 170)
        # Outer back gold diamond emblem on center cape
        bx, by, bw, bh = cp["back"]
        for x in range(bx, bx + bw):
            px[x, by + bh - 1] = gold_hi
            px[x, by + bh - 2] = crimson_hi
        if u == 0:
            for dx, dy in ((0, -2), (-1, -1), (1, -1), (-2, 0), (2, 0), (-1, 1), (1, 1), (0, 2)):
                px[bx + 5 + dx, by + 7 + dy] = gold_hi
            px[bx + 5, by + 7] = crimson_hi
            gx[bx + 5, by + 7] = crimson_glow

    # Row 3 (y=64): helm, visor, crest, horn_b, horn_t, plume
    helm = box(px, 0, 64, 8, 8, 8, steel, rng)
    paint_armor(px, helm, steel, steel_hi, steel_sh, gold, rng, rivets=True)
    # Recessed dark visor interior + blazing crimson eyes
    hfx, hfy, hfw, hfh = helm["front"]
    rect(px, hfx, hfy + 2, hfw, 3, rgba("#07050a"))
    rect(px, hfx + 1, hfy + 3, 2, 1, crimson_glow)
    rect(px, hfx + 5, hfy + 3, 2, 1, crimson_glow)
    rect(gx, hfx + 1, hfy + 3, 2, 1, rgba("#ff6e88"))
    rect(gx, hfx + 5, hfy + 3, 2, 1, rgba("#ff6e88"))

    visor = box(px, 36, 64, 9, 4, 5, obs_hi, rng)
    paint_armor(px, visor, steel, steel_hi, steel_sh, gold_hi, rng, rivets=True)
    vfx, vfy, vfw, vfh = visor["front"]
    rect(px, vfx + 1, vfy + 1, vfw - 2, 1, rgba("#07050a"))
    px[vfx + 2, vfy + 1] = crimson_glow
    px[vfx + 6, vfy + 1] = crimson_glow
    gx[vfx + 2, vfy + 1] = crimson_glow
    gx[vfx + 6, vfy + 1] = crimson_glow
    # Vertical breathing slits on lower visor
    for x in (vfx + 2, vfx + 4, vfx + 6):
        px[x, vfy + 3] = rgba("#09060d")
    px[vfx + 4, vfy] = gold_hi

    crest = box(px, 68, 64, 2, 3, 9, gold, rng)
    paint_armor(px, crest, gold, gold_hi, gold_sh, None, rng, rivets=False)

    hb = box(px, 94, 64, 2, 4, 2, horn_base, rng)
    paint_armor(px, hb, horn_base, horn_hi, horn_sh, gold, rng, rivets=False)
    ht = box(px, 106, 64, 2, 5, 2, horn_hi, rng)
    paint_armor(px, ht, horn_hi, rgba("#bab0b8"), horn_base, None, rng, rivets=False)

    plume = box(px, 118, 64, 2, 8, 4, crimson, rng)
    paint_hair(px, plume, crimson, crimson_hi, rgba("#470614"), rng, taper_bottom=True)

    # Row 4 (y=96): pauldrons, spike, arms, vambrace, gauntlet, buckler
    p_lo = box(px, 0, 96, 6, 5, 6, steel, rng)
    paint_armor(px, p_lo, steel, steel_hi, steel_sh, gold_hi, rng, rivets=True, scratch=True)
    for face in ("s1", "s2", "front", "back"):
        fx, fy, fw, fh = p_lo[face]
        for x in range(fx, fx + fw):
            px[x, fy + fh - 1] = gold_hi

    p_hi = box(px, 28, 96, 7, 3, 7, obsidian, rng)
    paint_armor(px, p_hi, obs_hi, steel_hi, steel_sh, gold_hi, rng, rivets=True)
    paint_armor(px, box(px, 60, 96, 2, 4, 2, steel_hi, rng), steel_hi, rgba("#9a94b0"), steel_sh, None, rng, rivets=False)
    paint_armor(px, box(px, 72, 96, 4, 6, 4, obsidian, rng), obsidian, obs_hi, steel_sh, None, rng, rivets=False)
    paint_armor(px, box(px, 92, 96, 4, 7, 4, steel, rng), steel, steel_hi, steel_sh, gold, rng, rivets=False)
    vm = box(px, 112, 96, 5, 4, 5, steel, rng)
    paint_armor(px, vm, steel, steel_hi, steel_sh, gold_hi, rng, rivets=True)
    paint_armor(px, box(px, 136, 96, 5, 3, 5, obsidian, rng), obs_hi, steel_hi, steel_sh, gold_hi, rng, rivets=True)

    bk = box(px, 160, 96, 2, 7, 6, steel, rng)
    paint_armor(px, bk, steel, steel_hi, steel_sh, gold_hi, rng, rivets=True)
    for face in ("s1", "s2"):
        fx, fy, fw, fh = bk[face]
        rect(px, fx + 1, fy + 1, fw - 2, fh - 2, crimson, rng, 3)
        px[fx + fw // 2, fy + fh // 2] = gold_hi
        gx[fx + fw // 2, fy + fh // 2] = crimson_glow

    # Row 5 (y=128): legs
    paint_armor(px, box(px, 0, 128, 4, 7, 4, obsidian, rng), obsidian, obs_hi, steel_sh, None, rng, rivets=False)
    knee = box(px, 20, 128, 5, 3, 5, steel, rng)
    paint_armor(px, knee, steel, steel_hi, steel_sh, gold_hi, rng, rivets=True)
    paint_armor(px, box(px, 44, 128, 4, 6, 5, steel, rng), steel, steel_hi, steel_sh, gold, rng, rivets=True, scratch=True)
    sab = box(px, 66, 128, 5, 3, 7, obsidian, rng)
    paint_armor(px, sab, obs_hi, steel_hi, steel_sh, gold_hi, rng, rivets=True)

    # Row 6 (y=160): greatsword
    paint_armor(px, box(px, 0, 160, 3, 3, 3, gold, rng), gold, gold_hi, gold_sh, crimson_hi, rng, rivets=False)
    paint_cloth(px, box(px, 16, 160, 2, 2, 6, crimson, rng), rgba("#591020"), rgba("#8a1c34"), rgba("#2b060f"), rng, pleat_step=2)
    paint_armor(px, box(px, 36, 160, 3, 7, 2, gold, rng), gold, gold_hi, gold_sh, None, rng, rivets=False)
    paint_armor(px, box(px, 50, 160, 7, 2, 2, gold, rng), gold, gold_hi, gold_sh, None, rng, rivets=False)
    blade = box(px, 72, 160, 2, 4, 18, rgba("#3f3a52"), rng)
    paint_armor(px, blade, rgba("#47415c"), rgba("#9d98b5"), rgba("#1c1826"), None, rng, rivets=False, scratch=True)
    # Glowing crimson fuller rune channel along both sides of greatsword blade!
    for face in ("s1", "s2"):
        fx, fy, fw, fh = blade[face]
        for x in range(fx + 2, fx + fw - 1):
            px[x, fy + 1] = crimson_hi
            px[x, fy + 2] = crimson_glow if (x % 3 == 0) else crimson
            gx[x, fy + 1] = crimson_glow
            if x % 3 == 0:
                gx[x, fy + 2] = rgba("#ff7a92")
        # Razor edge highlight
        for x in range(fx, fx + fw):
            px[x, fy] = rgba("#d2d0e3")
            px[x, fy + fh - 1] = rgba("#d2d0e3")
    btip = box(px, 116, 160, 1, 2, 6, rgba("#8d88a8"), rng)
    paint_armor(px, btip, rgba("#9b96b8"), rgba("#dedcf0"), rgba("#443f5c"), None, rng, rivets=False)
    for face in ("s1", "s2"):
        fx, fy, fw, fh = btip[face]
        for x in range(fx, fx + fw - 1):
            gx[x, fy] = rgba("#ff4f70", 190)

    save_entity("dark_knight", img, gl)


# ---------------------------------------------------------------------------
# 2. EIMA (vampire maid with sculpted 3D short bob hair & lace frills)
# ---------------------------------------------------------------------------
def make_eima():
    rng = random.Random(402)
    img, gl = Image.new("RGBA", (256, 256)), Image.new("RGBA", (256, 256))
    px, gx = img.load(), gl.load()

    dress = rgba("#1e1629")
    dress_hi = rgba("#3e2f52")
    dress_sh = rgba("#0e0a14")
    white = rgba("#f2eef7")
    lace_sh = rgba("#c9bfd6")
    crimson = rgba("#a81433")
    crimson_hi = rgba("#ed2850")
    crimson_sh = rgba("#540717")
    skin = rgba("#f2e3e8")
    skin_sh = rgba("#d4bcc4")
    blush = rgba("#e8a8b5")
    hair_base = rgba("#261a33")
    hair_hi = rgba("#5e4378")
    hair_sh = rgba("#120b1a")
    gold = rgba("#d9aa43")
    gold_hi = rgba("#fae087")
    silver = rgba("#d6e4f2")
    silver_hi = rgba("#f7fbff")
    eye_red = rgba("#f51e49")

    # Row 1 (y=0): bodice, bib, collar, neck_bow, sash, apron, bow_knot, bow_loop, ribbon_t
    bodice = box(px, 0, 0, 7, 9, 4, dress, rng)
    paint_cloth(px, bodice, dress, dress_hi, dress_sh, rng, pleat_step=2)
    # Corset crimson lacing on front
    fx, fy, fw, fh = bodice["front"]
    for y in range(fy + 3, fy + fh):
        px[fx + 2, y] = crimson_hi if (y % 2 == 0) else gold
        px[fx + 4, y] = crimson_hi if (y % 2 == 0) else gold
        px[fx + 3, y] = rgba("#471022")

    bib = box(px, 26, 0, 5, 6, 1, white, rng)
    paint_cloth(px, bib, white, rgba("#ffffff"), lace_sh, rng, pleat_step=2)
    collar = box(px, 42, 0, 8, 2, 5, white, rng)
    paint_cloth(px, collar, white, rgba("#ffffff"), lace_sh, rng, pleat_step=2)
    paint_lace_hem(px, *collar["front"], white, lace_sh)
    paint_lace_hem(px, *collar["back"], white, lace_sh)

    nbow = box(px, 72, 0, 4, 2, 1, crimson, rng)
    paint_cloth(px, nbow, crimson, crimson_hi, crimson_sh, rng, pleat_step=0)
    px[nbow["front"][0] + 1, nbow["front"][1]] = gold_hi

    sash = box(px, 86, 0, 8, 2, 5, white, rng)
    paint_cloth(px, sash, white, rgba("#ffffff"), lace_sh, rng, pleat_step=2)
    paint_cloth(px, box(px, 116, 0, 6, 8, 1, white, rng), white, rgba("#ffffff"), lace_sh, rng, pleat_step=2, hem_col=lace_sh)
    paint_lace_hem(px, *box(px, 116, 0, 6, 8, 1, white, rng)["front"], white, lace_sh)
    # Wait: redraw apron cleanly with lace border + crimson tiny heart trim
    apron = box(px, 116, 0, 6, 8, 1, white, rng)
    paint_cloth(px, apron, white, rgba("#ffffff"), lace_sh, rng, pleat_step=2)
    paint_lace_hem(px, *apron["front"], white, lace_sh)
    rect(px, apron["front"][0] + 2, apron["front"][1] + 1, 2, 1, crimson_hi)

    paint_cloth(px, box(px, 134, 0, 2, 2, 2, crimson_hi, rng), crimson_hi, rgba("#ff6e88"), crimson_sh, rng, pleat_step=0)
    bl = box(px, 146, 0, 4, 3, 2, crimson, rng)
    paint_cloth(px, bl, crimson, crimson_hi, crimson_sh, rng, pleat_step=2)
    rt = box(px, 162, 0, 2, 8, 1, crimson, rng)
    paint_cloth(px, rt, crimson, crimson_hi, crimson_sh, rng, pleat_step=0, hem_col=gold_hi)
    px[rt["back"][0], rt["back"][1] + 7] = (0, 0, 0, 0)

    # Row 2 (y=32): skirt_up, skirt_lo, petticoat
    s_up = box(px, 0, 32, 10, 4, 8, dress, rng)
    paint_cloth(px, s_up, dress, dress_hi, dress_sh, rng, pleat_step=2)
    s_lo = box(px, 40, 32, 12, 5, 10, dress, rng)
    paint_cloth(px, s_lo, dress, dress_hi, dress_sh, rng, pleat_step=2, hem_col=crimson)
    for face in ("front", "back", "s1", "s2"):
        fx, fy, fw, fh = s_lo[face]
        for x in range(fx, fx + fw):
            if x % 3 == 0:
                px[x, fy + fh - 2] = crimson_hi
            px[x, fy + fh - 1] = white if (x % 2 == 0) else crimson
    pet = box(px, 88, 32, 11, 2, 9, white, rng)
    paint_cloth(px, pet, white, rgba("#ffffff"), lace_sh, rng, pleat_step=2)
    for face in ("front", "back", "s1", "s2"):
        paint_lace_hem(px, *pet[face], white, lace_sh)

    # Row 3 (y=64): head, fang, short bob hair, lace headband
    head = box(px, 0, 64, 8, 8, 8, skin, rng, noise=2, bevel=4)
    hfx, hfy, hfw, hfh = head["front"]
    # Subtle soft blush cheeks
    px[hfx + 1, hfy + 5] = rgba("#ecc9d1")
    px[hfx + 6, hfy + 5] = rgba("#ecc9d1")
    # Hairline shadow at forehead
    for x in range(hfx, hfx + hfw):
        px[x, hfy] = hair_base
        px[x, hfy + 1] = skin_sh
    # Delicate dark lashes / arched brows
    for x in (hfx + 1, hfx + 2, hfx + 5, hfx + 6):
        px[x, hfy + 2] = hair_sh
    # Large vivid ruby vampire eyes with sclera & white specular glint
    px[hfx + 1, hfy + 3] = rgba("#fff7fa")
    px[hfx + 2, hfy + 3] = eye_red
    px[hfx + 5, hfy + 3] = eye_red
    px[hfx + 6, hfy + 3] = rgba("#fff7fa")
    px[hfx + 1, hfy + 4] = rgba("#ffe8ee")
    px[hfx + 2, hfy + 4] = rgba("#9c0826")
    px[hfx + 5, hfy + 4] = rgba("#9c0826")
    px[hfx + 6, hfy + 4] = rgba("#ffe8ee")
    gx[hfx + 2, hfy + 3] = rgba("#ff4066")
    gx[hfx + 5, hfy + 3] = rgba("#ff4066")
    # Delicate vampire smile
    px[hfx + 3, hfy + 6] = rgba("#a8384e")
    px[hfx + 4, hfy + 6] = rgba("#a8384e")

    box(px, 36, 64, 1, 1, 1, white, rng, noise=1, bevel=2)
    paint_hair(px, box(px, 44, 64, 9, 3, 9, hair_base, rng), hair_base, hair_hi, hair_sh, rng)
    bangs = box(px, 84, 64, 8, 3, 1, hair_base, rng)
    paint_hair(px, bangs, hair_base, hair_hi, hair_sh, rng, taper_bottom=True)
    # Parted side-swept gap showing pale forehead center
    bfx, bfy, _, _ = bangs["front"]
    px[bfx + 3, bfy + 2] = (0, 0, 0, 0)
    px[bfx + 4, bfy + 2] = (0, 0, 0, 0)
    paint_hair(px, box(px, 106, 64, 2, 8, 7, hair_base, rng), hair_base, hair_hi, hair_sh, rng, taper_bottom=True)
    paint_hair(px, box(px, 128, 64, 2, 2, 5, hair_base, rng), hair_base, hair_hi, hair_sh, rng)
    paint_hair(px, box(px, 146, 64, 9, 8, 3, hair_base, rng), hair_base, hair_hi, hair_sh, rng, taper_bottom=True)

    hb = box(px, 174, 64, 10, 3, 2, white, rng)
    paint_cloth(px, hb, white, rgba("#ffffff"), lace_sh, rng, pleat_step=2)
    for x in range(hb["front"][0], hb["front"][0] + hb["front"][2]):
        if x % 2 == 1:
            px[x, hb["front"][1]] = (0, 0, 0, 0)
    paint_cloth(px, box(px, 202, 64, 2, 3, 2, white, rng), white, rgba("#ffffff"), lace_sh, rng, pleat_step=2)

    # Row 4 (y=96): puffed sleeves, arms, cuffs, silver crimson daggers
    paint_cloth(px, box(px, 0, 96, 4, 4, 4, dress, rng), dress, dress_hi, dress_sh, rng, pleat_step=2, hem_col=white)
    paint_cloth(px, box(px, 20, 96, 3, 4, 3, dress, rng), dress, dress_hi, dress_sh, rng, pleat_step=0)
    paint_cloth(px, box(px, 36, 96, 3, 5, 3, dress, rng), dress, dress_hi, dress_sh, rng, pleat_step=0)
    cuff = box(px, 52, 96, 4, 2, 4, white, rng)
    paint_cloth(px, cuff, white, rgba("#ffffff"), lace_sh, rng, pleat_step=2)
    for face in ("front", "back", "s1", "s2"):
        paint_lace_hem(px, *cuff[face], white, lace_sh)

    paint_cloth(px, box(px, 72, 96, 1, 2, 2, crimson, rng), crimson, crimson_hi, crimson_sh, rng, pleat_step=0)
    paint_armor(px, box(px, 82, 96, 3, 2, 1, gold, rng), gold, gold_hi, rgba("#7a581c"), None, rng, rivets=False)
    blade = box(px, 94, 96, 1, 2, 9, silver, rng)
    paint_armor(px, blade, silver, silver_hi, rgba("#7b8aa1"), None, rng, rivets=False)
    for face in ("s1", "s2"):
        fx, fy, fw, fh = blade[face]
        for x in range(fx + 1, fx + fw - 1):
            px[x, fy + 1] = crimson_hi
            gx[x, fy + 1] = rgba("#ff7a99")

    # Row 5 (y=128): white thigh-high stockings + buckled dark heeled boots
    st = box(px, 0, 128, 3, 6, 3, white, rng)
    paint_cloth(px, st, white, rgba("#ffffff"), lace_sh, rng, pleat_step=0)
    for face in ("front", "back", "s1", "s2"):
        for x in range(st[face][0], st[face][0] + st[face][2]):
            px[x, st[face][1]] = crimson
    boot = box(px, 16, 128, 3, 4, 5, rgba("#1b1321"), rng)
    paint_armor(px, boot, rgba("#1f1626"), rgba("#493857"), rgba("#0b070e"), gold_hi, rng, rivets=False)
    for face in ("s1", "s2"):
        px[boot[face][0] + 1, boot[face][1] + 1] = gold_hi

    save_entity("eima", img, gl)


# ---------------------------------------------------------------------------
# 3. ARCANE TOME (ornate embossed leather grimoire, ruby seal, rune pages)
# ---------------------------------------------------------------------------
def make_arcane_tome():
    rng = random.Random(403)
    img, gl = Image.new("RGBA", (256, 256)), Image.new("RGBA", (256, 256))
    px, gx = img.load(), gl.load()

    leather = rgba("#2f113d")
    l_hi = rgba("#5a2770")
    l_sh = rgba("#15051c")
    gold = rgba("#d9a938")
    gold_hi = rgba("#ffe894")
    gold_sh = rgba("#7d5814")
    ruby = rgba("#e61c4e")
    ruby_glow = rgba("#ff4f78")
    violet_glow = rgba("#be6bff")
    parch = rgba("#f2e6cf")
    parch_sh = rgba("#c4b190")
    ink = rgba("#47176b")

    # Row 1 (y=0): spine, ribs, bookmark ribbons, tassels, floating crystal, halo ring
    spine = box(px, 0, 0, 4, 12, 3, leather, rng)
    paint_cloth(px, spine, leather, l_hi, l_sh, rng, pleat_step=2)
    paint_armor(px, box(px, 18, 0, 5, 1, 4, gold, rng), gold, gold_hi, gold_sh, None, rng, rivets=False)
    paint_cloth(px, box(px, 40, 0, 1, 8, 1, ruby, rng), ruby, ruby_glow, rgba("#6b0820"), rng, pleat_step=0)
    paint_cloth(px, box(px, 48, 0, 1, 6, 1, ruby, rng), ruby, ruby_glow, rgba("#6b0820"), rng, pleat_step=0)
    paint_armor(px, box(px, 56, 0, 2, 2, 1, gold, rng), gold, gold_hi, gold_sh, None, rng, rivets=False)
    cr = box(px, 66, 0, 3, 3, 3, violet_glow, rng)
    for face, (fx, fy, fw, fh) in cr.items():
        rect(px, fx, fy, fw, fh, violet_glow, border=16)
        rect(gx, fx, fy, fw, fh, rgba("#dc9eff"))
        px[fx + 1, fy + 1] = rgba("#ffffff")
        gx[fx + 1, fy + 1] = rgba("#ffffff")
    ring = box(px, 82, 0, 5, 1, 5, gold, rng)
    paint_armor(px, ring, gold, gold_hi, gold_sh, None, rng, rivets=False)
    for face in ("top", "bot"):
        fx, fy, fw, fh = ring[face]
        rect(px, fx + 1, fy + 1, fw - 2, fh - 2, (0, 0, 0, 0))
        gx[fx, fy] = rgba("#c875ff")
        gx[fx + 4, fy] = rgba("#c875ff")
        gx[fx, fy + 4] = rgba("#c875ff")
        gx[fx + 4, fy + 4] = rgba("#c875ff")

    # Row 2 (y=32): embossed leather covers, corner filigree, sealing medallion, chain
    cov = box(px, 0, 32, 2, 12, 9, leather, rng)
    paint_armor(px, cov, leather, l_hi, l_sh, gold_hi, rng, rivets=True)
    for face in ("s1", "s2"):
        fx, fy, fw, fh = cov[face]
        # Gold embossed inner frame
        for x in range(fx + 1, fx + fw - 1):
            px[x, fy + 1] = gold
            px[x, fy + fh - 2] = gold
        for y in range(fy + 1, fy + fh - 1):
            px[fx + 1, y] = gold
            px[fx + fw - 2, y] = gold
        # Corner ruby inlays
        for rx, ry in ((fx + 1, fy + 1), (fx + fw - 2, fy + 1), (fx + 1, fy + fh - 2), (fx + fw - 2, fy + fh - 2)):
            px[rx, ry] = ruby
            gx[rx, ry] = ruby_glow

    cn = box(px, 26, 32, 3, 3, 3, gold, rng)
    paint_armor(px, cn, gold, gold_hi, gold_sh, ruby, rng, rivets=True)

    seal = box(px, 42, 32, 1, 5, 5, gold, rng)
    paint_armor(px, seal, gold, gold_hi, gold_sh, None, rng, rivets=False)
    for face in ("s1", "s2"):
        fx, fy, fw, fh = seal[face]
        rect(px, fx + 1, fy + 1, 3, 3, ruby, border=12)
        px[fx + 2, fy + 2] = rgba("#ffd4df")
        rect(gx, fx + 1, fy + 1, 3, 3, ruby_glow)
        gx[fx + 2, fy + 2] = rgba("#ffe6ed")

    ch = box(px, 58, 32, 1, 1, 7, gold_hi, rng)
    for face, (fx, fy, fw, fh) in ch.items():
        for x in range(fx, fx + fw):
            px[x, fy] = gold_hi if (x % 2 == 0) else gold_sh

    # Row 3 (y=64): 3 layered illuminated parchment pages with arcane circles & script!
    for idx, u in enumerate((0, 22, 44)):
        pg = box(px, u, 64, 1, 10, 8, parch, rng)
        paint_cloth(px, pg, parch, rgba("#fff9ed"), parch_sh, rng, pleat_step=0)
        for face in ("s1", "s2"):
            fx, fy, fw, fh = pg[face]
            # Arcane circle motif or calligraphy rows
            if idx == 1:
                # Glowing purple magic circle
                pts = [(2, 2), (3, 1), (4, 1), (5, 2), (6, 3), (6, 4), (6, 5), (5, 6),
                       (4, 7), (3, 7), (2, 6), (1, 5), (1, 4), (1, 3), (3, 3), (4, 4), (3, 5)]
                for dx, dy in pts:
                    if dx < fw and dy < fh:
                        px[fx + dx, fy + dy] = rgba("#9c3bff")
                        gx[fx + dx, fy + dy] = violet_glow
            else:
                for py in range(fy + 1, fy + fh - 1, 2):
                    for x in range(fx + 1, fx + fw - 1):
                        if (x + py + idx) % 4 != 0:
                            px[x, py] = ink
                            if (x + py) % 3 == 0:
                                gx[x, py] = violet_glow if idx == 0 else ruby_glow
                # Illuminated drop-cap rune
                rect(px, fx + 1, fy + 1, 2, 2, ruby)
                rect(gx, fx + 1, fy + 1, 2, 2, ruby_glow)

    save_entity("arcane_tome", img, gl)


# ---------------------------------------------------------------------------
# 4. AGRA (Gothic witch, sculpted 3D cascading long hair, twisted black-branch orb staff)
# ---------------------------------------------------------------------------
def make_agra():
    rng = random.Random(404)
    img, gl = Image.new("RGBA", (256, 256)), Image.new("RGBA", (256, 256))
    px, gx = img.load(), gl.load()

    robe = rgba("#261233")
    robe_hi = rgba("#4e2866")
    robe_sh = rgba("#110718")
    crimson = rgba("#9e1133")
    crimson_hi = rgba("#e8234d")
    crimson_glow = rgba("#ff2e58")
    gold = rgba("#d9a93b")
    gold_hi = rgba("#ffe28a")
    skin = rgba("#f0e3ea")
    skin_sh = rgba("#ccb7c4")
    hair_base = rgba("#1c112b")
    hair_hi = rgba("#543678")
    hair_sh = rgba("#0c0614")
    bark_dark = rgba("#0c080f")
    bark_mid = rgba("#1e1524")
    bark_hi = rgba("#3d2d45")

    # Row 1 (y=0): bodice, capelet, brooch, sash, stole, boot_tip, cloak
    bod = box(px, 0, 0, 8, 10, 5, robe, rng)
    paint_cloth(px, bod, robe, robe_hi, robe_sh, rng, pleat_step=2)
    fx, fy, fw, fh = bod["front"]
    rect(px, fx + 2, fy + 1, 4, fh - 1, crimson, rng, 3)
    for y in range(fy + 1, fy + fh, 2):
        px[fx + 3, y] = gold_hi
        px[fx + 4, y] = gold

    cap = box(px, 30, 0, 12, 4, 7, robe, rng)
    paint_cloth(px, cap, rgba("#331338"), rgba("#612669"), robe_sh, rng, pleat_step=2, hem_col=gold_hi)
    for face in ("front", "back", "s1", "s2"):
        cfx, cfy, cfw, cfh = cap[face]
        for x in range(cfx, cfx + cfw):
            if (x - cfx) % 2 == 0:
                px[x, cfy + cfh - 2] = crimson_hi

    br = box(px, 72, 0, 2, 2, 1, gold_hi, rng)
    px[br["front"][0], br["front"][1]] = crimson_hi
    gx[br["front"][0], br["front"][1]] = crimson_glow
    px[br["front"][0] + 1, br["front"][1] + 1] = crimson_glow
    gx[br["front"][0] + 1, br["front"][1] + 1] = rgba("#ff8fa6")

    paint_cloth(px, box(px, 82, 0, 9, 2, 6, crimson, rng), crimson, crimson_hi, rgba("#470618"), rng, pleat_step=0, hem_col=gold_hi)
    stole = box(px, 116, 0, 4, 10, 1, crimson, rng)
    paint_cloth(px, stole, crimson, crimson_hi, rgba("#470618"), rng, pleat_step=0, hem_col=gold_hi)
    sfx, sfy, sfw, sfh = stole["front"]
    for y in range(sfy + 1, sfy + sfh - 1, 2):
        px[sfx + 1, y] = gold_hi
        px[sfx + 2, y] = gold
        gx[sfx + 1, y] = rgba("#ff4d70", 140)

    paint_armor(px, box(px, 130, 0, 3, 3, 5, rgba("#1a0e1f"), rng), rgba("#1a0e1f"), rgba("#42254d"), rgba("#09040b"), gold, rng, rivets=False)

    clk = box(px, 150, 0, 10, 16, 1, robe, rng)
    paint_cloth(px, clk, robe, robe_hi, robe_sh, rng, pleat_step=2, hem_col=gold)
    paint_cloth(px, {"front": clk["front"]}, crimson, crimson_hi, rgba("#4a0717"), rng, pleat_step=2, hem_col=gold_hi)
    bx, by, bw, bh = clk["back"]
    for x in range(bx, bx + bw):
        if x % 2 == 0:
            px[x, by + bh - 2] = crimson_hi
            px[x, by + bh - 1] = gold_hi

    # Row 2 (y=32): tiered flowing witch skirt
    paint_cloth(px, box(px, 0, 32, 10, 6, 8, robe, rng), robe, robe_hi, robe_sh, rng, pleat_step=2, hem_col=crimson)
    sl = box(px, 40, 32, 12, 7, 10, robe, rng)
    paint_cloth(px, sl, rgba("#1e0d29"), robe_hi, robe_sh, rng, pleat_step=2, hem_col=gold_hi)
    for face in ("front", "back", "s1", "s2"):
        fx, fy, fw, fh = sl[face]
        for x in range(fx, fx + fw):
            if x % 2 == 0:
                px[x, fy + fh - 2] = crimson_hi
                px[x, fy + fh - 3] = gold

    # Row 3 (y=64): refined pale witch face + sculpted 3D LONG FLOWING HAIR
    head = box(px, 0, 64, 8, 8, 8, skin, rng, noise=2, bevel=4)
    hfx, hfy, hfw, _ = head["front"]
    for x in range(hfx, hfx + hfw):
        px[x, hfy] = hair_base
        px[x, hfy + 1] = skin_sh
    # Sharp dark arched brows & sultry lashes
    for x in (hfx + 1, hfx + 2, hfx + 5, hfx + 6):
        px[x, hfy + 2] = hair_sh
    # Refined aristocratic glowing crimson-violet eyes with crisp sclera
    px[hfx + 1, hfy + 3] = rgba("#fff2f7")
    px[hfx + 2, hfy + 3] = crimson_hi
    px[hfx + 5, hfy + 3] = crimson_hi
    px[hfx + 6, hfy + 3] = rgba("#fff2f7")
    px[hfx + 1, hfy + 4] = rgba("#ebd4df")
    px[hfx + 2, hfy + 4] = rgba("#7d0e2f")
    px[hfx + 5, hfy + 4] = rgba("#7d0e2f")
    px[hfx + 6, hfy + 4] = rgba("#ebd4df")
    gx[hfx + 2, hfy + 3] = crimson_glow
    gx[hfx + 5, hfy + 3] = crimson_glow
    # Subtle cheekbones & refined plum smirk
    px[hfx + 1, hfy + 5] = rgba("#dec4d2")
    px[hfx + 6, hfy + 5] = rgba("#dec4d2")
    px[hfx + 3, hfy + 6] = rgba("#7d1c3c")
    px[hfx + 4, hfy + 6] = rgba("#631430")
    px[hfx + 5, hfy + 6] = rgba("#a64b65")

    paint_hair(px, box(px, 36, 64, 9, 2, 9, hair_base, rng), hair_base, hair_hi, hair_sh, rng)
    bangs = box(px, 76, 64, 8, 3, 1, hair_base, rng)
    paint_hair(px, bangs, hair_base, hair_hi, hair_sh, rng, taper_bottom=True)
    paint_hair(px, box(px, 98, 64, 2, 13, 3, hair_base, rng), hair_base, hair_hi, hair_sh, rng, taper_bottom=True)
    paint_hair(px, box(px, 112, 64, 2, 10, 4, hair_base, rng), hair_base, hair_hi, hair_sh, rng, taper_bottom=True)
    paint_hair(px, box(px, 128, 64, 9, 12, 3, hair_base, rng), hair_base, hair_hi, hair_sh, rng)
    paint_hair(px, box(px, 156, 64, 8, 10, 2, hair_base, rng), hair_base, hair_hi, hair_sh, rng, taper_bottom=True)

    # Row 4 (y=96): wide Gothic witch hat + crimson ribbon + gold buckle
    brim = box(px, 0, 96, 15, 2, 15, robe, rng)
    paint_cloth(px, brim, rgba("#1e0e29"), robe_hi, robe_sh, rng, pleat_step=3, hem_col=gold)
    # Glowing faint sigil dots under brim!
    for face in ("bot",):
        fx, fy, fw, fh = brim[face]
        for dx, dy in ((2, 7), (12, 7), (7, 2), (7, 12), (4, 4), (10, 10), (4, 10), (10, 4)):
            px[fx + dx, fy + dy] = gold_hi
            gx[fx + dx, fy + dy] = rgba("#ff4d73", 150)

    band = box(px, 64, 96, 9, 2, 9, crimson, rng)
    paint_cloth(px, band, crimson, crimson_hi, rgba("#470618"), rng, pleat_step=0)
    rect(px, band["front"][0] + 3, band["front"][1], 3, 2, gold_hi, border=10)
    px[band["front"][0] + 4, band["front"][1]] = crimson_hi

    paint_cloth(px, box(px, 104, 96, 8, 5, 8, robe, rng), robe, robe_hi, robe_sh, rng, pleat_step=2)
    paint_cloth(px, box(px, 140, 96, 6, 6, 6, robe, rng), robe, robe_hi, robe_sh, rng, pleat_step=2)
    paint_cloth(px, box(px, 168, 96, 4, 6, 4, robe, rng), robe, robe_hi, robe_sh, rng, pleat_step=2)
    paint_cloth(px, box(px, 188, 96, 2, 8, 1, crimson, rng), crimson, crimson_hi, rgba("#470618"), rng, pleat_step=0, hem_col=gold_hi)

    # Row 5 (y=128): sleeves, bell cuffs, gnarled black branch staff & glowing crimson orb
    paint_cloth(px, box(px, 0, 128, 3, 5, 3, robe, rng), robe, robe_hi, robe_sh, rng, pleat_step=0)
    paint_cloth(px, box(px, 16, 128, 3, 5, 3, robe, rng), robe, robe_hi, robe_sh, rng, pleat_step=0)
    bc = box(px, 32, 128, 5, 5, 5, robe, rng)
    paint_cloth(px, bc, robe, robe_hi, robe_sh, rng, pleat_step=2, hem_col=gold_hi)
    for face in ("front", "back", "s1", "s2"):
        for x in range(bc[face][0], bc[face][0] + bc[face][2]):
            if x % 2 == 0:
                px[x, bc[face][1] + bc[face][3] - 2] = crimson_hi

    paint_bark(px, box(px, 56, 128, 2, 16, 2, bark_mid, rng), bark_dark, bark_mid, bark_hi, rng)
    paint_cloth(px, box(px, 68, 128, 3, 4, 3, crimson, rng), crimson, crimson_hi, rgba("#4a0717"), rng, pleat_step=2, hem_col=gold_hi)
    paint_bark(px, box(px, 84, 128, 2, 10, 2, bark_mid, rng), bark_dark, bark_mid, bark_hi, rng)
    paint_bark(px, box(px, 96, 128, 2, 6, 2, bark_mid, rng), bark_dark, bark_mid, bark_hi, rng)
    paint_bark(px, box(px, 108, 128, 2, 6, 2, bark_mid, rng), bark_dark, bark_mid, bark_hi, rng)
    paint_bark(px, box(px, 120, 128, 3, 2, 2, bark_mid, rng), bark_dark, bark_mid, bark_hi, rng)
    paint_bark(px, box(px, 134, 128, 4, 2, 2, bark_mid, rng), bark_dark, bark_mid, bark_hi, rng)

    orb = box(px, 150, 128, 4, 4, 4, crimson_hi, rng)
    for face, (fx, fy, fw, fh) in orb.items():
        rect(px, fx, fy, fw, fh, crimson_hi, rng, 4, border=16)
        rect(px, fx + 1, fy + 1, 2, 2, rgba("#ff6b86"))
        px[fx + 1, fy + 1] = rgba("#fff0f3")
        rect(gx, fx, fy, fw, fh, crimson_glow)
        rect(gx, fx + 1, fy + 1, 2, 2, rgba("#ffb8c6"))

    save_entity("agra", img, gl)


# ---------------------------------------------------------------------------
# 5. GUAPAL (legless Grim Reaper, hollow deep hood, purple-eye colossal scythe)
# ---------------------------------------------------------------------------
def make_guapal():
    rng = random.Random(406)
    img, gl = Image.new("RGBA", (256, 256)), Image.new("RGBA", (256, 256))
    px, gx = img.load(), gl.load()

    cloak = rgba("#15111e")
    cloak_hi = rgba("#33294a")
    cloak_sh = rgba("#08060c")
    trim = rgba("#543f73")
    purple = rgba("#a842f5")
    purple_hi = rgba("#df9eff")
    purple_dark = rgba("#3d165e")
    bone = rgba("#cfc7d4")
    bone_sh = rgba("#787180")
    iron = rgba("#342d40")
    iron_hi = rgba("#786d8c")

    # Row 1 (y=0): torso (with ghostly ribcage glimpse), mantle, shawl, chained belt, wraith core
    tor = box(px, 0, 0, 10, 13, 6, cloak, rng)
    paint_cloth(px, tor, cloak, cloak_hi, cloak_sh, rng, pleat_step=2)
    fx, fy, fw, fh = tor["front"]
    # Subtle spectral ribcage peeking from deep shadow folds
    for ry in (fy + 2, fy + 4, fy + 6):
        for rx in (fx + 2, fx + 3, fx + 6, fx + 7):
            px[rx, ry] = bone_sh
    px[fx + 4, fy + 2] = bone
    px[fx + 5, fy + 2] = bone
    # Glowing tiny soul core between ribs
    rect(px, fx + 4, fy + 4, 2, 2, purple)
    rect(gx, fx + 4, fy + 4, 2, 2, purple_hi)

    mant = box(px, 36, 0, 14, 5, 8, cloak, rng)
    paint_cloth(px, mant, rgba("#1b1526"), cloak_hi, cloak_sh, rng, pleat_step=2, hem_col=trim)
    for face in ("front", "back", "s1", "s2"):
        mfx, mfy, mfw, mfh = mant[face]
        for x in range(mfx, mfx + mfw):
            if (x - mfx) % 3 == 0:
                px[x, mfy + mfh - 1] = purple_dark
                if face == "back":
                    gx[x, mfy + mfh - 1] = rgba("#9c42f5", 130)

    shawl = box(px, 84, 0, 4, 6, 1, rgba("#1b1526"), rng)
    paint_cloth(px, shawl, rgba("#1b1526"), cloak_hi, cloak_sh, rng, pleat_step=2, hem_col=trim)
    # Jagged tattered tips
    for face in ("front", "back"):
        px[shawl[face][0], shawl[face][1] + 5] = (0, 0, 0, 0)
        px[shawl[face][0] + 3, shawl[face][1] + 5] = (0, 0, 0, 0)

    belt = box(px, 98, 0, 10, 2, 7, iron, rng)
    paint_armor(px, belt, iron, iron_hi, cloak_sh, trim, rng, rivets=True)
    for x in range(belt["front"][0] + 1, belt["front"][0] + 9, 2):
        px[x, belt["front"][1]] = iron_hi
    px[belt["front"][0] + 4, belt["front"][1]] = purple
    gx[belt["front"][0] + 4, belt["front"][1]] = purple_hi

    core = box(px, 136, 0, 7, 5, 4, cloak_sh, rng)
    paint_cloth(px, core, rgba("#0b0812"), rgba("#211930"), rgba("#030205"), rng, pleat_step=2)

    # Row 2 (y=32): 6 staggered jagged floating tattered cloak strips (alpha-frayed!)
    for u, tw, th in ((0, 3, 10), (12, 4, 12), (26, 3, 9), (38, 4, 15), (52, 5, 17), (68, 4, 13)):
        t = box(px, u, 32, tw, th, 1, cloak, rng)
        paint_cloth(px, t, cloak, cloak_hi, cloak_sh, rng, pleat_step=2)
        for face in ("front", "back"):
            tfx, tfy, tfw, tfh = t[face]
            for y in range(tfh):
                if y >= tfh - 3:
                    for x in range(tfw):
                        if (x + y + u) % 2 == 0 and y >= tfh - 2:
                            px[tfx + x, tfy + y] = (0, 0, 0, 0)
                        elif (x == 0 or x == tfw - 1) and y == tfh - 3:
                            px[tfx + x, tfy + y] = (0, 0, 0, 0)
                        else:
                            px[tfx + x, tfy + y] = mix(trim, purple, 0.35)
                            if (x + u) % 3 == 0:
                                gx[tfx + x, tfy + y] = rgba("#b464ff", 145)

    # Row 3 (y=64): hollow 3D deep cathedral hood + void face with glowing purple eyes
    for u, hw, hh, hd in ((0, 2, 10, 10), (28, 10, 2, 10), (72, 10, 10, 3), (102, 12, 3, 3)):
        hv = box(px, u, 64, hw, hh, hd, cloak, rng)
        paint_cloth(px, hv, rgba("#14101c"), cloak_hi, cloak_sh, rng, pleat_step=2, hem_col=trim)
    # Recessed inner abyssal void face with piercing glowing violet eyes + faint skull grin
    vf = box(px, 136, 64, 7, 8, 6, rgba("#030205"), rng, noise=1, bevel=0)
    vfx, vfy, vfw, vfh = vf["front"]
    rect(px, vfx, vfy, vfw, vfh, rgba("#030205"))
    # Piercing glowing violet eyes inside hood shadow
    rect(px, vfx + 1, vfy + 3, 2, 1, purple_hi)
    rect(px, vfx + 4, vfy + 3, 2, 1, purple_hi)
    rect(gx, vfx + 1, vfy + 3, 2, 1, purple_hi)
    rect(gx, vfx + 4, vfy + 3, 2, 1, purple_hi)
    px[vfx + 1, vfy + 3] = rgba("#ffffff")
    px[vfx + 5, vfy + 3] = rgba("#ffffff")
    gx[vfx + 1, vfy + 3] = rgba("#ffffff")
    gx[vfx + 5, vfy + 3] = rgba("#ffffff")
    # Faint skeletal chin/teeth glimpse
    for x in (vfx + 2, vfx + 3, vfx + 4):
        px[x, vfy + 6] = rgba("#544c5e")

    paint_cloth(px, box(px, 166, 64, 7, 6, 8, cloak, rng), cloak, cloak_hi, cloak_sh, rng, pleat_step=2, hem_col=trim)
    paint_cloth(px, box(px, 200, 64, 4, 4, 6, cloak_sh, rng), rgba("#100c17"), cloak_hi, cloak_sh, rng, pleat_step=2)

    # Row 4 (y=96): sleeves, bell cuffs, bone claws
    paint_cloth(px, box(px, 0, 96, 4, 7, 4, cloak, rng), cloak, cloak_hi, cloak_sh, rng, pleat_step=2)
    paint_cloth(px, box(px, 20, 96, 4, 6, 4, cloak, rng), cloak, cloak_hi, cloak_sh, rng, pleat_step=2)
    bell = box(px, 40, 96, 5, 7, 6, cloak, rng)
    paint_cloth(px, bell, rgba("#1b1426"), cloak_hi, cloak_sh, rng, pleat_step=2, hem_col=trim)
    for face in ("front", "back", "s1", "s2"):
        px[bell[face][0] + 1, bell[face][1] + 6] = (0, 0, 0, 0)
        px[bell[face][0] + 3, bell[face][1] + 6] = (0, 0, 0, 0)
    paint_armor(px, box(px, 66, 96, 1, 3, 1, bone, rng), bone, rgba("#f2edf7"), bone_sh, None, rng, rivets=False)

    # Row 5 (y=128): colossal Grim Scythe + vivid PURPLE EYE collar + curved crescent blade
    shaft = box(px, 0, 128, 2, 34, 2, iron, rng)
    paint_armor(px, shaft, rgba("#282036"), rgba("#5e4d7a"), rgba("#120d1a"), None, rng, rivets=False)
    for face in ("front", "back", "s1", "s2"):
        fx, fy, fw, fh = shaft[face]
        for y in range(fy + 2, fy + fh - 2, 5):
            for x in range(fx, fx + fw):
                px[x, y] = trim

    paint_armor(px, box(px, 14, 128, 3, 4, 3, iron_hi, rng), iron, iron_hi, cloak_sh, purple_hi, rng, rivets=True)

    ec = box(px, 30, 128, 5, 6, 4, iron, rng)
    paint_armor(px, ec, iron, iron_hi, cloak_sh, trim, rng, rivets=True)
    # Paint the iconic vivid glowing PURPLE EYE on ALL vertical faces!
    for face in ("front", "back", "s1", "s2"):
        paint_reaper_eye(px, gx, *ec[face], rgba("#261a36"), purple, purple_hi, rgba("#0a0312"), rgba("#ffffff"))

    # 3-segment sweeping razor crescent blade with radiant violet rune edge!
    for u, bw, bh, bd in ((52, 1, 6, 10), (78, 1, 5, 9), (102, 1, 6, 4)):
        bl = box(px, u, 128, bw, bh, bd, rgba("#382354"), rng)
        paint_armor(px, bl, rgba("#3e285e"), rgba("#875ec2"), rgba("#170d26"), None, rng, rivets=False, scratch=True)
        for face in ("s1", "s2"):
            fx, fy, fw, fh = bl[face]
            # Glowing razor underside edge
            for x in range(fx, fx + fw):
                px[x, fy + fh - 1] = purple_hi
                px[x, fy + fh - 2] = purple
                gx[x, fy + fh - 1] = purple_hi
                if x % 2 == 0:
                    gx[x, fy + fh - 2] = purple
            # Arcane runes etched on flat blade
            for x in range(fx + 1, fx + fw - 1, 3):
                if fy + 1 < fy + fh - 2:
                    px[x, fy + 1] = purple_hi
                    gx[x, fy + 1] = rgba("#c875ff", 190)

    paint_armor(px, box(px, 116, 128, 1, 8, 1, iron_hi, rng), iron_hi, rgba("#b6abc9"), iron, None, rng, rivets=False)
    paint_armor(px, box(px, 126, 128, 2, 2, 2, purple, rng), purple, purple_hi, purple_dark, None, rng, rivets=False)
    for face in ("front", "back", "s1", "s2"):
        gx[box(px, 126, 128, 2, 2, 2, purple, rng)[face][0], box(px, 126, 128, 2, 2, 2, purple, rng)[face][1]] = purple_hi

    save_entity("guapal", img, gl)


# ---------------------------------------------------------------------------
# 6. ABYSSAL DEMON (colossal archdemon, magma heart, ridged horns, veined wings)
# ---------------------------------------------------------------------------
def make_abyssal_demon():
    rng = random.Random(407)
    img, gl = Image.new("RGBA", (256, 256)), Image.new("RGBA", (256, 256))
    px, gx = img.load(), gl.load()

    skin = rgba("#3d121d")
    skin_hi = rgba("#702435")
    skin_sh = rgba("#1c060c")
    obs = rgba("#1d161f")
    obs_hi = rgba("#423342")
    bone = rgba("#826f68")
    bone_hi = rgba("#c4b2a9")
    bone_sh = rgba("#3d312e")
    magma = rgba("#ff481f")
    magma_hi = rgba("#ffe27a")
    iron = rgba("#403a40")
    iron_hi = rgba("#877d82")

    # Row 1 (y=0): muscular chest, magma heart core, pec plates, spine spikes, pelvis, belt, loincloth, shoulder ridges
    ch = box(px, 0, 0, 14, 14, 9, skin, rng)
    paint_armor(px, ch, skin, skin_hi, skin_sh, None, rng, rivets=False)
    # Anatomical abs & glowing lava fissures radiating from heart core
    fx, fy, fw, fh = ch["front"]
    for y in range(fy + 8, fy + fh - 1, 2):
        for x in range(fx + 3, fx + fw - 3):
            px[x, y] = skin_sh if (x == fx + fw // 2) else skin_hi
    for dx, dy in ((-4, 4), (-3, 5), (4, 4), (3, 5), (-2, 8), (2, 8), (0, 9)):
        px[fx + 7 + dx, fy + dy] = magma
        gx[fx + 7 + dx, fy + dy] = magma
    # Back muscle ridges & molten crack
    bx, by, bw, bh = ch["back"]
    for y in range(by + 2, by + bh - 2, 2):
        px[bx + 6, y] = magma
        px[bx + 7, y] = magma
        gx[bx + 6, y] = rgba("#ff5524", 190)

    hc = box(px, 52, 0, 6, 6, 2, obs, rng)
    paint_armor(px, hc, obs, obs_hi, skin_sh, None, rng, rivets=False)
    hfx, hfy, hfw, hfh = hc["front"]
    rect(px, hfx + 1, hfy + 1, 4, 4, magma)
    rect(px, hfx + 2, hfy + 2, 2, 2, magma_hi)
    rect(gx, hfx + 1, hfy + 1, 4, 4, magma)
    rect(gx, hfx + 2, hfy + 2, 2, 2, magma_hi)
    for cx, cy in ((hfx, hfy + 2), (hfx + 5, hfy + 3), (hfx + 2, hfy), (hfx + 3, hfy + 5)):
        px[cx, cy] = magma
        gx[cx, cy] = magma

    pec = box(px, 72, 0, 5, 6, 1, skin_hi, rng)
    paint_armor(px, pec, skin_hi, rgba("#8f3246"), skin_sh, None, rng, rivets=False)
    paint_armor(px, box(px, 88, 0, 2, 4, 3, obs, rng), obs, bone, skin_sh, None, rng, rivets=False)
    paint_armor(px, box(px, 102, 0, 11, 6, 7, skin_sh, rng), skin_sh, skin, rgba("#0d0306"), None, rng, rivets=False)

    belt = box(px, 142, 0, 12, 3, 8, iron, rng)
    paint_armor(px, belt, iron, iron_hi, obs, rgba("#d99c38"), rng, rivets=True)
    rect(px, belt["front"][0] + 4, belt["front"][1], 4, 3, rgba("#d9a23b"), border=10)
    px[belt["front"][0] + 5, belt["front"][1] + 1] = magma
    gx[belt["front"][0] + 5, belt["front"][1] + 1] = magma_hi

    loin = box(px, 186, 0, 5, 7, 1, rgba("#5c0f22"), rng)
    paint_cloth(px, loin, rgba("#5c0f22"), rgba("#8f1b36"), rgba("#21040b"), rng, pleat_step=2, hem_col=rgba("#d9a23b"))
    for face in ("front", "back"):
        px[loin[face][0], loin[face][1] + 6] = (0, 0, 0, 0)
        px[loin[face][0] + 4, loin[face][1] + 6] = (0, 0, 0, 0)

    paint_armor(px, box(px, 202, 0, 5, 4, 6, obs, rng), obs, bone, skin_sh, None, rng, rivets=False)

    # Row 2 (y=32): tail, barb, arms, spiked bracers, fists, claws
    paint_armor(px, box(px, 0, 32, 3, 3, 8, skin, rng), skin, skin_hi, skin_sh, None, rng, rivets=False)
    paint_armor(px, box(px, 26, 32, 2, 2, 8, skin_sh, rng), skin, skin_hi, skin_sh, None, rng, rivets=False)
    barb = box(px, 50, 32, 5, 1, 5, obs, rng)
    paint_armor(px, barb, obs, bone_hi, skin_sh, None, rng, rivets=False)
    gx[barb["top"][0] + 2, barb["top"][1] + 2] = magma

    paint_armor(px, box(px, 74, 32, 6, 9, 6, skin, rng), skin, skin_hi, skin_sh, None, rng, rivets=False)
    paint_armor(px, box(px, 102, 32, 5, 8, 5, skin, rng), skin, skin_hi, skin_sh, None, rng, rivets=False)
    paint_armor(px, box(px, 126, 32, 6, 5, 6, iron, rng), obs, iron_hi, skin_sh, rgba("#d99c38"), rng, rivets=True)
    paint_armor(px, box(px, 154, 32, 6, 4, 6, skin_sh, rng), skin_sh, skin_hi, rgba("#0d0306"), None, rng, rivets=False)
    paint_armor(px, box(px, 182, 32, 1, 4, 1, bone_hi, rng), bone_hi, rgba("#f0e6e1"), bone_sh, None, rng, rivets=False)
    paint_armor(px, box(px, 192, 32, 2, 3, 2, obs, rng), obs, bone_hi, skin_sh, None, rng, rivets=False)

    # Row 3 (y=64): fierce head, brow ridge, ears, roaring jaw, fangs, colossal ridged horns
    hd = box(px, 0, 64, 9, 7, 9, skin, rng)
    paint_armor(px, hd, skin, skin_hi, skin_sh, None, rng, rivets=False)
    hfx, hfy, hfw, hfh = hd["front"]
    # Blazing molten orange-yellow eyes beneath heavy brow
    rect(px, hfx + 1, hfy + 2, 2, 2, magma)
    rect(px, hfx + 6, hfy + 2, 2, 2, magma)
    px[hfx + 2, hfy + 2] = magma_hi
    px[hfx + 6, hfy + 2] = magma_hi
    rect(gx, hfx + 1, hfy + 2, 2, 2, magma)
    rect(gx, hfx + 6, hfy + 2, 2, 2, magma)
    gx[hfx + 2, hfy + 2] = magma_hi
    gx[hfx + 6, hfy + 2] = magma_hi
    # Cracked forehead demon sigil
    px[hfx + 4, hfy + 1] = magma_hi
    gx[hfx + 4, hfy + 1] = magma_hi
    # Glowing nostrils & upper teeth
    px[hfx + 3, hfy + 5] = magma
    px[hfx + 5, hfy + 5] = magma
    for x in (hfx + 2, hfx + 4, hfx + 6):
        px[x, hfy + 6] = bone_hi

    paint_armor(px, box(px, 40, 64, 10, 2, 4, obs, rng), obs, skin_hi, skin_sh, None, rng, rivets=False)
    paint_armor(px, box(px, 72, 64, 2, 3, 2, skin_hi, rng), skin_hi, rgba("#8f3246"), skin_sh, None, rng, rivets=False)
    jaw = box(px, 84, 64, 7, 3, 7, skin_sh, rng)
    paint_armor(px, jaw, skin_sh, skin, rgba("#0d0306"), None, rng, rivets=False)
    # Molten glowing throat interior visible on jaw top!
    rect(px, jaw["top"][0] + 1, jaw["top"][1] + 1, 5, 5, magma)
    rect(gx, jaw["top"][0] + 2, jaw["top"][1] + 2, 3, 3, magma_hi)
    paint_armor(px, box(px, 116, 64, 1, 2, 1, bone_hi, rng), bone_hi, rgba("#fff5f0"), bone_sh, None, rng, rivets=False)

    hb = box(px, 126, 64, 3, 6, 3, bone, rng)
    paint_armor(px, hb, bone, bone_hi, bone_sh, None, rng, rivets=False)
    for face in ("front", "back", "s1", "s2"):
        for y in range(hb[face][1] + 1, hb[face][1] + 5, 2):
            for x in range(hb[face][0], hb[face][0] + hb[face][2]):
                px[x, y] = bone_sh
    ht = box(px, 142, 64, 2, 8, 2, obs, rng)
    paint_armor(px, ht, obs, bone, rgba("#0d070a"), None, rng, rivets=False)
    gx[ht["top"][0], ht["top"][1]] = rgba("#ff481f", 160)

    # Row 4 (y=96): colossal multi-bone veined bat wings
    paint_armor(px, box(px, 0, 96, 2, 2, 12, obs, rng), obs, bone, skin_sh, None, rng, rivets=False)
    paint_armor(px, box(px, 32, 96, 2, 4, 2, bone_hi, rng), bone_hi, rgba("#f5ece6"), bone_sh, None, rng, rivets=False)
    paint_armor(px, box(px, 72, 96, 2, 2, 15, obs, rng), obs, bone, skin_sh, None, rng, rivets=False)
    paint_armor(px, box(px, 110, 96, 1, 14, 2, obs, rng), obs, bone, skin_sh, None, rng, rivets=False)

    for u, mh, md in ((44, 15, 11), (120, 16, 14)):
        wm = box(px, u, 96, 1, mh, md, rgba("#520d1f"), rng)
        for face in ("s1", "s2"):
            fx, fy, fw, fh = wm[face]
            for y in range(fh):
                for x in range(fw):
                    # Deep dramatic scalloped bat-wing membrane arches along bottom
                    arch = (math.sin((x + 0.5) / max(1.0, fw) * math.pi * 2.0) ** 2)
                    cutoff = fh - 1 - int(round(arch * 3.8))
                    if y > cutoff:
                        px[fx + x, fy + y] = (0, 0, 0, 0)
                        continue
                    c = mix(rgba("#5c0f24"), rgba("#1a040a"), y / max(1, fh - 1) * 0.80)
                    # Organic subtle branching dark-crimson bone veins (ember glow only near top/ribs)
                    rib = (x == fw // 2) or (abs(x - y * 0.45) < 0.55) or (y == 0)
                    edge_fade = 1.0 - (y / max(1.0, fh))
                    if rib and y < fh - 2:
                        px[fx + x, fy + y] = mix(rgba("#9e1c30"), magma, 0.45 * edge_fade)
                        if edge_fade > 0.35:
                            gx[fx + x, fy + y] = rgba("#ff481f", int(155 * edge_fade))
                    else:
                        px[fx + x, fy + y] = tint(c, rng.randint(-4, 4))

    # Row 5 (y=128): digitigrade legs, ankle shackles, cloven charcoal hooves
    paint_armor(px, box(px, 0, 128, 6, 8, 6, skin, rng), skin, skin_hi, skin_sh, None, rng, rivets=False)
    paint_armor(px, box(px, 28, 128, 5, 7, 5, skin, rng), skin, skin_hi, skin_sh, None, rng, rivets=False)
    paint_armor(px, box(px, 52, 128, 6, 2, 6, iron, rng), iron, iron_hi, obs, rgba("#d99c38"), rng, rivets=True)
    paint_armor(px, box(px, 80, 128, 6, 3, 7, obs, rng), obs, obs_hi, rgba("#09050a"), None, rng, rivets=False)

    save_entity("abyssal_demon", img, gl)


if __name__ == "__main__":
    make_dark_knight()
    make_eima()
    make_arcane_tome()
    make_agra()
    make_guapal()
    make_abyssal_demon()
    print("Regenerated 6 reworked castle entity textures + glow masks (satarat & reward icons untouched).")
