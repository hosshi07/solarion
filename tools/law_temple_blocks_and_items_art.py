import json
import math
import os
from PIL import Image, ImageDraw, ImageFont

ROOT = r"c:\Users\hosshi\Desktop\sub_project\solarion\src\main\resources\assets\solarion"
T_BLK = os.path.join(ROOT, "textures", "block")
T_ITM = os.path.join(ROOT, "textures", "item")
M_BLK = os.path.join(ROOT, "models", "block")
M_ITM = os.path.join(ROOT, "models", "item")
ART_DIR = r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc\law_temple_previews"
BLD_DIR = r"c:\Users\hosshi\Desktop\sub_project\solarion\build\law_temple_previews"

for d in (T_BLK, T_ITM, M_BLK, M_ITM, ART_DIR, BLD_DIR):
    os.makedirs(d, exist_ok=True)

# Sacred Law Temple Palette
IVORY_HI = (250, 248, 240)
IVORY = (236, 231, 218)
MARBLE_MID = (204, 200, 196)
MARBLE_SH = (146, 152, 174)
MARBLE_DK = (96, 104, 130)
GOLD_HI = (255, 236, 156)
GOLD = (218, 170, 62)
GOLD_DK = (138, 94, 24)
AZURE_HI = (174, 230, 255)
AZURE = (74, 168, 240)
AZURE_DK = (34, 88, 162)
RADIANT = (255, 248, 204)


def lerp(a, b, t):
    return a + (b - a) * t


def lrgb(c1, c2, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(lerp(c1[i], c2[i], t))) for i in range(3))


def save_json(path, obj):
    with open(path, "w", encoding="utf-8") as fh:
        json.dump(obj, fh, indent=2)


def noise2(x, y, seed=0):
    v = math.sin(x * 12.9898 + y * 78.233 + seed * 37.719) * 43758.5453
    return v - math.floor(v)


def marble_pixel(x, y, seed=1, shadow_bias=0.0):
    vein = math.sin(x * 0.28 + y * 0.19 + math.sin(y * 0.22 + seed) * 1.4)
    vein2 = math.sin(x * 0.15 - y * 0.31 + seed * 2.1)
    n = noise2(x, y, seed) * 0.08
    t = max(0.0, min(1.0, 0.52 + vein * 0.20 + vein2 * 0.10 + n - shadow_bias))
    if t < 0.22:
        return lrgb(MARBLE_SH, MARBLE_MID, t / 0.22)
    if t < 0.72:
        return lrgb(MARBLE_MID, IVORY, (t - 0.22) / 0.50)
    return lrgb(IVORY, IVORY_HI, (t - 0.72) / 0.28)


