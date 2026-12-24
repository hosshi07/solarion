"""Generate high-resolution (32x32) textures, animated strips (.png.mcmeta), blockstates,
bespoke 3D block models, and item models for Elisabeth's Castle custom Gothic blocks.
Run from solarion root with Pillow:
    python tools/castle_blocks_art.py
"""
from PIL import Image, ImageDraw
from pathlib import Path
import json
import math
import random

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/solarion"
TEX = ASSETS / "textures/block"
BS = ASSETS / "blockstates"
MOD_B = ASSETS / "models/block"
MOD_I = ASSETS / "models/item"

for d in (TEX, BS, MOD_B, MOD_I):
    d.mkdir(parents=True, exist_ok=True)


def wjson(path: Path, data: dict):
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def wmcmeta(name: str, frametime: int = 4, frames=None):
    anim = {"frametime": frametime, "interpolate": False}
    if frames is not None:
        anim["frames"] = frames
    wjson(TEX / f"{name}.png.mcmeta", {"animation": anim})


def rgba(h: str, a: int = 255):
    return (int(h[1:3], 16), int(h[3:5], 16), int(h[5:7], 16), a)


def jitter(col, amt: int, rng: random.Random):
    return (
        max(0, min(255, col[0] + rng.randint(-amt, amt))),
        max(0, min(255, col[1] + rng.randint(-amt, amt))),
        max(0, min(255, col[2] + rng.randint(-amt, amt))),
        col[3],
    )


def save_tex(name: str, img: Image.Image):
    img.save(TEX / f"{name}.png")


def cube_all_assets(name: str, render_type: str = None):
    model = {"parent": "minecraft:block/cube_all", "textures": {"all": f"solarion:block/{name}"}}
    if render_type:
        model["render_type"] = render_type
    wjson(MOD_B / f"{name}.json", model)
    wjson(BS / f"{name}.json", {"variants": {"": {"model": f"solarion:block/{name}"}}})
    wjson(MOD_I / f"{name}.json", {"parent": f"solarion:block/{name}"})


# Palette: Extreme Vampire Queen contrast — jet obsidian-plum, gleaming cathedral gold, royal crimson
OBSIDIAN_DEEP = "#0c0812"
OBSIDIAN_DARK = "#161020"
OBSIDIAN_MID = "#231930"
OBSIDIAN_HIGH = "#39294d"
GOLD_DARK = "#8a5a18"
GOLD_MID = "#d4a238"
GOLD_BRIGHT = "#ffe28a"
CRIMSON_DEEP = "#3d0513"
CRIMSON_DARK = "#6e0a20"
CRIMSON_MID = "#b31232"
CRIMSON_BRIGHT = "#f2294e"
CRIMSON_GLOW = "#ff8ca0"
VIOLET_RUNE = "#b96bff"


# ===========================================================================
# 1. 32x32 ARCHITECTURAL TEXTURES (HIGH CONTRAST)
# ===========================================================================
def make_obsidian_ashlar():
    rng = random.Random(201)
    img = Image.new("RGBA", (32, 32))
    px = img.load()
    rows = [(0, 8, 0), (8, 16, 8), (16, 24, 4), (24, 32, 12)]
    for y0, y1, off in rows:
        for y in range(y0, y1):
            for x in range(32):
                bx = (x + off) % 16
                if y == y0 or bx == 0:
                    c = rgba(OBSIDIAN_DEEP)
                elif y == y0 + 1 or bx == 1:
                    c = rgba(OBSIDIAN_HIGH)
                elif y == y1 - 1 or bx == 15:
                    c = rgba("#110b19")
                else:
                    c = jitter(rgba(OBSIDIAN_MID), 6, rng)
                    if rng.random() < 0.04:
                        c = rgba("#4c1229")  # faint crimson mineral vein
                px[x, y] = c
    save_tex("obsidian_ashlar", img)
    cube_all_assets("obsidian_ashlar")


def make_gilded_obsidian_trim():
    rng = random.Random(202)
    img = Image.new("RGBA", (32, 32))
    px = img.load()
    for y in range(32):
        for x in range(32):
            px[x, y] = jitter(rgba(OBSIDIAN_DARK), 4, rng)
    d = ImageDraw.Draw(img)
    # Double cathedral gold border
    d.rectangle([0, 0, 31, 31], outline=GOLD_DARK)
    d.rectangle([1, 1, 30, 30], outline=GOLD_MID)
    d.rectangle([2, 2, 29, 29], outline=GOLD_BRIGHT)
    d.rectangle([3, 3, 28, 28], outline=OBSIDIAN_DEEP)
    d.rectangle([5, 5, 26, 26], outline=GOLD_DARK)
    d.rectangle([6, 6, 25, 25], outline=OBSIDIAN_MID)
    # Engraved diamond filigree & crimson jewel center
    d.polygon([(15, 7), (24, 15), (15, 24), (7, 15)], outline=GOLD_MID)
    d.polygon([(15, 10), (21, 15), (15, 21), (10, 15)], fill=CRIMSON_DARK, outline=GOLD_BRIGHT)
    d.polygon([(15, 12), (19, 15), (15, 19), (12, 15)], fill=CRIMSON_BRIGHT)
    d.point((14, 14), fill=CRIMSON_GLOW)
    # Corner ruby studs
    for cx, cy in ((3, 3), (28, 3), (3, 28), (28, 28)):
        d.rectangle([cx - 1, cy - 1, cx + 1, cy + 1], fill=CRIMSON_MID, outline=GOLD_BRIGHT)
    save_tex("gilded_obsidian_trim", img)
    cube_all_assets("gilded_obsidian_trim")