# ---------------------------------------------------------------------------
# 1. Architectural Block Textures & Models
# ---------------------------------------------------------------------------
def build_blocks():
    # 1a. law_chalk_stone (32x32)
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 255))
    px = im.load()
    for y in range(32):
        for x in range(32):
            e = min(x, y, 31 - x, 31 - y)
            c = marble_pixel(x, y, seed=3, shadow_bias=0.08 if e == 0 else 0.0)
            if e == 0:
                c = lrgb(c, MARBLE_SH, 0.55)
            elif e == 1 and (x < 2 or y < 2):
                c = lrgb(c, IVORY_HI, 0.45)
            elif x in (10, 21) and 11 <= y <= 20 and noise2(x, y, 9) > 0.45:
                c = lrgb(c, MARBLE_SH, 0.28)
            px[x, y] = c + (255,)
    im.save(os.path.join(T_BLK, "law_chalk_stone.png"))
    save_json(os.path.join(M_BLK, "law_chalk_stone.json"), {
        "parent": "minecraft:block/cube_all",
        "textures": {"all": "solarion:block/law_chalk_stone"}
    })

    # 1b. law_chalk_ashlar (32x32) — layered ashlar with fine hairline gold mortar inlay
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 255))
    px = im.load()
    for y in range(32):
        row = y // 8
        off = 8 if row % 2 == 1 else 0
        for x in range(32):
            local_y = y % 8
            local_x = (x + off) % 16
            c = marble_pixel(x, y, seed=row * 7 + (x + off) // 16)
            if local_y == 0 or local_x == 0:
                # Recessed mortar with fine gold seam at intersections
                if (row in (1, 3) and local_y == 0 and x % 4 in (1, 2)):
                    c = GOLD
                else:
                    c = lrgb(MARBLE_DK, MARBLE_SH, 0.35)
            elif local_y == 1 or local_x == 1:
                c = lrgb(c, IVORY_HI, 0.42)
            elif local_y == 7 or local_x == 15:
                c = lrgb(c, MARBLE_SH, 0.38)
            px[x, y] = c + (255,)
    im.save(os.path.join(T_BLK, "law_chalk_ashlar.png"))
    save_json(os.path.join(M_BLK, "law_chalk_ashlar.json"), {
        "parent": "minecraft:block/cube_all",
        "textures": {"all": "solarion:block/law_chalk_ashlar"}
    })

    # 1c. law_chalk_pillar + top (32x32) — fluted marble shaft + fine gold upper/lower bands
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 255))
    px = im.load()
    for y in range(32):
        for x in range(32):
            if y in (0, 31):
                c = MARBLE_DK
            elif y in (1, 2, 29, 30):
                c = lrgb(MARBLE_MID, IVORY_HI, 0.65 if y < 16 else 0.25)
            elif y in (3, 28):
                c = GOLD_DK
            elif y in (4, 27):
                c = lrgb(GOLD, GOLD_HI, 0.55 if x % 4 < 2 else 0.15)
            elif y in (5, 26):
                c = GOLD_DK if x % 2 == 0 else GOLD
            else:
                flute = math.sin((x / 32.0) * math.pi * 12.0)
                c = marble_pixel(x, y, seed=11, shadow_bias=-flute * 0.22)
                if flute < -0.55:
                    c = lrgb(c, MARBLE_SH, 0.45)
                elif flute > 0.65:
                    c = lrgb(c, IVORY_HI, 0.38)
            px[x, y] = c + (255,)
    im.save(os.path.join(T_BLK, "law_chalk_pillar.png"))

    top = Image.new("RGBA", (32, 32), (0, 0, 0, 255))
    tpx = top.load()
    for y in range(32):
        for x in range(32):
            d = math.hypot(x - 15.5, y - 15.5)
            c = marble_pixel(x, y, seed=17)
            if d > 14.5:
                c = MARBLE_SH
            elif 12.0 <= d <= 13.5:
                c = GOLD_HI if (x + y < 31) else GOLD
            elif 11.2 <= d < 12.0 or 13.5 < d <= 14.2:
                c = GOLD_DK
            elif d < 4.5:
                c = lrgb(AZURE, AZURE_HI, 1.0 - d / 4.5)
            tpx[x, y] = c + (255,)
    top.save(os.path.join(T_BLK, "law_chalk_pillar_top.png"))
    save_json(os.path.join(M_BLK, "law_chalk_pillar.json"), {
        "parent": "minecraft:block/cube_column",
        "textures": {
            "end": "solarion:block/law_chalk_pillar_top",
            "side": "solarion:block/law_chalk_pillar"
        }
    })

    # 1d. law_temple_floor (32x32) — inlaid gold geometric grid + centered azure law diamond
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 255))
    px = im.load()
    for y in range(32):
        for x in range(32):
            e = min(x, y, 31 - x, 31 - y)
            md = abs(x - 15.5) + abs(y - 15.5)
            c = marble_pixel(x, y, seed=23)
            if e == 0:
                c = MARBLE_SH
            elif e == 2:
                c = GOLD if (x + y) % 2 == 0 else GOLD_HI
            elif e == 3:
                c = GOLD_DK
            elif 8.6 <= md <= 10.2:
                c = GOLD_HI if md < 9.4 else GOLD
            elif 7.6 <= md < 8.6:
                c = GOLD_DK
            elif md < 4.2:
                c = lrgb(AZURE, AZURE_HI, 1.0 - md / 4.2)
            elif 4.2 <= md < 5.0:
                c = AZURE_DK
            elif x == 15 or x == 16 or y == 15 or y == 16:
                if md >= 10.5 and e >= 4:
                    c = lrgb(c, GOLD, 0.72)
            px[x, y] = c + (255,)
    im.save(os.path.join(T_BLK, "law_temple_floor.png"))
    save_json(os.path.join(M_BLK, "law_temple_floor.json"), {
        "parent": "minecraft:block/cube_all",
        "textures": {"all": "solarion:block/law_temple_floor"}
    })

    # 1e. law_gold_trim (32x32) — thin intricate gold sun-law filigree frame
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 255))
    px = im.load()
    for y in range(32):
        for x in range(32):
            e = min(x, y, 31 - x, 31 - y)
            dx, dy = abs(x - 15.5), abs(y - 15.5)
            c = marble_pixel(x, y, seed=29)
            if e in (0, 3):
                c = GOLD_DK
            elif e in (1, 2):
                c = GOLD_HI if (x < 16 or y < 16) else GOLD
            elif e == 5 and (x % 4 in (1, 2) or y % 4 in (1, 2)):
                c = GOLD
            elif dx + dy <= 10.0 and dx + dy >= 8.6:
                c = GOLD_HI if (x + y) % 2 == 0 else GOLD
            elif (abs(dx - dy) < 0.9 and max(dx, dy) <= 10.0) or (min(dx, dy) < 0.9 and max(dx, dy) <= 11.5):
                c = lrgb(GOLD, GOLD_HI, 0.5)
            elif dx + dy < 3.0:
                c = RADIANT
            px[x, y] = c + (255,)
    im.save(os.path.join(T_BLK, "law_gold_trim.png"))
    save_json(os.path.join(M_BLK, "law_gold_trim.json"), {
        "parent": "minecraft:block/cube_all",
        "textures": {"all": "solarion:block/law_gold_trim"}
    })

    # 1f. law_carved_relief (32x256, 8F animated) — glowing sacred law sigil relief
    sheet = Image.new("RGBA", (32, 256), (0, 0, 0, 255))
    for f in range(8):
        p = 0.5 + 0.5 * math.sin((f / 8.0) * 2.0 * math.pi)
        fr = Image.new("RGBA", (32, 32), (0, 0, 0, 255))
        fpx = fr.load()
        for y in range(32):
            for x in range(32):
                e = min(x, y, 31 - x, 31 - y)
                dx, dy = x - 15.5, y - 15.5
                d = math.hypot(dx, dy)
                md = abs(dx) + abs(dy)
                c = marble_pixel(x, y, seed=31, shadow_bias=0.14 if e in (4, 5) else 0.0)
                if e == 0:
                    c = MARBLE_DK
                elif e == 2:
                    c = GOLD
                elif 10.0 <= d <= 11.4:
                    c = lrgb(GOLD, RADIANT, 0.35 + 0.45 * p)
                elif 9.0 <= d < 10.0:
                    c = GOLD_DK
                elif 6.0 <= md <= 7.4:
                    c = lrgb(AZURE, AZURE_HI, 0.4 + 0.5 * p)
                elif d <= 2.8:
                    c = lrgb(AZURE_HI, RADIANT, 0.4 + 0.6 * p)
                elif (abs(dx) < 0.9 or abs(dy) < 0.9) and 3.0 < d < 10.0:
                    c = lrgb(GOLD_DK, GOLD_HI, 0.4 + 0.4 * p)
                fpx[x, y] = c + (255,)
        sheet.paste(fr, (0, f * 32))
    sheet.save(os.path.join(T_BLK, "law_carved_relief.png"))
    save_json(os.path.join(T_BLK, "law_carved_relief.png.mcmeta"), {"animation": {"frametime": 4, "interpolate": True}})
    save_json(os.path.join(M_BLK, "law_carved_relief.json"), {
        "parent": "minecraft:block/cube_all",
        "textures": {"all": "solarion:block/law_carved_relief"}
    })

    # 1g. law_tablet (32x256, 8F animated) — thin sculpted floating stone tablet
    sheet = Image.new("RGBA", (32, 256), (0, 0, 0, 255))
    for f in range(8):
        p = 0.5 + 0.5 * math.sin((f / 8.0) * 2.0 * math.pi)
        fr = Image.new("RGBA", (32, 32), (0, 0, 0, 255))
        fpx = fr.load()
        for y in range(32):
            for x in range(32):
                e = min(x, y, 31 - x, 31 - y)
                c = marble_pixel(x, y, seed=41)
                if e == 0:
                    c = MARBLE_DK
                elif e == 1:
                    c = GOLD if (x + y) % 2 == 0 else GOLD_HI
                elif y in (7, 13, 19, 24) and 5 <= x <= 26 and (x % 3 != 0 or abs(x - 15.5) < 4):
                    wave = 0.5 + 0.5 * math.sin((f / 8.0) * 2.0 * math.pi + x * 0.4 + y * 0.3)
                    c = lrgb(GOLD, RADIANT, 0.35 + 0.65 * wave)
                elif math.hypot(x - 15.5, y - 10.0) < 2.2:
                    c = lrgb(AZURE, AZURE_HI, p)
                fpx[x, y] = c + (255,)
        sheet.paste(fr, (0, f * 32))
    sheet.save(os.path.join(T_BLK, "law_tablet.png"))
    save_json(os.path.join(T_BLK, "law_tablet.png.mcmeta"), {"animation": {"frametime": 4, "interpolate": True}})
    save_json(os.path.join(M_BLK, "law_tablet.json"), {
        "parent": "minecraft:block/block",
        "textures": {"tab": "solarion:block/law_tablet", "trim": "solarion:block/law_gold_trim", "particle": "#tab"},
        "elements": [
            {"from": [3, 1, 6.5], "to": [13, 15, 9.5], "faces": {
                k: {"uv": [0, 0, 16, 16], "texture": "#tab"} for k in ("north", "south", "east", "west", "up", "down")
            }, "forge_data": {"block_light": 8, "sky_light": 8}},
            {"from": [2.4, 0.4, 7.0], "to": [13.6, 1.5, 9.0], "faces": {
                k: {"uv": [0, 0, 16, 4], "texture": "#trim"} for k in ("north", "south", "east", "west", "up", "down")
            }},
            {"from": [2.4, 14.5, 7.0], "to": [13.6, 15.6, 9.0], "faces": {
                k: {"uv": [0, 0, 16, 4], "texture": "#trim"} for k in ("north", "south", "east", "west", "up", "down")
            }},
        ]
    })

    # 1h. law_sanctum_lantern (32x256, 8F animated) — chalk & fine gold glowing lantern
    sheet = Image.new("RGBA", (32, 256), (0, 0, 0, 255))
    for f in range(8):
        p = 0.5 + 0.5 * math.sin((f / 8.0) * 2.0 * math.pi)
        fr = Image.new("RGBA", (32, 32), (0, 0, 0, 255))
        fpx = fr.load()
        for y in range(32):
            for x in range(32):
                d = math.hypot(x - 15.5, y - 15.5)
                if d < 12.0:
                    c = lrgb(AZURE_HI, RADIANT, max(0.0, 1.0 - d / 12.0) * (0.7 + 0.3 * p))
                else:
                    c = lrgb(GOLD, GOLD_HI, p * 0.6)
                fpx[x, y] = c + (255,)
        sheet.paste(fr, (0, f * 32))
    sheet.save(os.path.join(T_BLK, "law_sanctum_lantern.png"))
    save_json(os.path.join(T_BLK, "law_sanctum_lantern.png.mcmeta"), {"animation": {"frametime": 3, "interpolate": True}})
    save_json(os.path.join(M_BLK, "law_sanctum_lantern.json"), {
        "parent": "minecraft:block/block",
        "textures": {
            "core": "solarion:block/law_sanctum_lantern",
            "frame": "solarion:block/law_gold_trim",
            "stone": "solarion:block/law_chalk_stone",
            "particle": "#stone"
        },
        "elements": [
            {"from": [4, 0, 4], "to": [12, 2, 12], "faces": {k: {"uv": [0, 0, 16, 16], "texture": "#stone"} for k in ("north", "south", "east", "west", "up", "down")}},
            {"from": [5, 2, 5], "to": [11, 10, 11], "faces": {k: {"uv": [0, 0, 16, 16], "texture": "#core"} for k in ("north", "south", "east", "west", "up", "down")}, "forge_data": {"block_light": 15, "sky_light": 15}},
            {"from": [4.2, 2, 4.2], "to": [5.4, 10, 5.4], "faces": {k: {"uv": [0, 0, 4, 16], "texture": "#frame"} for k in ("north", "south", "east", "west", "up", "down")}},
            {"from": [10.6, 2, 4.2], "to": [11.8, 10, 5.4], "faces": {k: {"uv": [0, 0, 4, 16], "texture": "#frame"} for k in ("north", "south", "east", "west", "up", "down")}},
            {"from": [4.2, 2, 10.6], "to": [5.4, 10, 11.8], "faces": {k: {"uv": [0, 0, 4, 16], "texture": "#frame"} for k in ("north", "south", "east", "west", "up", "down")}},
            {"from": [10.6, 2, 10.6], "to": [11.8, 10, 11.8], "faces": {k: {"uv": [0, 0, 4, 16], "texture": "#frame"} for k in ("north", "south", "east", "west", "up", "down")}},
            {"from": [3.5, 10, 3.5], "to": [12.5, 12, 12.5], "faces": {k: {"uv": [0, 0, 16, 16], "texture": "#frame"} for k in ("north", "south", "east", "west", "up", "down")}},
            {"from": [6, 12, 6], "to": [10, 14, 10], "faces": {k: {"uv": [0, 0, 16, 16], "texture": "#stone"} for k in ("north", "south", "east", "west", "up", "down")}},
        ]
    })


# ---------------------------------------------------------------------------
# 2. Ascension Beacon (3D block model + smooth 128x128 mat + 64x512 fx + 2D icon)
# ---------------------------------------------------------------------------
def bevel_tile(px, x0, y0, size, lo, mid, hi, edge):
    for y in range(size):
        for x in range(size):
            u, v = x / (size - 1), y / (size - 1)
            c = lrgb(lo, mid, 0.5 * u + 0.5 * (1.0 - v))
            ed = min(x, y, size - 1 - x, size - 1 - y)
            if ed <= 1:
                c = lrgb(c, edge, 0.65)
            elif ed <= 3:
                c = lrgb(c, hi if (x < 4 or y < 4) else lo, 0.35)
            px[x0 + x, y0 + y] = c + (255,)


def build_beacon():
    mat = Image.new("RGBA", (128, 128), (255, 255, 255, 255))
    px = mat.load()
    bevel_tile(px, 0, 0, 32, MARBLE_SH, IVORY, IVORY_HI, MARBLE_DK)      # chalk bright
    bevel_tile(px, 32, 0, 32, MARBLE_DK, MARBLE_MID, IVORY, (70, 76, 98))  # chalk shadow
    bevel_tile(px, 64, 0, 32, GOLD_DK, GOLD, GOLD_HI, (92, 58, 12))      # burnished gold
    bevel_tile(px, 96, 0, 32, AZURE_DK, AZURE, AZURE_HI, (20, 50, 108))  # deep azure base
    for ty in (32, 64, 96):
        for tx in range(0, 128, 32):
            mat.paste(mat.crop((tx, 0, tx + 32, 32)), (tx, ty))
    mat.save(os.path.join(T_BLK, "ascension_beacon.png"))

    fx = Image.new("RGBA", (64, 512), (255, 255, 255, 255))
    for f in range(8):
        phase = (f / 8.0) * 2.0 * math.pi
        pulse = 0.5 + 0.5 * math.sin(phase)
        fr = Image.new("RGBA", (64, 64), (0, 0, 0, 255))
        fpx = fr.load()
        for y in range(64):
            for x in range(64):
                if x < 32:
                    d = math.hypot((x - 15.5) / 15.5, (y % 32 - 15.5) / 15.5)
                    t = min(1.0, max(0.0, (1.0 - d * 0.78) * 0.72 + pulse * 0.28))
                    c = lrgb(AZURE, RADIANT, t)
                else:
                    # Ascending golden-cyan pillar shimmer
                    v = (y / 63.0)
                    wave = 0.5 + 0.5 * math.sin(v * 12.0 - phase * 2.0)
                    c = lrgb(AZURE_HI, RADIANT, wave * 0.65 + pulse * 0.25)
                fpx[x, y] = c + (255,)
        fx.paste(fr, (0, f * 64))
    fx.save(os.path.join(T_BLK, "ascension_beacon_anim.png"))
    save_json(os.path.join(T_BLK, "ascension_beacon_anim.png.mcmeta"), {"animation": {"frametime": 2, "interpolate": True}})

    def uv(col):
        return [col * 4.0 + 0.25, 0.25, (col + 1) * 4.0 - 0.25, 3.75]

    def b_el(frm, to, tex, uv_r, rot=None, glow=0):
        el = {"from": frm, "to": to, "faces": {k: {"uv": uv_r, "texture": tex} for k in ("north", "south", "east", "west", "up", "down")}}
        if rot:
            el["rotation"] = {"origin": rot[0], "axis": rot[1], "angle": rot[2]}
        if glow:
            el["forge_data"] = {"block_light": glow, "sky_light": glow}
        return el

    CH = uv(0); CS = uv(1); GD = uv(2); AZ = uv(3)
    FX_CORE = [0.3, 0.3, 7.7, 7.7]
    FX_BEAM = [8.3, 0.3, 15.7, 15.7]
    beacon_model = {
        "parent": "minecraft:block/block",
        "textures": {
            "mat": "solarion:block/ascension_beacon",
            "fx": "solarion:block/ascension_beacon_anim",
            "particle": "#mat"
        },
        "display": {
            "gui": {"rotation": [26, 45, 0], "translation": [0, -0.5, 0], "scale": [0.58, 0.58, 0.58]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.45, 0.45, 0.45]},
            "thirdperson_righthand": {"rotation": [45, 45, 0], "translation": [0, 2, 0], "scale": [0.42, 0.42, 0.42]},
            "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 1, 0], "scale": [0.45, 0.45, 0.45]},
        },
        "elements": [
            # Stepped octagonal chalk plinth
            b_el([1, 0, 1], [15, 2.2, 15], "#mat", CS),
            b_el([2.5, 2.0, 2.5], [13.5, 4.0, 13.5], "#mat", CH),
            b_el([3.2, 3.8, 3.2], [12.8, 4.6, 12.8], "#mat", GD),
            b_el([4.5, 4.5, 4.5], [11.5, 5.2, 11.5], "#mat", AZ),
            # 4 fine-gold arched buttresses cradling crystal core
            b_el([2.0, 3.8, 7.2], [3.6, 11.2, 8.8], "#mat", GD, rot=([2.8, 4.0, 8.0], "z", -22.5)),
            b_el([12.4, 3.8, 7.2], [14.0, 11.2, 8.8], "#mat", GD, rot=([13.2, 4.0, 8.0], "z", 22.5)),
            b_el([7.2, 3.8, 2.0], [8.8, 11.2, 3.6], "#mat", GD, rot=([8.0, 4.0, 2.8], "x", 22.5)),
            b_el([7.2, 3.8, 12.4], [8.8, 11.2, 14.0], "#mat", GD, rot=([8.0, 4.0, 13.2], "x", -22.5)),
            # Floating diamond cavern-crystal core
            b_el([5.6, 7.6, 5.6], [10.4, 12.4, 10.4], "#fx", FX_CORE, rot=([8.0, 10.0, 8.0], "z", 45.0), glow=15),
            b_el([6.2, 8.2, 6.2], [9.8, 11.8, 9.8], "#fx", FX_CORE, rot=([8.0, 10.0, 8.0], "x", 45.0), glow=15),
            # Upper golden focus halo ring
            b_el([3.8, 13.2, 3.8], [12.2, 14.1, 4.9], "#mat", GD),
            b_el([3.8, 13.2, 11.1], [12.2, 14.1, 12.2], "#mat", GD),
            b_el([3.8, 13.2, 4.9], [4.9, 14.1, 11.1], "#mat", GD),
            b_el([11.1, 13.2, 4.9], [12.2, 14.1, 11.1], "#mat", GD),
            # Ascending luminous beam shaft
            b_el([6.8, 5.2, 6.8], [9.2, 18.0, 9.2], "#fx", FX_BEAM, glow=15),
        ]
    }
    save_json(os.path.join(M_BLK, "ascension_beacon.json"), beacon_model)

    # 2D Item Icon for Ascension Beacon (32x256, 8F)
    sheet = Image.new("RGBA", (32, 256), (0, 0, 0, 0))
    for f in range(8):
        phase = (f / 8.0) * 2.0 * math.pi
        pulse = 0.5 + 0.5 * math.sin(phase)
        img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        d = ImageDraw.Draw(img, "RGBA")
        px_i = img.load()
        # Ascending light pillar
        for y in range(2, 22):
            for x in range(11, 21):
                dx = abs(x - 15.5)
                if dx <= 4.2:
                    a = int((1.0 - dx / 4.5) * (1.0 - y / 26.0) * (120 + 60 * pulse))
                    col = lrgb(AZURE_HI, RADIANT, 0.4 + 0.4 * pulse)
                    px_i[x, y] = col + (max(0, min(255, a)),)
        # Chalk stepped plinth
        d.polygon([(6, 26), (10, 21), (22, 21), (26, 26), (26, 29), (6, 29)], fill=IVORY + (255,), outline=MARBLE_DK + (255,))
        d.rectangle([7, 25, 25, 27], fill=GOLD + (255,))
        d.rectangle([10, 21, 22, 22], fill=GOLD_HI + (255,))
        # Floating diamond magic-stone core
        cy = 15.5 - math.sin(phase) * 0.9
        d.polygon([(15.5, cy - 5.5), (20.5, cy), (15.5, cy + 5.5), (10.5, cy)], fill=AZURE + (255,), outline=GOLD_HI + (255,))
        d.polygon([(15.5, cy - 3.5), (18.2, cy), (15.5, cy + 3.5), (12.8, cy)], fill=lrgb(AZURE_HI, RADIANT, pulse) + (255,))
        # Fine gold focus ring arcs
        d.arc([7, 7, 24, 15], start=10, end=170, fill=GOLD_HI + (245,), width=2)
        d.line([(9, 21), (10, 14)], fill=GOLD + (255,), width=1)
        d.line([(23, 21), (22, 14)], fill=GOLD + (255,), width=1)
        sheet.paste(img, (0, f * 32))
    sheet.save(os.path.join(T_ITM, "ascension_beacon.png"))
    save_json(os.path.join(T_ITM, "ascension_beacon.png.mcmeta"), {"animation": {"frametime": 3, "interpolate": True}})
    save_json(os.path.join(M_ITM, "ascension_beacon.json"), {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "solarion:item/ascension_beacon"}
    })
    return beacon_model