def make_crimson_marble_tile():
    rng = random.Random(203)
    img = Image.new("RGBA", (32, 32))
    px = img.load()
    for y in range(32):
        for x in range(32):
            quad = ((x // 16) + (y // 16)) % 2
            base = rgba("#1c0d1b") if quad == 0 else rgba("#380a19")
            wave = math.sin(x * 0.35 + math.sin(y * 0.25) * 2.1)
            if wave > 0.78:
                c = rgba(CRIMSON_MID if quad else "#4e223d")
            elif wave > 0.62:
                c = rgba("#631029" if quad else "#2c162b")
            else:
                c = jitter(base, 4, rng)
            lx, ly = x % 16, y % 16
            if lx == 0 or ly == 0:
                c = rgba(GOLD_DARK)
            elif lx == 1 and ly == 1:
                c = rgba(GOLD_BRIGHT)
            px[x, y] = c
    save_tex("crimson_marble_tile", img)
    cube_all_assets("crimson_marble_tile")


def make_obsidian_pillar():
    rng = random.Random(204)
    side = Image.new("RGBA", (32, 32))
    px = side.load()
    for y in range(32):
        for x in range(32):
            if y in (0, 31):
                c = rgba(GOLD_DARK)
            elif y in (1, 30):
                c = rgba(GOLD_BRIGHT)
            elif y in (2, 29):
                c = rgba(GOLD_MID)
            elif y in (3, 28):
                c = rgba(OBSIDIAN_DEEP)
            elif y in (15, 16):
                c = rgba(CRIMSON_DARK if (x % 4) else GOLD_MID)
            else:
                flute = x % 4
                c = rgba(OBSIDIAN_DEEP if flute == 0 else OBSIDIAN_HIGH if flute == 2 else OBSIDIAN_MID)
                c = jitter(c, 3, rng)
            px[x, y] = c
    save_tex("obsidian_pillar_side", side)

    top = Image.new("RGBA", (32, 32), rgba(OBSIDIAN_DARK))
    d = ImageDraw.Draw(top)
    d.rectangle([0, 0, 31, 31], outline=GOLD_MID)
    d.rectangle([2, 2, 29, 29], outline=GOLD_BRIGHT)
    d.ellipse([6, 6, 25, 25], fill=OBSIDIAN_MID, outline=GOLD_DARK)
    d.ellipse([11, 11, 20, 20], fill=CRIMSON_DARK, outline=GOLD_BRIGHT)
    save_tex("obsidian_pillar_top", top)

    wjson(MOD_B / "obsidian_pillar.json", {
        "parent": "minecraft:block/cube_column",
        "textures": {"end": "solarion:block/obsidian_pillar_top", "side": "solarion:block/obsidian_pillar_side"},
    })
    wjson(MOD_B / "obsidian_pillar_horizontal.json", {
        "parent": "minecraft:block/cube_column_horizontal",
        "textures": {"end": "solarion:block/obsidian_pillar_top", "side": "solarion:block/obsidian_pillar_side"},
    })
    wjson(BS / "obsidian_pillar.json", {
        "variants": {
            "axis=x": {"model": "solarion:block/obsidian_pillar_horizontal", "x": 90, "y": 90},
            "axis=y": {"model": "solarion:block/obsidian_pillar"},
            "axis=z": {"model": "solarion:block/obsidian_pillar_horizontal", "x": 90},
        }
    })
    wjson(MOD_I / "obsidian_pillar.json", {"parent": "solarion:block/obsidian_pillar"})


def make_blood_slate_roof():
    rng = random.Random(205)
    img = Image.new("RGBA", (32, 32))
    px = img.load()
    for y in range(32):
        row = y // 8
        off = (row % 2) * 4
        ry = y % 8
        for x in range(32):
            bx = (x + off) % 8
            if ry == 7:
                c = rgba("#0d0409")
            elif ry == 6:
                c = rgba("#7a0d26")
            elif bx == 0:
                c = rgba("#1b060f")
            elif ry == 0:
                c = rgba("#a81838")
            else:
                c = jitter(rgba("#4f091d" if (x // 8 + row) % 2 else "#3a0718"), 6, rng)
            px[x, y] = c
    save_tex("blood_slate_roof", img)
    cube_all_assets("blood_slate_roof")


def make_crimson_velvet_carpet():
    rng = random.Random(206)
    img = Image.new("RGBA", (32, 32))
    px = img.load()
    for y in range(32):
        for x in range(32):
            c = jitter(rgba(CRIMSON_MID), 5, rng)
            if x in (0, 31) or y in (0, 31):
                c = rgba(GOLD_DARK)
            elif x in (1, 30) or y in (1, 30):
                c = rgba(GOLD_BRIGHT)
            elif x in (3, 28) or y in (3, 28):
                c = rgba(CRIMSON_DEEP)
            else:
                dist = abs((x - 15.5)) + abs((y - 15.5))
                if 8.5 <= dist <= 9.5:
                    c = rgba(GOLD_MID)
                elif dist < 3.5:
                    c = rgba(CRIMSON_BRIGHT if (x + y) % 2 else GOLD_BRIGHT)
            px[x, y] = c
    save_tex("crimson_velvet_carpet", img)
    wjson(MOD_B / "crimson_velvet_carpet.json", {
        "parent": "minecraft:block/carpet",
        "textures": {"wool": "solarion:block/crimson_velvet_carpet"},
    })
    wjson(BS / "crimson_velvet_carpet.json", {"variants": {"": {"model": "solarion:block/crimson_velvet_carpet"}}})
    wjson(MOD_I / "crimson_velvet_carpet.json", {"parent": "solarion:block/crimson_velvet_carpet"})


def make_stair_blockstates(name: str):
    variants = {}
    for facing, yrot in (("east", 0), ("west", 180), ("south", 90), ("north", 270)):
        for half in ("bottom", "top"):
            for shape in ("straight", "inner_left", "inner_right", "outer_left", "outer_right"):
                suf = "" if shape == "straight" else "_inner" if "inner" in shape else "_outer"
                xrot = 180 if half == "top" else 0
                rot_y = yrot
                if half == "bottom":
                    if shape in ("inner_left", "outer_left"):
                        rot_y = (yrot + 270) % 360
                else:
                    if shape in ("inner_right", "outer_right"):
                        rot_y = (yrot + 90) % 360
                entry = {"model": f"solarion:block/{name}{suf}"}
                if xrot:
                    entry["x"] = xrot
                if rot_y:
                    entry["y"] = rot_y
                if xrot or rot_y:
                    entry["uvlock"] = True
                variants[f"facing={facing},half={half},shape={shape}"] = entry
    wjson(BS / f"{name}.json", {"variants": variants})
    wjson(MOD_I / f"{name}.json", {"parent": f"solarion:block/{name}"})


def make_stairs_assets():
    # Obsidian castle stairs (gold-trimmed dark stone)
    for suf, parent in (("", "stairs"), ("_inner", "inner_stairs"), ("_outer", "outer_stairs")):
        wjson(MOD_B / f"obsidian_castle_stairs{suf}.json", {
            "parent": f"minecraft:block/{parent}",
            "textures": {
                "bottom": "solarion:block/obsidian_ashlar",
                "top": "solarion:block/gilded_obsidian_trim",
                "side": "solarion:block/obsidian_ashlar",
            },
        })
    make_stair_blockstates("obsidian_castle_stairs")

    # Crimson carpet stairs: plush royal carpet on top & front risers, dark gilded obsidian on sides!
    rng = random.Random(207)
    runner = Image.new("RGBA", (32, 32))
    px = runner.load()
    for y in range(32):
        for x in range(32):
            if x in (0, 31):
                c = rgba(GOLD_DARK)
            elif x in (1, 30):
                c = rgba(GOLD_BRIGHT)
            elif x in (3, 28):
                c = rgba(CRIMSON_DEEP)
            elif y % 8 == 0:
                c = rgba(CRIMSON_DARK)
            else:
                c = jitter(rgba(CRIMSON_MID), 5, rng)
            px[x, y] = c
    save_tex("crimson_carpet_runner", runner)

    # Custom straight model with carpeted top/riser faces (vanilla facing=east default)
    wjson(MOD_B / "crimson_carpet_stairs.json", {
        "textures": {
            "particle": "solarion:block/crimson_carpet_runner",
            "stone": "solarion:block/obsidian_ashlar",
            "carpet": "solarion:block/crimson_carpet_runner",
            "gold": "solarion:block/gilded_obsidian_trim",
        },
        "elements": [
            {
                "from": [0, 0, 0],
                "to": [16, 8, 16],
                "faces": {
                    "down": {"texture": "#stone", "cullface": "down"},
                    "up": {"texture": "#carpet"},
                    "north": {"texture": "#stone", "cullface": "north"},
                    "south": {"texture": "#stone", "cullface": "south"},
                    "west": {"texture": "#carpet", "cullface": "west"},
                    "east": {"texture": "#gold", "cullface": "east"},
                },
            },
            {
                "from": [8, 8, 0],
                "to": [16, 16, 16],
                "faces": {
                    "up": {"texture": "#carpet", "cullface": "up"},
                    "north": {"texture": "#stone", "cullface": "north"},
                    "south": {"texture": "#stone", "cullface": "south"},
                    "west": {"texture": "#carpet"},
                    "east": {"texture": "#gold", "cullface": "east"},
                },
            },
        ],
    })
    for suf, parent in (("_inner", "inner_stairs"), ("_outer", "outer_stairs")):
        wjson(MOD_B / f"crimson_carpet_stairs{suf}.json", {
            "parent": f"minecraft:block/{parent}",
            "textures": {
                "bottom": "solarion:block/obsidian_ashlar",
                "top": "solarion:block/crimson_carpet_runner",
                "side": "solarion:block/obsidian_ashlar",
            },
        })
    make_stair_blockstates("crimson_carpet_stairs")


# ===========================================================================
# 2. ANIMATED 3D DECOR BLOCKS (4-FRAME 32x128 STRIPS)
# ===========================================================================
def make_bloodflame_strip(name: str, frametime: int = 3):
    strip = Image.new("RGBA", (32, 128), (0, 0, 0, 0))
    for f in range(4):
        frame = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        d = ImageDraw.Draw(frame)
        phase = f * math.pi / 2.0
        for y in range(2, 31):
            t = (31 - y) / 29.0
            sway = math.sin(t * 5.0 + phase) * (2.6 * t)
            w = max(1, int(round((1.0 - t * 0.85) * 9.5)))
            cx = 16 + sway
            d.line([(cx - w, y), (cx + w, y)], fill=rgba(OBSIDIAN_DEEP, 235))
            if w >= 2:
                d.line([(cx - w + 1, y), (cx + w - 1, y)], fill=rgba(CRIMSON_DEEP if t > 0.65 else CRIMSON_DARK, 245))
            if w >= 3:
                d.line([(cx - w + 2, y), (cx + w - 2, y)], fill=rgba(CRIMSON_MID, 255))
            if w >= 4 and t < 0.72:
                d.line([(cx - w + 3, y), (cx + w - 3, y)], fill=rgba(CRIMSON_BRIGHT, 255))
            if w >= 5 and t < 0.45:
                d.line([(cx - 1, y), (cx + 1, y)], fill=rgba("#ffd2dc", 255))
        # Floating ember spark
        sy = int(4 + (f * 6) % 10)
        sx = int(12 + (f * 7) % 9)
        d.rectangle([sx, sy, sx + 1, sy + 1], fill=rgba(CRIMSON_GLOW, 240))
        strip.paste(frame, (0, f * 32))
    save_tex(name, strip)
    wmcmeta(name, frametime=frametime)


def make_bloodflame_lantern():
    make_bloodflame_strip("bloodflame_core", frametime=3)
    metal = Image.new("RGBA", (32, 32), rgba(OBSIDIAN_DARK))
    d = ImageDraw.Draw(metal)
    d.rectangle([0, 0, 31, 31], outline=GOLD_DARK)
    d.rectangle([2, 2, 29, 29], outline=GOLD_MID)
    d.rectangle([8, 8, 23, 23], fill=OBSIDIAN_DEEP, outline=GOLD_BRIGHT)
    save_tex("castle_metal", metal)

    def lantern_model(hanging: bool):
        yoff = 2 if hanging else 0
        elements = [
            # Base pedestal
            {"from": [4.5, yoff, 4.5], "to": [11.5, yoff + 1.5, 11.5],
             "faces": {s: {"texture": "#metal"} for s in ("north", "south", "east", "west", "up", "down")}},
            # Top cap & Gothic peak
            {"from": [4, yoff + 8.5, 4], "to": [12, yoff + 10, 12],
             "faces": {s: {"texture": "#metal"} for s in ("north", "south", "east", "west", "up", "down")}},
            {"from": [5.5, yoff + 10, 5.5], "to": [10.5, yoff + 11.5, 10.5],
             "faces": {s: {"texture": "#gold"} for s in ("north", "south", "east", "west", "up", "down")}},
            {"from": [7, yoff + 11.5, 7], "to": [9, yoff + 12.8, 9],
             "faces": {s: {"texture": "#gold"} for s in ("north", "south", "east", "west", "up")}},
            # 4 corner wrought-iron cage bars
            {"from": [4.5, yoff + 1.5, 4.5], "to": [5.4, yoff + 8.5, 5.4],
             "faces": {s: {"texture": "#gold"} for s in ("north", "south", "east", "west")}},
            {"from": [10.6, yoff + 1.5, 4.5], "to": [11.5, yoff + 8.5, 5.4],
             "faces": {s: {"texture": "#gold"} for s in ("north", "south", "east", "west")}},
            {"from": [4.5, yoff + 1.5, 10.6], "to": [5.4, yoff + 8.5, 11.5],
             "faces": {s: {"texture": "#gold"} for s in ("north", "south", "east", "west")}},
            {"from": [10.6, yoff + 1.5, 10.6], "to": [11.5, yoff + 8.5, 11.5],
             "faces": {s: {"texture": "#gold"} for s in ("north", "south", "east", "west")}},
            # Animated crimson-black flame (crossed planes)
            {"from": [5.4, yoff + 1.6, 8], "to": [10.6, yoff + 8.2, 8], "shade": False,
             "faces": {"north": {"texture": "#flame"}, "south": {"texture": "#flame"}}},
            {"from": [8, yoff + 1.6, 5.4], "to": [8, yoff + 8.2, 10.6], "shade": False,
             "faces": {"east": {"texture": "#flame"}, "west": {"texture": "#flame"}}},
        ]
        if hanging:
            elements.append({
                "from": [7.2, 14.5, 7.2], "to": [8.8, 16, 8.8],
                "faces": {s: {"texture": "#metal"} for s in ("north", "south", "east", "west")},
            })
        return {
            "render_type": "minecraft:cutout",
            "textures": {
                "particle": "solarion:block/castle_metal",
                "metal": "solarion:block/castle_metal",
                "gold": "solarion:block/gilded_obsidian_trim",
                "flame": "solarion:block/bloodflame_core",
            },
            "elements": elements,
        }

    wjson(MOD_B / "bloodflame_lantern.json", lantern_model(False))
    wjson(MOD_B / "bloodflame_lantern_hanging.json", lantern_model(True))
    wjson(BS / "bloodflame_lantern.json", {
        "variants": {
            "hanging=false": {"model": "solarion:block/bloodflame_lantern"},
            "hanging=true": {"model": "solarion:block/bloodflame_lantern_hanging"},
        }
    })
    wjson(MOD_I / "bloodflame_lantern.json", {"parent": "solarion:block/bloodflame_lantern"})


def make_bloodflame_brazier():
    all_faces = lambda t: {s: {"texture": t} for s in ("north", "south", "east", "west", "up", "down")}
    wjson(MOD_B / "bloodflame_brazier.json", {
        "render_type": "minecraft:cutout",
        "textures": {
            "particle": "solarion:block/gilded_obsidian_trim",
            "stone": "solarion:block/obsidian_ashlar",
            "gold": "solarion:block/gilded_obsidian_trim",
            "metal": "solarion:block/castle_metal",
            "flame": "solarion:block/bloodflame_core",
        },
        "elements": [
            {"from": [2, 0, 2], "to": [14, 2.5, 14], "faces": all_faces("#stone")},
            {"from": [4.5, 2.5, 4.5], "to": [11.5, 8.5, 11.5], "faces": all_faces("#metal")},
            {"from": [3.5, 5, 3.5], "to": [12.5, 6.5, 12.5], "faces": all_faces("#gold")},
            {"from": [1.5, 8.5, 1.5], "to": [14.5, 11.5, 14.5], "faces": all_faces("#gold")},
            {"from": [2.8, 10, 2.8], "to": [13.2, 12, 13.2], "faces": all_faces("#stone")},
            # Corner claws
            {"from": [1, 11, 1], "to": [3, 14.5, 3], "faces": all_faces("#gold")},
            {"from": [13, 11, 1], "to": [15, 14.5, 3], "faces": all_faces("#gold")},
            {"from": [1, 11, 13], "to": [3, 14.5, 15], "faces": all_faces("#gold")},
            {"from": [13, 11, 13], "to": [15, 14.5, 15], "faces": all_faces("#gold")},
            # Tall crossed dark-crimson flame
            {"from": [2.5, 11.5, 8], "to": [13.5, 24, 8], "shade": False,
             "faces": {"north": {"texture": "#flame"}, "south": {"texture": "#flame"}}},
            {"from": [8, 11.5, 2.5], "to": [8, 24, 13.5], "shade": False,
             "faces": {"east": {"texture": "#flame"}, "west": {"texture": "#flame"}}},
        ],
    })
    wjson(BS / "bloodflame_brazier.json", {"variants": {"": {"model": "solarion:block/bloodflame_brazier"}}})
    wjson(MOD_I / "bloodflame_brazier.json", {"parent": "solarion:block/bloodflame_brazier"})


def make_gothic_chandelier():
    # Crisp 2.5-block-wide grand Gothic chandelier (strictly inside [-12..28] model space!)
    all_faces = lambda t: {s: {"texture": t} for s in ("north", "south", "east", "west", "up", "down")}
    ruby = Image.new("RGBA", (16, 16), rgba(CRIMSON_DEEP))
    d = ImageDraw.Draw(ruby)
    d.polygon([(8, 1), (14, 8), (8, 14), (1, 8)], fill=CRIMSON_BRIGHT, outline=GOLD_BRIGHT)
    d.point((6, 6), fill="#ffffff")
    save_tex("chandelier_ruby", ruby)

    elems = [
        # Ceiling rose & central chain rod
        {"from": [6, 14, 6], "to": [10, 16, 10], "faces": all_faces("#gold")},
        {"from": [7.2, 1, 7.2], "to": [8.8, 14, 8.8], "faces": all_faces("#metal")},
        # Central ornate ring hub & hanging ruby prism
        {"from": [5, 2.5, 5], "to": [11, 5, 11], "faces": all_faces("#gold")},
        {"from": [6.5, -2.5, 6.5], "to": [9.5, 2.5, 9.5], "shade": False, "faces": all_faces("#ruby")},
        {"from": [7.3, -4.5, 7.3], "to": [8.7, -2.5, 8.7], "shade": False, "faces": all_faces("#ruby")},
        # Crossed wrought-iron & gold arms spanning [-10..26]
        {"from": [-10, 3.2, 7.2], "to": [26, 4.6, 8.8], "faces": all_faces("#metal")},
        {"from": [7.2, 3.2, -10], "to": [8.8, 4.6, 26], "faces": all_faces("#metal")},
        # Outer ring beams forming wide Gothic wheel
        {"from": [-10, 2.8, -10], "to": [26, 4.4, -8.4], "faces": all_faces("#gold")},
        {"from": [-10, 2.8, 24.4], "to": [26, 4.4, 26], "faces": all_faces("#gold")},
        {"from": [-10, 2.8, -10], "to": [-8.4, 4.4, 26], "faces": all_faces("#gold")},
        {"from": [24.4, 2.8, -10], "to": [26, 4.4, 26], "faces": all_faces("#gold")},
    ]
    # 8 candle cups + crimson-gold animated flames around the outer wheel
    candles = [(-9, -9), (8, -9), (25, -9), (25, 8), (25, 25), (8, 25), (-9, 25), (-9, 8)]
    for cx, cz in candles:
        elems.append({"from": [cx - 1.5, 4.2, cz - 1.5], "to": [cx + 1.5, 5.2, cz + 1.5], "faces": all_faces("#gold")})
        elems.append({"from": [cx - 0.8, 5.2, cz - 0.8], "to": [cx + 0.8, 8.2, cz + 0.8], "faces": all_faces("#ruby")})
        elems.append({"from": [cx - 1.6, 8.0, cz], "to": [cx + 1.6, 13.0, cz], "shade": False,
                      "faces": {"north": {"texture": "#flame"}, "south": {"texture": "#flame"}}})
        elems.append({"from": [cx, 8.0, cz - 1.6], "to": [cx, 13.0, cz + 1.6], "shade": False,
                      "faces": {"east": {"texture": "#flame"}, "west": {"texture": "#flame"}}})

    wjson(MOD_B / "gothic_chandelier.json", {
        "render_type": "minecraft:cutout",
        "textures": {
            "particle": "solarion:block/gilded_obsidian_trim",
            "metal": "solarion:block/castle_metal",
            "gold": "solarion:block/gilded_obsidian_trim",
            "ruby": "solarion:block/chandelier_ruby",
            "flame": "solarion:block/bloodflame_core",
        },
        "elements": elems,
    })
    wjson(BS / "gothic_chandelier.json", {"variants": {"": {"model": "solarion:block/gothic_chandelier"}}})
    wjson(MOD_I / "gothic_chandelier.json", {"parent": "solarion:block/gothic_chandelier"})


def make_arcane_bookshelf():
    # 4-frame 32x128 animated ebony bookshelf with glowing pulsing violet/crimson grimoire spines
    strip = Image.new("RGBA", (32, 128))
    rng_layout = random.Random(208)
    book_colors = ["#5e0d24", "#2f1148", "#18294a", "#4d1230", "#221033", "#6b1b26", "#1d1c2e"]
    books = []
    for shelf_y in (2, 12, 22):
        x = 2
        while x < 29:
            w = rng_layout.choice((2, 3, 4))
            if x + w > 30:
                w = 30 - x
            col = rng_layout.choice(book_colors)
            rune = rng_layout.random() < 0.35
            h = rng_layout.choice((7, 8))
            books.append((x, shelf_y + (8 - h), w, h, col, rune))
            x += w + (1 if rng_layout.random() < 0.15 else 0)

    for f in range(4):
        img = Image.new("RGBA", (32, 32), rgba(OBSIDIAN_DEEP))
        d = ImageDraw.Draw(img)
        # Gold-trimmed ebony frame & shelves
        d.rectangle([0, 0, 31, 31], outline=GOLD_DARK)
        d.rectangle([1, 1, 30, 30], outline=OBSIDIAN_HIGH)
        for sy in (10, 20, 30):
            d.rectangle([0, sy, 31, sy + 1], fill=OBSIDIAN_HIGH)
            d.line([(0, sy), (31, sy)], fill=GOLD_MID)
        pulse = [0.45, 0.85, 1.0, 0.65][f]
        for bx, by, bw, bh, col, rune in books:
            d.rectangle([bx, by, bx + bw - 1, by + bh - 1], fill=col, outline="#0c0712")
            # Gold spine clasp
            if bw >= 2:
                d.line([(bx, by + 2), (bx + bw - 1, by + 2)], fill=GOLD_MID)
            if rune:
                rc = (int(240 * pulse), int(60 * pulse), int(145 * pulse), 255) if (bx % 2 == 0) \
                    else (int(190 * pulse), int(115 * pulse), int(255 * pulse), 255)
                d.point((bx + bw // 2, by + bh // 2), fill=rc)
                if bh >= 8:
                    d.point((bx + bw // 2, by + bh // 2 + 1), fill=rc)
        strip.paste(img, (0, f * 32))
    save_tex("arcane_bookshelf_side", strip)
    wmcmeta("arcane_bookshelf_side", frametime=6)

    top = Image.new("RGBA", (32, 32), rgba(OBSIDIAN_DARK))
    d = ImageDraw.Draw(top)
    d.rectangle([0, 0, 31, 31], outline=GOLD_DARK)
    d.rectangle([2, 2, 29, 29], outline=OBSIDIAN_HIGH)
    save_tex("arcane_bookshelf_top", top)

    wjson(MOD_B / "arcane_bookshelf.json", {
        "parent": "minecraft:block/cube_column",
        "textures": {
            "end": "solarion:block/arcane_bookshelf_top",
            "side": "solarion:block/arcane_bookshelf_side",
        },
    })
    wjson(BS / "arcane_bookshelf.json", {"variants": {"": {"model": "solarion:block/arcane_bookshelf"}}})
    wjson(MOD_I / "arcane_bookshelf.json", {"parent": "solarion:block/arcane_bookshelf"})


def make_bloodmoon_stained_glass():
    # Refined calm low-alpha smoky crimson glass with slender iron leadwork so the Blood Moon shines clearly through!
    img = Image.new("RGBA", (32, 32), rgba("#5c0d24", 62))
    d = ImageDraw.Draw(img)
    # Subtle glass gradient sheen
    for y in range(2, 30):
        for x in range(2, 30):
            if (x + y) in (10, 11, 24, 25):
                img.putpixel((x, y), rgba("#8f1c3a", 72))
    # Delicate antique-gold corner tracery & thin Gothic arch line
    d.line([(2, 7), (7, 2)], fill=rgba("#8c6b2d", 145), width=1)
    d.line([(24, 2), (29, 7)], fill=rgba("#8c6b2d", 145), width=1)
    d.line([(2, 24), (7, 29)], fill=rgba("#8c6b2d", 145), width=1)
    d.line([(24, 29), (29, 24)], fill=rgba("#8c6b2d", 145), width=1)
    # Slender dark iron perimeter frame (1px) + faint central diamond lead
    d.rectangle([0, 0, 31, 31], outline=rgba("#181020", 235), width=1)
    d.polygon([(15, 2), (29, 15), (15, 29), (2, 15)], outline=rgba("#211428", 115))
    save_tex("bloodmoon_stained_glass", img)
    cube_all_assets("bloodmoon_stained_glass", render_type="minecraft:translucent")


def make_crimson_lumina():
    # 4-frame 32x128 animated pulsing deep-crimson glowing crystal lantern block
    strip = Image.new("RGBA", (32, 128))
    rng = random.Random(215)
    for f in range(4):
        pulse = [0.78, 0.94, 1.0, 0.86][f]
        img = Image.new("RGBA", (32, 32), rgba("#3b0413"))
        px = img.load()
        for y in range(32):
            for x in range(32):
                dist = math.hypot(x - 15.5, y - 15.5) / 22.0
                fac = max(0.0, 1.0 - dist * 0.88) * pulse
                facet = ((x ^ y) % 5 == 0)
                r = int(min(255, 85 + 170 * fac + (16 if facet else 0) + rng.randint(-5, 5)))
                g = int(min(255, 6 + 44 * (fac ** 2)))
                b = int(min(255, 22 + 78 * (fac ** 1.6)))
                px[x, y] = (r, g, b, 255)
        d = ImageDraw.Draw(img)
        # Sleek dark-gold filigree frame & corner gems
        d.rectangle([0, 0, 31, 31], outline=OBSIDIAN_DEEP, width=1)
        d.rectangle([1, 1, 30, 30], outline=GOLD_DARK, width=1)
        for cx, cy in ((2, 2), (29, 2), (2, 29), (29, 29)):
            d.rectangle([cx - 1, cy - 1, cx + 1, cy + 1], fill=GOLD_MID)
        d.polygon([(15, 7), (24, 15), (15, 24), (7, 15)], outline=rgba("#ff7a98", 220))
        d.polygon([(15, 11), (20, 15), (15, 20), (11, 15)], fill=rgba("#ff3b60", 255))
        d.point((14, 14), fill=rgba("#ffd8e0", 255))
        strip.paste(img, (0, f * 32))
    save_tex("crimson_lumina", strip)
    wmcmeta("crimson_lumina", frametime=5)
    cube_all_assets("crimson_lumina")


def make_blood_velvet_block():
    # 32x32 rich royal diamond-tufted crimson velvet upholstery with tiny gold button studs
    rng = random.Random(216)
    img = Image.new("RGBA", (32, 32))
    px = img.load()
    for y in range(32):
        for x in range(32):
            tuft = abs((x % 16) - 8) + abs((y % 16) - 8)
            if tuft == 8:
                c = rgba("#470515")  # deep stitched seam
            elif tuft == 7:
                c = rgba("#63081e")
            elif tuft <= 2:
                c = rgba("#c4193b")
            else:
                c = jitter(rgba("#8c0e29"), 5, rng)
            px[x, y] = c
    d = ImageDraw.Draw(img)
    for bx in (8, 24):
        for by in (8, 24):
            d.point((bx, by), fill=GOLD_BRIGHT)
            d.point((bx - 1, by), fill=GOLD_DARK)
            d.point((bx + 1, by), fill=GOLD_DARK)
    save_tex("blood_velvet_block", img)
    cube_all_assets("blood_velvet_block")


def make_crimson_blood_fluid():
    # 4-frame 32x128 still & flowing deep translucent crimson blood liquid
    still = Image.new("RGBA", (32, 128))
    flow = Image.new("RGBA", (32, 128))
    for f in range(4):
        phase = f * math.pi / 2.0
        img_s = Image.new("RGBA", (32, 32))
        img_f = Image.new("RGBA", (32, 32))
        ps, pf = img_s.load(), img_f.load()
        for y in range(32):
            for x in range(32):
                ripple = math.sin(x * 0.39 + phase) * 0.5 + math.cos(y * 0.39 - phase) * 0.5
                s_r = int(max(0, min(255, 118 + 38 * ripple)))
                s_g = int(max(0, min(255, 6 + 10 * max(0, ripple))))
                s_b = int(max(0, min(255, 22 + 14 * max(0, ripple))))
                ps[x, y] = (s_r, s_g, s_b, 225)
                stream = math.sin((y - f * 8) * 0.39 + math.sin(x * 0.39) * 1.4)
                f_r = int(max(0, min(255, 126 + 44 * stream)))
                f_g = int(max(0, min(255, 8 + 12 * max(0, stream))))
                f_b = int(max(0, min(255, 24 + 16 * max(0, stream))))
                pf[x, y] = (f_r, f_g, f_b, 232)
        still.paste(img_s, (0, f * 32))
        flow.paste(img_f, (0, f * 32))
    save_tex("crimson_blood_still", still)
    wmcmeta("crimson_blood_still", frametime=5)
    save_tex("crimson_blood_flow", flow)
    wmcmeta("crimson_blood_flow", frametime=3)
    wjson(MOD_B / "crimson_blood.json", {"textures": {"particle": "solarion:block/crimson_blood_still"}})
    wjson(BS / "crimson_blood.json", {"variants": {"": {"model": "solarion:block/crimson_blood"}}})


def make_elisabeth_throne_crest():
    # Bespoke 3D winged Blood-Moon crest crowning Elisabeth's Throne (strictly inside [-14..30] X, [0..28] Y)
    all_faces = lambda t: {s: {"texture": t} for s in ("north", "south", "east", "west", "up", "down")}
    elements = [
        # Central gilded plinth & twin carved crown spires
        {"from": [2, 0, 5], "to": [14, 4, 11], "faces": all_faces("#gold")},
        {"from": [4, 4, 6], "to": [12, 7, 10], "faces": all_faces("#stone")},
        # Glowing faceted Blood-Moon disc at center
        {"from": [3.5, 7, 6.2], "to": [12.5, 16, 9.8], "faces": all_faces("#gold")},
        {"from": [4.5, 8, 5.6], "to": [11.5, 15, 10.4], "shade": False, "faces": all_faces("#ruby")},
        {"from": [6.0, 9.5, 5.0], "to": [10.0, 13.5, 11.0], "shade": False, "faces": all_faces("#ruby")},
        # Crown finials rising above the moon
        {"from": [7.0, 16, 6.5], "to": [9.0, 26, 9.5], "faces": all_faces("#gold")},
        {"from": [7.4, 26, 7.0], "to": [8.6, 28, 9.0], "shade": False, "faces": all_faces("#ruby")},
        {"from": [3.0, 15, 6.8], "to": [5.0, 22, 9.2], "faces": all_faces("#gold")},
        {"from": [11.0, 15, 6.8], "to": [13.0, 22, 9.2], "faces": all_faces("#gold")},
        # Sweeping sculpted obsidian & gold bat-wings (Left: -14..4, Right: 12..30)
        {"from": [-4, 6, 7], "to": [4, 14, 9], "faces": all_faces("#stone")},
        {"from": [-10, 9, 7], "to": [-3, 18, 9], "faces": all_faces("#stone")},
        {"from": [-14, 13, 6.8], "to": [-9, 23, 9.2], "faces": all_faces("#gold")},
        {"from": [-13, 5, 7.2], "to": [-8, 13, 8.8], "faces": all_faces("#velvet")},
        {"from": [12, 6, 7], "to": [20, 14, 9], "faces": all_faces("#stone")},
        {"from": [19, 9, 7], "to": [26, 18, 9], "faces": all_faces("#stone")},
        {"from": [25, 13, 6.8], "to": [30, 23, 9.2], "faces": all_faces("#gold")},
        {"from": [24, 5, 7.2], "to": [29, 13, 8.8], "faces": all_faces("#velvet")},
    ]
    wjson(MOD_B / "elisabeth_throne_crest.json", {
        "render_type": "minecraft:cutout",
        "textures": {
            "particle": "solarion:block/gilded_obsidian_trim",
            "gold": "solarion:block/gilded_obsidian_trim",
            "stone": "solarion:block/obsidian_ashlar",
            "velvet": "solarion:block/blood_velvet_block",
            "ruby": "solarion:block/crimson_lumina",
        },
        "elements": elements,
    })
    wjson(BS / "elisabeth_throne_crest.json", {
        "variants": {
            "facing=north": {"model": "solarion:block/elisabeth_throne_crest"},
            "facing=east": {"model": "solarion:block/elisabeth_throne_crest", "y": 90},
            "facing=south": {"model": "solarion:block/elisabeth_throne_crest", "y": 180},
            "facing=west": {"model": "solarion:block/elisabeth_throne_crest", "y": 270},
        }
    })
    wjson(MOD_I / "elisabeth_throne_crest.json", {"parent": "solarion:block/elisabeth_throne_crest"})


def make_castle_balustrade():
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # Horizontal gold-edged rails
    d.rectangle([0, 3, 31, 5], fill=GOLD_MID, outline=OBSIDIAN_DEEP)
    d.rectangle([0, 25, 31, 27], fill=GOLD_DARK, outline=OBSIDIAN_DEEP)
    d.rectangle([0, 15, 31, 17], fill=OBSIDIAN_HIGH)
    # Ornate wrought-iron spear bars
    for bx in (4, 15, 26):
        d.rectangle([bx - 1, 5, bx + 1, 26], fill=OBSIDIAN_DARK, outline=OBSIDIAN_DEEP)
        d.line([(bx, 5), (bx, 26)], fill=OBSIDIAN_HIGH)
        # Gold spear tip finial
        d.polygon([(bx, 0), (bx - 2, 4), (bx + 2, 4)], fill=GOLD_BRIGHT, outline=GOLD_DARK)
    # Center diamond filigree
    d.polygon([(15, 10), (20, 16), (15, 22), (10, 16)], outline=GOLD_MID)
    save_tex("castle_balustrade", img)

    for suffix, parent in (
        ("_post_ends", "iron_bars_post_ends"),
        ("_post", "iron_bars_post"),
        ("_cap", "iron_bars_cap"),
        ("_cap_alt", "iron_bars_cap_alt"),
        ("_side", "iron_bars_side"),
        ("_side_alt", "iron_bars_side_alt"),
    ):
        wjson(MOD_B / f"castle_balustrade{suffix}.json", {
            "parent": f"minecraft:block/{parent}",
            "render_type": "minecraft:cutout",
            "textures": {
                "particle": "solarion:block/castle_balustrade",
                "bars": "solarion:block/castle_balustrade",
                "edge": "solarion:block/castle_balustrade",
            },
        })
    wjson(BS / "castle_balustrade.json", {
        "multipart": [
            {"apply": {"model": "solarion:block/castle_balustrade_post_ends"}},
            {"when": {"east": "false", "north": "false", "south": "false", "west": "false"},
             "apply": {"model": "solarion:block/castle_balustrade_post"}},
            {"when": {"east": "false", "north": "true", "south": "false", "west": "false"},
             "apply": {"model": "solarion:block/castle_balustrade_cap"}},
            {"when": {"east": "true", "north": "false", "south": "false", "west": "false"},
             "apply": {"model": "solarion:block/castle_balustrade_cap", "y": 90}},
            {"when": {"east": "false", "north": "false", "south": "true", "west": "false"},
             "apply": {"model": "solarion:block/castle_balustrade_cap_alt"}},
            {"when": {"east": "false", "north": "false", "south": "false", "west": "true"},
             "apply": {"model": "solarion:block/castle_balustrade_cap_alt", "y": 90}},
            {"when": {"north": "true"}, "apply": {"model": "solarion:block/castle_balustrade_side"}},
            {"when": {"east": "true"}, "apply": {"model": "solarion:block/castle_balustrade_side", "y": 90}},
            {"when": {"south": "true"}, "apply": {"model": "solarion:block/castle_balustrade_side_alt"}},
            {"when": {"west": "true"}, "apply": {"model": "solarion:block/castle_balustrade_side_alt", "y": 90}},
        ]
    })
    wjson(MOD_I / "castle_balustrade.json", {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "solarion:block/castle_balustrade"},
    })


def make_vampire_banner():
    # 32x64 royal swallowtail wall tapestry with golden crescent-and-fang crest
    img = Image.new("RGBA", (32, 64), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # Main cloth body with swallowtail notch at bottom
    d.polygon([(2, 2), (29, 2), (29, 62), (22, 54), (16, 48), (9, 54), (2, 62)],
              fill=CRIMSON_DARK, outline=GOLD_BRIGHT)
    d.polygon([(4, 4), (27, 4), (27, 58), (22, 52), (16, 45), (9, 52), (4, 58)],
              fill=CRIMSON_MID, outline=GOLD_DARK)
    # Inner obsidian crest medallion
    d.ellipse([7, 12, 24, 32], fill=OBSIDIAN_DEEP, outline=GOLD_BRIGHT)
    # Golden Blood-Moon crescent
    d.ellipse([10, 15, 21, 27], fill=CRIMSON_BRIGHT)
    d.ellipse([13, 14, 23, 25], fill=OBSIDIAN_DEEP)
    # Twin golden fangs beneath crescent
    d.polygon([(12, 26), (14, 31), (15, 26)], fill=GOLD_BRIGHT)
    d.polygon([(17, 26), (18, 31), (20, 26)], fill=GOLD_BRIGHT)
    # Top hanging gold rod trim
    d.rectangle([0, 0, 31, 3], fill=GOLD_MID, outline=OBSIDIAN_DEEP)
    d.line([(2, 1), (29, 1)], fill=GOLD_BRIGHT)
    save_tex("vampire_banner_front", img)

    wjson(MOD_B / "vampire_banner.json", {
        "render_type": "minecraft:cutout",
        "textures": {
            "particle": "solarion:block/vampire_banner_front",
            "front": "solarion:block/vampire_banner_front",
            "rod": "solarion:block/gilded_obsidian_trim",
        },
        "elements": [
            {"from": [0, 13.5, 0.4], "to": [16, 15.8, 2.2],
             "faces": {s: {"texture": "#rod"} for s in ("north", "south", "east", "west", "up", "down")}},
            {"from": [1, -14, 1.0], "to": [15, 14, 1.8],
             "faces": {
                 "south": {"texture": "#front", "uv": [0, 0, 16, 16]},
                 "north": {"texture": "#front", "uv": [16, 0, 0, 16]},
                 "east": {"texture": "#rod"},
                 "west": {"texture": "#rod"},
             }},
        ],
    })
    wjson(BS / "vampire_banner.json", {
        "variants": {
            "facing=south": {"model": "solarion:block/vampire_banner"},
            "facing=west": {"model": "solarion:block/vampire_banner", "y": 90},
            "facing=north": {"model": "solarion:block/vampire_banner", "y": 180},
            "facing=east": {"model": "solarion:block/vampire_banner", "y": 270},
        }
    })
    wjson(MOD_I / "vampire_banner.json", {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "solarion:block/vampire_banner_front"},
    })


def make_royal_pedestal():
    all_faces = lambda t: {s: {"texture": t} for s in ("north", "south", "east", "west", "up", "down")}
    wjson(MOD_B / "royal_pedestal.json", {
        "render_type": "minecraft:cutout",
        "textures": {
            "particle": "solarion:block/gilded_obsidian_trim",
            "stone": "solarion:block/obsidian_ashlar",
            "gold": "solarion:block/gilded_obsidian_trim",
            "carpet": "solarion:block/crimson_velvet_carpet",
        },
        "elements": [
            {"from": [1, 0, 1], "to": [15, 3, 15], "faces": all_faces("#stone")},
            {"from": [3, 3, 3], "to": [13, 12, 13], "faces": all_faces("#gold")},
            {"from": [1.5, 12, 1.5], "to": [14.5, 15, 14.5], "faces": all_faces("#gold")},
            # Draped crimson velvet cushion & cloth overhang
            {"from": [2, 15, 2], "to": [14, 16, 14], "faces": all_faces("#carpet")},
            {"from": [3.5, 10, 1.3], "to": [12.5, 15, 2.0], "faces": all_faces("#carpet")},
            {"from": [3.5, 10, 14.0], "to": [12.5, 15, 14.7], "faces": all_faces("#carpet")},
            {"from": [1.3, 10, 3.5], "to": [2.0, 15, 12.5], "faces": all_faces("#carpet")},
            {"from": [14.0, 10, 3.5], "to": [14.7, 15, 12.5], "faces": all_faces("#carpet")},
        ],
    })
    wjson(BS / "royal_pedestal.json", {"variants": {"": {"model": "solarion:block/royal_pedestal"}}})
    wjson(MOD_I / "royal_pedestal.json", {"parent": "solarion:block/royal_pedestal"})


if __name__ == "__main__":
    make_obsidian_ashlar()
    make_gilded_obsidian_trim()
    make_crimson_marble_tile()
    make_obsidian_pillar()
    make_blood_slate_roof()
    make_crimson_velvet_carpet()
    make_stairs_assets()
    make_bloodflame_lantern()
    make_bloodflame_brazier()
    make_gothic_chandelier()
    make_arcane_bookshelf()
    make_bloodmoon_stained_glass()
    make_castle_balustrade()
    make_vampire_banner()
    make_royal_pedestal()
    make_crimson_lumina()
    make_blood_velvet_block()
    make_crimson_blood_fluid()
    make_elisabeth_throne_crest()
    print("Generated 19 high-contrast 32x32 Gothic castle blocks, blood fluid, animations, blockstates, and 3D models.")