# ---------------------------------------------------------------------------
# 3. Temple & Archangel Reward Material 2D Icons
# ---------------------------------------------------------------------------
def build_materials():
    # 3a. law_chalk_fragment (32x32 static)
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im, "RGBA")
    d.polygon([(10, 24), (8, 13), (15, 5), (24, 10), (23, 22), (16, 27)], fill=IVORY + (255,), outline=MARBLE_DK + (255,))
    d.polygon([(10, 24), (15, 5), (17, 17), (16, 27)], fill=MARBLE_MID + (255,))
    d.polygon([(15, 5), (24, 10), (17, 17)], fill=IVORY_HI + (255,))
    d.line([(17, 17), (23, 22)], fill=GOLD + (255,), width=2)
    d.line([(15, 9), (19, 12)], fill=GOLD_HI + (255,), width=1)
    d.ellipse([15, 14, 18, 17], fill=AZURE_HI + (255,))
    im.save(os.path.join(T_ITM, "law_chalk_fragment.png"))
    save_json(os.path.join(M_ITM, "law_chalk_fragment.json"), {"parent": "minecraft:item/generated", "textures": {"layer0": "solarion:item/law_chalk_fragment"}})

    def anim_icon(name, draw_fn, frametime=3):
        sh = Image.new("RGBA", (32, 256), (0, 0, 0, 0))
        for f in range(8):
            fr = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
            draw_fn(fr, f, (f / 8.0) * 2.0 * math.pi)
            sh.paste(fr, (0, f * 32))
        sh.save(os.path.join(T_ITM, f"{name}.png"))
        save_json(os.path.join(T_ITM, f"{name}.png.mcmeta"), {"animation": {"frametime": frametime, "interpolate": True}})
        save_json(os.path.join(M_ITM, f"{name}.json"), {"parent": "minecraft:item/generated", "textures": {"layer0": f"solarion:item/{name}"}})

    # 3b. angel_feather (8F)
    def draw_feather(fr, f, ph):
        p = 0.5 + 0.5 * math.sin(ph)
        d = ImageDraw.Draw(fr, "RGBA")
        # Soft luminous aura
        d.ellipse([6, 4, 26, 26], fill=AZURE_HI + (int(28 + 22 * p),))
        d.polygon([(8, 25), (10, 17), (16, 8), (24, 4), (25, 10), (20, 18), (13, 24)], fill=IVORY_HI + (255,), outline=MARBLE_SH + (255,))
        d.polygon([(16, 8), (24, 4), (23, 9), (17, 15)], fill=lrgb(AZURE_HI, RADIANT, p) + (255,))
        d.line([(7, 27), (22, 6)], fill=GOLD_HI + (255,), width=2)
        d.line([(12, 18), (19, 14)], fill=MARBLE_MID + (255,), width=1)
        d.line([(14, 14), (21, 10)], fill=GOLD + (255,), width=1)
    anim_icon("angel_feather", draw_feather)

    # 3c. seal_of_law (8F)
    def draw_seal(fr, f, ph):
        p = 0.5 + 0.5 * math.sin(ph)
        d = ImageDraw.Draw(fr, "RGBA")
        d.ellipse([3, 3, 28, 28], fill=GOLD + (int(34 + 26 * p),))
        d.ellipse([5, 5, 26, 26], fill=IVORY + (255,), outline=GOLD_DK + (255,), width=2)
        d.ellipse([7, 7, 24, 24], outline=GOLD_HI + (255,), width=1)
        # 6-point sacred star / law crest
        pts = [(15.5 + math.cos(math.radians(a)) * 8.0, 15.5 + math.sin(math.radians(a)) * 8.0) for a in range(0, 360, 60)]
        d.polygon([pts[0], pts[2], pts[4]], outline=GOLD + (255,))
        d.polygon([pts[1], pts[3], pts[5]], outline=GOLD_HI + (255,))
        d.polygon([(15.5, 11), (20, 15.5), (15.5, 20), (11, 15.5)], fill=lrgb(AZURE, AZURE_HI, p) + (255,), outline=GOLD_DK + (255,))
        d.ellipse([13.5, 13.5, 17.5, 17.5], fill=RADIANT + (255,))
    anim_icon("seal_of_law", draw_seal)

    # 3d. archangel_halo_fragment (8F)
    def draw_halo(fr, f, ph):
        p = 0.5 + 0.5 * math.sin(ph)
        d = ImageDraw.Draw(fr, "RGBA")
        d.ellipse([4, 5, 28, 27], fill=RADIANT + (int(32 + 28 * p),))
        d.arc([4, 7, 27, 26], start=195, end=355, fill=GOLD_DK + (255,), width=5)
        d.arc([4, 7, 27, 26], start=200, end=350, fill=lrgb(GOLD, GOLD_HI, p) + (255,), width=3)
        for ang in [225, 270, 315]:
            ar = math.radians(ang)
            x1, y1 = 15.5 + math.cos(ar) * 10.5, 16.5 + math.sin(ar) * 8.5
            x2, y2 = 15.5 + math.cos(ar) * 14.2, 16.5 + math.sin(ar) * 12.0
            d.line([(x1, y1), (x2, y2)], fill=GOLD_HI + (255,), width=2)
        d.polygon([(15.5, 5), (18, 9), (15.5, 13), (13, 9)], fill=AZURE_HI + (255,), outline=RADIANT + (255,))
    anim_icon("archangel_halo_fragment", draw_halo)

    # 3e. archangel_core (8F)
    def draw_core(fr, f, ph):
        p = 0.5 + 0.5 * math.sin(ph)
        d = ImageDraw.Draw(fr, "RGBA")
        d.ellipse([3, 3, 28, 28], fill=RADIANT + (int(42 + 34 * p),))
        # Twin miniature golden wing cradles
        d.polygon([(5, 16), (9, 8), (11, 14), (9, 22)], fill=GOLD_HI + (255,), outline=GOLD_DK + (255,))
        d.polygon([(26, 16), (22, 8), (20, 14), (22, 22)], fill=GOLD_HI + (255,), outline=GOLD_DK + (255,))
        # Inner ring
        d.ellipse([9, 9, 22, 22], fill=IVORY_HI + (255,), outline=GOLD + (255,), width=2)
        d.polygon([(15.5, 6), (21, 15.5), (15.5, 25), (10, 15.5)], fill=lrgb(AZURE, RADIANT, 0.35 + 0.45 * p) + (255,), outline=GOLD_HI + (255,))
        d.ellipse([13, 13, 18, 18], fill=(255, 255, 255, 255))
    anim_icon("archangel_core", draw_core)


# ---------------------------------------------------------------------------
# 4. Preview Sheet
# ---------------------------------------------------------------------------
def r3(p, rx, ry, rz):
    x, y, z = p
    c, s = math.cos(ry), math.sin(ry); x, z = x * c + z * s, -x * s + z * c
    c, s = math.cos(rx), math.sin(rx); y, z = y * c - z * s, y * s + z * c
    c, s = math.cos(rz), math.sin(rz); x, y = x * c - y * s, x * s + y * c
    return (x, y, z)


def render_json_model(model, size, rot, scale=8.5):
    w, h = size
    panel = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(panel, "RGBA")
    rx, ry, rz = [math.radians(a) for a in rot]
    quads = []
    for el in model["elements"]:
        x0, y0, z0 = el["from"]; x1, y1, z1 = el["to"]
        vs = {
            "000": (x0, y0, z0), "100": (x1, y0, z0), "110": (x1, y1, z0), "010": (x0, y1, z0),
            "001": (x0, y0, z1), "101": (x1, y0, z1), "111": (x1, y1, z1), "011": (x0, y1, z1),
        }
        ri = el.get("rotation")
        for k in list(vs.keys()):
            vx, vy, vz = vs[k]
            if ri:
                ox, oy, oz = ri["origin"]
                rxv = r3((vx - ox, vy - oy, vz - oz),
                         math.radians(ri["angle"]) if ri["axis"] == "x" else 0,
                         math.radians(ri["angle"]) if ri["axis"] == "y" else 0,
                         math.radians(ri["angle"]) if ri["axis"] == "z" else 0)
                vx, vy, vz = rxv[0] + ox, rxv[1] + oy, rxv[2] + oz
            vs[k] = r3((vx - 8.0, vy - 8.0, vz - 8.0), rx, ry, rz)
        uv = el["faces"]["north"]["uv"]
        glow = el.get("forge_data", {}).get("block_light", 0)
        if el["faces"]["north"]["texture"] == "#fx":
            base = (164, 232, 255) if uv[0] < 4 else (240, 248, 255)
        elif uv[0] < 4:
            base = IVORY
        elif uv[0] < 8:
            base = MARBLE_MID
        elif uv[0] < 12:
            base = GOLD
        else:
            base = AZURE
        for ks in [("000","010","110","100"),("101","111","011","001"),
                   ("001","011","010","000"),("100","110","111","101"),
                   ("010","011","111","110"),("001","000","100","101")]:
            ps = [vs[k] for k in ks]
            ax, ay, az = ps[1][0]-ps[0][0], ps[1][1]-ps[0][1], ps[1][2]-ps[0][2]
            bx, by, bz = ps[2][0]-ps[0][0], ps[2][1]-ps[0][1], ps[2][2]-ps[0][2]
            nx, ny, nz = ay*bz-az*by, az*bx-ax*bz, ax*by-ay*bx
            nl = max(1e-6, math.sqrt(nx*nx+ny*ny+nz*nz))
            ld = max(0.0, (nx/nl)*(-0.4) + (ny/nl)*0.75 + (nz/nl)*(-0.5))
            sh = 1.0 if glow else (0.55 + 0.48 * ld)
            col = tuple(min(255, int(c * sh)) for c in base)
            quads.append((sum(p[2] for p in ps)*0.25, ps, col, glow))
    quads.sort(key=lambda q: q[0], reverse=True)
    for _, ps, col, gl in quads:
        pts = [(w*0.5 + p[0]*scale/(1+p[2]*0.015), h*0.54 - p[1]*scale/(1+p[2]*0.015)) for p in ps]
        d.polygon(pts, fill=col + (255,), outline=((255,255,255,255) if gl else tuple(max(0,int(c*0.62)) for c in col)+(255,)))
    return panel


def build_preview(beacon_model):
    W, H = 1320, 780
    canvas = Image.new("RGBA", (W, H), (22, 26, 40, 255))
    d = ImageDraw.Draw(canvas, "RGBA")
    try:
        fl = ImageFont.truetype(r"C:\Windows\Fonts\meiryo.ttc", 22)
        fm = ImageFont.truetype(r"C:\Windows\Fonts\meiryo.ttc", 15)
        fs = ImageFont.truetype(r"C:\Windows\Fonts\meiryo.ttc", 12)
    except OSError:
        fl = fm = fs = ImageFont.load_default()

    d.rectangle([0, 0, W, 56], fill=(32, 38, 58, 255))
    d.line([(0, 56), (W, 56)], fill=GOLD_HI + (220,), width=2)
    d.text((20, 14), "Law Temple Assets — 白亜の神殿ブロック / 上昇ビーコン / 神殿・大天使素材", fill=IVORY_HI + (255,), font=fl)

    def card(x, y, cw, ch, title):
        d.rounded_rectangle([x, y, x + cw, y + ch], radius=8, fill=(28, 34, 52, 255), outline=(196, 178, 128, 200), width=2)
        d.text((x + 14, y + 10), title, fill=GOLD_HI + (255,), font=fm)

    # Top row: Architectural blocks (8)
    card(20, 74, 1280, 210, "白亜の神殿 建築・装飾テクスチャ（32×32 / 浮き彫り・石板・ランタンは8Fアニメーション）")
    blocks = [
        ("law_chalk_stone", "白亜の石"),
        ("law_chalk_ashlar", "白亜の切石"),
        ("law_chalk_pillar", "白亜の柱(側)"),
        ("law_chalk_pillar_top", "白亜の柱(上)"),
        ("law_temple_floor", "神殿の床"),
        ("law_gold_trim", "金の細い装飾"),
        ("law_carved_relief", "浮き彫り(8F)"),
        ("law_tablet", "石板(8F)"),
        ("law_sanctum_lantern", "聖光ランタン(8F)"),
    ]
    for i, (bname, label) in enumerate(blocks):
        bx = 38 + i * 138
        by = 116
        tex = Image.open(os.path.join(T_BLK, f"{bname}.png")).convert("RGBA").crop((0, 0, 32, 32))
        d.rectangle([bx - 2, by - 2, bx + 114, by + 114], fill=(18, 22, 34, 255), outline=GOLD + (180,), width=2)
        canvas.alpha_composite(tex.resize((112, 112), Image.NEAREST), (bx, by))
        d.text((bx + 4, by + 122), label, fill=IVORY + (255,), font=fs)

    # Bottom-left: Ascension Beacon 3D + 2D
    card(20, 304, 620, 456, "上昇ビーコン（3Dブロックモデル: 正面 / 側面 / 3/4 ＋ 2Dアイコン）")
    for i, (lbl, rot) in enumerate([("正面", (6, 0, 0)), ("側面", (6, 90, 0)), ("3/4視点", (22, 38, 0))]):
        px0 = 40 + i * 196
        r = render_json_model(beacon_model, (186, 220), rot, scale=8.2)
        canvas.alpha_composite(r, (px0, 356))
        d.text((px0 + 70, 580), lbl, fill=IVORY + (255,), font=fs)
    bi = Image.open(os.path.join(T_ITM, "ascension_beacon.png")).convert("RGBA")
    d.rectangle([48, 616, 176, 744], fill=(38, 44, 66, 255), outline=AZURE_HI + (220,), width=2)
    canvas.alpha_composite(bi.crop((0, 0, 32, 32)).resize((112, 112), Image.NEAREST), (56, 624))
    for f in range(4):
        fx = 200 + f * 102
        d.rectangle([fx, 634, fx + 82, 716], fill=(38, 44, 66, 255), outline=(120, 148, 196, 180), width=1)
        canvas.alpha_composite(bi.crop((0, f * 64, 32, f * 64 + 32)).resize((74, 74), Image.NEAREST), (fx + 4, 638))
        d.text((fx + 26, 720), f"F{f*2}", fill=IVORY + (255,), font=fs)

    # Bottom-right: Temple & Archangel materials (5 icons)
    card(660, 304, 640, 456, "神殿素材・大天使の報酬素材（2Dアイコン）")
    mats = [
        ("law_chalk_fragment", "白亜の欠片 (静止)", False),
        ("angel_feather", "天使の羽根 (8F)", True),
        ("seal_of_law", "法の印章 (8F)", True),
        ("archangel_halo_fragment", "大天使の光輪片 (8F)", True),
        ("archangel_core", "大天使の聖核 (8F)", True),
    ]
    for i, (mname, label, anim) in enumerate(mats):
        my = 348 + i * 79
        mi = Image.open(os.path.join(T_ITM, f"{mname}.png")).convert("RGBA")
        d.rectangle([684, my, 752, my + 68], fill=(42, 46, 68, 255), outline=GOLD + (200,), width=2)
        canvas.alpha_composite(mi.crop((0, 0, 32, 32)).resize((60, 60), Image.NEAREST), (688, my + 4))
        d.text((772, my + 22), label, fill=IVORY_HI + (255,), font=fm)
        if anim:
            for f in range(4):
                fx = 1004 + f * 68
                d.rectangle([fx, my + 6, fx + 56, my + 62], fill=(38, 42, 62, 255), outline=(120, 134, 174, 180), width=1)
                canvas.alpha_composite(mi.crop((0, f * 64, 32, f * 64 + 32)).resize((48, 48), Image.NEAREST), (fx + 4, my + 10))

    for out_d in (ART_DIR, BLD_DIR):
        canvas.save(os.path.join(out_d, "law_temple_beacon_and_materials_preview.png"))
    print("Saved law_temple_beacon_and_materials_preview.png")


if __name__ == "__main__":
    build_blocks()
    bm = build_beacon()
    build_materials()
    build_preview(bm)
