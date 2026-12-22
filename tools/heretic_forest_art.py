"""Generate Gothic textures, particle sprites, blockstates, and 3D block/item models for Heretic Forest.
Run from the Solarion repo root with Pillow: python tools/heretic_forest_art.py
"""
from PIL import Image
from pathlib import Path
import json
import random

ASSETS = Path("src/main/resources/assets/solarion")
TEX_BLOCK = ASSETS / "textures/block"
TEX_PARTICLE = ASSETS / "textures/particle"
MODELS_BLOCK = ASSETS / "models/block"
MODELS_ITEM = ASSETS / "models/item"
BLOCKSTATES = ASSETS / "blockstates"
PARTICLES = ASSETS / "particles"

for p in (TEX_BLOCK, TEX_PARTICLE, MODELS_BLOCK, MODELS_ITEM, BLOCKSTATES, PARTICLES):
    p.mkdir(parents=True, exist_ok=True)


def write_json(path: Path, data: dict):
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def clamp(v: int) -> int:
    return max(0, min(255, v))


def rgba(r: int, g: int, b: int, a: int = 255):
    return (clamp(r), clamp(g), clamp(b), clamp(a))


def save_tex(name: str, img: Image.Image, folder: Path = TEX_BLOCK):
    img.save(folder / f"{name}.png")


def make_ashen_soil():
    rng = random.Random(101)
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for y in range(16):
        for x in range(16):
            base = 66 + rng.randint(-10, 10)
            if (x * 7 + y * 13) % 11 == 0:
                base -= 10
            elif (x * 5 + y * 3) % 17 == 0:
                base += 12
            px[x, y] = rgba(base, base + 1, base + 4)
    save_tex("ashen_soil", img)


def make_ashen_turf():
    rng = random.Random(102)
    top = Image.new("RGBA", (16, 16))
    tpx = top.load()
    for y in range(16):
        for x in range(16):
            base = 86 + rng.randint(-12, 12)
            if (x + y * 3) % 7 == 0:
                base -= 12
            if rng.random() < 0.14:
                base += 14
            tpx[x, y] = rgba(base - 2, base, base + 5)
    save_tex("ashen_turf_top", top)

    side = Image.new("RGBA", (16, 16))
    spx = side.load()
    soil_rng = random.Random(101)
    hang = [3, 4, 5, 3, 2, 4, 6, 4, 3, 5, 4, 3, 5, 6, 4, 3]
    for y in range(16):
        for x in range(16):
            if y < hang[x]:
                base = 84 + rng.randint(-10, 10) - y * 2
                spx[x, y] = rgba(base - 2, base, base + 5)
            elif y == hang[x]:
                base = 52 + rng.randint(-6, 6)
                spx[x, y] = rgba(base, base + 1, base + 4)
            else:
                base = 64 + soil_rng.randint(-10, 10)
                if (x * 7 + y * 13) % 11 == 0:
                    base -= 10
                spx[x, y] = rgba(base, base + 1, base + 4)
    save_tex("ashen_turf_side", side)


def make_gothic_cobble():
    rng = random.Random(103)
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for y in range(16):
        for x in range(16):
            mortar = (y in (0, 8)) or (y < 8 and x in (0, 8)) or (y >= 8 and x in (4, 12))
            if mortar:
                c = 34 + rng.randint(-4, 4)
                px[x, y] = rgba(c, c + 1, c + 4)
            else:
                bevel = 8 if (y in (1, 9)) else (-8 if y in (7, 15) else 0)
                c = 68 + bevel + rng.randint(-8, 8)
                if rng.random() < 0.08:
                    c -= 14
                px[x, y] = rgba(c, c + 2, c + 6)
    save_tex("gothic_cobble", img)


def make_ashen_log():
    rng = random.Random(104)
    side = Image.new("RGBA", (16, 16))
    px = side.load()
    ridges = [0, 1, 0, -1, 0, 1, 1, -1, 0, 1, 0, -1, 0, 1, -1, 0]
    for y in range(16):
        for x in range(16):
            shift = (x + (1 if (y // 4) % 2 else 0)) % 16
            r = ridges[shift]
            base = 64 + r * 14 + rng.randint(-6, 6)
            if r == -1 and rng.random() < 0.5:
                base -= 10
            px[x, y] = rgba(base - 2, base, base + 4)
    save_tex("ashen_log", side)

    top = Image.new("RGBA", (16, 16))
    tpx = top.load()
    for y in range(16):
        for x in range(16):
            dx = abs(x - 7.5)
            dy = abs(y - 7.5)
            d = max(dx, dy)
            if d > 6.6:
                c = 50 + rng.randint(-5, 5)
            elif int(d) % 2 == 0:
                c = 84 + rng.randint(-6, 6)
            else:
                c = 68 + rng.randint(-6, 6)
            tpx[x, y] = rgba(c - 1, c, c + 3)
    save_tex("ashen_log_top", top)


def make_ashen_planks():
    rng = random.Random(105)
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for y in range(16):
        for x in range(16):
            seam = (y % 4 == 0) or ((y // 4) % 2 == 0 and x == 0) or ((y // 4) % 2 == 1 and x == 8)
            if seam:
                c = 46 + rng.randint(-4, 4)
            else:
                c = 88 + (6 if y % 4 == 1 else -4 if y % 4 == 3 else 0) + rng.randint(-6, 6)
            px[x, y] = rgba(c - 1, c, c + 4)
    save_tex("ashen_planks", img)


def make_ashen_leaves():
    rng = random.Random(106)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y in range(16):
        for x in range(16):
            hole = ((x * 5 + y * 9) % 13 == 0) or ((x * 3 + y * 7) % 11 == 0)
            if hole:
                continue
            shade = 96 + rng.randint(-18, 18)
            if (x + y) % 3 == 0:
                shade -= 14
            px[x, y] = rgba(shade - 2, shade, shade + 6, 255)
    save_tex("ashen_leaves", img)


def make_withered_grass():
    rng = random.Random(107)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    blades = [
        (3, 15, -1, 7), (5, 15, 0, 10), (7, 15, 1, 9),
        (9, 15, -1, 11), (11, 15, 1, 8), (13, 15, 1, 6),
    ]
    for sx, sy, lean, h in blades:
        for i in range(h):
            x = sx + (lean if i > h // 2 else 0)
            y = sy - i
            if 0 <= x < 16 and 0 <= y < 16:
                c = 78 + i * 3 + rng.randint(-6, 6)
                px[x, y] = rgba(c + 2, c, c - 2, 255)
    save_tex("withered_grass", img)


def make_blood_briar():
    rng = random.Random(108)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    stems = [
        (4, 15), (4, 14), (5, 13), (6, 12), (6, 11), (5, 10), (4, 9), (4, 8),
        (11, 15), (11, 14), (10, 13), (9, 12), (9, 11), (10, 10), (11, 9), (12, 8),
        (7, 15), (7, 14), (8, 13), (8, 12), (7, 11), (7, 10), (8, 9), (8, 8), (7, 7),
        (5, 12), (9, 10), (6, 9), (10, 11), (8, 6),
    ]
    for x, y in stems:
        c = 54 + rng.randint(-6, 8)
        px[x, y] = rgba(c, c + 1, c + 3, 255)
    # Dark crimson buds & blossoms
    buds = [(4, 7), (3, 8), (5, 8), (7, 5), (8, 5), (7, 6), (8, 6), (12, 7), (11, 7), (12, 8), (6, 10), (10, 9)]
    for x, y in buds:
        px[x, y] = rgba(154 + rng.randint(-16, 16), 24 + rng.randint(-6, 10), 40 + rng.randint(-8, 10), 255)
    for x, y in [(7, 5), (4, 7), (12, 7)]:
        px[x, y] = rgba(206, 48, 68, 255)
    save_tex("blood_briar", img)


def make_pale_nightshade():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    stem = [(8, 15), (8, 14), (8, 13), (7, 12), (7, 11), (7, 10), (8, 9), (8, 8), (9, 7), (10, 7)]
    for x, y in stem:
        px[x, y] = rgba(68, 76, 84, 255)
    # Leaves
    for x, y in [(6, 13), (5, 13), (9, 12), (10, 11), (6, 10)]:
        px[x, y] = rgba(82, 92, 100, 255)
    # Pale glowing bell petals
    glow_outer = [(9, 8), (10, 8), (11, 8), (9, 9), (11, 9), (8, 10), (12, 10), (5, 8), (6, 8), (5, 9)]
    glow_core = [(10, 9), (10, 10), (9, 10), (6, 9)]
    for x, y in glow_outer:
        px[x, y] = rgba(146, 206, 232, 255)
    for x, y in glow_core:
        px[x, y] = rgba(224, 248, 255, 255)
    save_tex("pale_nightshade", img)


def make_gravestone_textures():
    rng = random.Random(109)
    stone = Image.new("RGBA", (16, 16))
    spx = stone.load()
    for y in range(16):
        for x in range(16):
            c = 84 + rng.randint(-9, 9)
            if (x * 7 + y * 5) % 13 == 0:
                c -= 14
            spx[x, y] = rgba(c, c + 2, c + 6)
    save_tex("gravestone_stone", stone)

    front = stone.copy()
    fpx = front.load()
    # Carved gothic arch border and cross emblem
    for y in range(2, 14):
        fpx[2, y] = rgba(46, 48, 54)
        fpx[13, y] = rgba(46, 48, 54)
    for x in range(3, 13):
        fpx[x, 2] = rgba(46, 48, 54)
        fpx[x, 13] = rgba(46, 48, 54)
    for y in range(4, 11):
        fpx[7, y] = rgba(42, 44, 50)
        fpx[8, y] = rgba(52, 54, 62)
    for x in range(5, 11):
        fpx[x, 6] = rgba(42, 44, 50)
    # Weathering crack
    for x, y in [(10, 3), (11, 4), (11, 5), (12, 6)]:
        fpx[x, y] = rgba(36, 38, 44)
    save_tex("gravestone_front", front)


def make_iron_fence_texture():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    iron = rgba(36, 38, 44, 255)
    hi = rgba(68, 72, 82, 255)
    # Horizontal rails
    for x in range(16):
        px[x, 4] = iron
        px[x, 5] = hi
        px[x, 12] = iron
        px[x, 13] = hi
    # Vertical gothic spears
    for bx in (2, 7, 8, 13):
        for y in range(1, 16):
            px[bx, y] = iron if y % 3 else hi
    # Spear tips
    for bx in (2, 7, 13):
        px[bx, 0] = hi
        if bx > 0:
            px[bx - 1, 2] = iron
        if bx < 15:
            px[bx + 1, 2] = iron
    save_tex("iron_fence", img)


def make_gothic_lantern_texture():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    iron = rgba(36, 38, 44, 255)
    hi = rgba(70, 74, 84, 255)
    # Lantern body (bottom-left 6x9 region used by vanilla lantern template UV)
    for x in range(0, 6):
        for y in range(2, 9):
            px[x, y] = iron
    for x in range(1, 5):
        for y in range(3, 8):
            px[x, y] = rgba(120, 196, 224, 255)
    for x in range(2, 4):
        for y in range(4, 7):
            px[x, y] = rgba(226, 250, 255, 255)
    # Cap and base (top-left & side)
    for x in range(0, 6):
        px[x, 2] = hi
        px[x, 8] = iron
    for x in range(1, 5):
        px[x, 0] = iron
        px[x, 1] = hi
    # Chain pixels (right side of lantern atlas)
    for y in range(0, 14):
        if y % 3 != 2:
            px[11, y] = iron
            px[12, y] = hi
            px[13, y] = iron
    save_tex("gothic_lantern", img)


def make_particles():
    for idx, pts in enumerate([
        [(3, 3), (4, 3), (3, 4), (4, 4), (5, 4)],
        [(2, 3), (3, 2), (4, 3), (3, 4), (4, 4)],
    ]):
        img = Image.new("RGBA", (8, 8), (0, 0, 0, 0))
        px = img.load()
        for x, y in pts:
            px[x, y] = rgba(215, 220, 228, 255)
        save_tex(f"heretic_ash_{idx}", img, TEX_PARTICLE)

    for idx, radius in enumerate([3.2, 2.6]):
        img = Image.new("RGBA", (8, 8), (0, 0, 0, 0))
        px = img.load()
        for y in range(8):
            for x in range(8):
                d = ((x - 3.5) ** 2 + (y - 3.5) ** 2) ** 0.5
                if d <= radius:
                    a = int(255 * (1.0 - d / (radius + 0.5)))
                    px[x, y] = rgba(220, 245, 255, a)
        save_tex(f"heretic_mist_{idx}", img, TEX_PARTICLE)

    write_json(PARTICLES / "heretic_ash.json", {"textures": ["solarion:heretic_ash_0", "solarion:heretic_ash_1"]})
    write_json(PARTICLES / "heretic_mist.json", {"textures": ["solarion:heretic_mist_0", "solarion:heretic_mist_1"]})


def make_models_and_blockstates():
    # Simple cubes
    for name in ("ashen_soil", "gothic_cobble", "ashen_planks"):
        write_json(MODELS_BLOCK / f"{name}.json", {
            "parent": "minecraft:block/cube_all",
            "textures": {"all": f"solarion:block/{name}"}
        })
        write_json(BLOCKSTATES / f"{name}.json", {
            "variants": {"": {"model": f"solarion:block/{name}"}}
        })
        write_json(MODELS_ITEM / f"{name}.json", {"parent": f"solarion:block/{name}"})

    # Ashen turf (top/side/bottom)
    write_json(MODELS_BLOCK / "ashen_turf.json", {
        "parent": "minecraft:block/cube_bottom_top",
        "textures": {
            "top": "solarion:block/ashen_turf_top",
            "bottom": "solarion:block/ashen_soil",
            "side": "solarion:block/ashen_turf_side"
        }
    })
    write_json(BLOCKSTATES / "ashen_turf.json", {"variants": {"": {"model": "solarion:block/ashen_turf"}}})
    write_json(MODELS_ITEM / "ashen_turf.json", {"parent": "solarion:block/ashen_turf"})

    # Ashen log (pillar)
    write_json(MODELS_BLOCK / "ashen_log.json", {
        "parent": "minecraft:block/cube_column",
        "textures": {"end": "solarion:block/ashen_log_top", "side": "solarion:block/ashen_log"}
    })
    write_json(MODELS_BLOCK / "ashen_log_horizontal.json", {
        "parent": "minecraft:block/cube_column_horizontal",
        "textures": {"end": "solarion:block/ashen_log_top", "side": "solarion:block/ashen_log"}
    })
    write_json(BLOCKSTATES / "ashen_log.json", {
        "variants": {
            "axis=x": {"model": "solarion:block/ashen_log_horizontal", "x": 90, "y": 90},
            "axis=y": {"model": "solarion:block/ashen_log"},
            "axis=z": {"model": "solarion:block/ashen_log_horizontal", "x": 90}
        }
    })
    write_json(MODELS_ITEM / "ashen_log.json", {"parent": "solarion:block/ashen_log"})

    # Ashen leaves
    write_json(MODELS_BLOCK / "ashen_leaves.json", {
        "parent": "minecraft:block/leaves",
        "render_type": "minecraft:cutout_mipped",
        "textures": {"all": "solarion:block/ashen_leaves"}
    })
    write_json(BLOCKSTATES / "ashen_leaves.json", {"variants": {"": {"model": "solarion:block/ashen_leaves"}}})
    write_json(MODELS_ITEM / "ashen_leaves.json", {"parent": "solarion:block/ashen_leaves"})

    # Plants (cross)
    for plant in ("withered_grass", "blood_briar", "pale_nightshade"):
        write_json(MODELS_BLOCK / f"{plant}.json", {
            "parent": "minecraft:block/cross",
            "render_type": "minecraft:cutout",
            "textures": {"cross": f"solarion:block/{plant}"}
        })
        write_json(BLOCKSTATES / f"{plant}.json", {"variants": {"": {"model": f"solarion:block/{plant}"}}})
        write_json(MODELS_ITEM / f"{plant}.json", {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": f"solarion:block/{plant}"}
        })

    # Custom 3D Gravestone (stepped plinth + carved gothic arch slab)
    write_json(MODELS_BLOCK / "gravestone.json", {
        "textures": {
            "stone": "solarion:block/gravestone_stone",
            "front": "solarion:block/gravestone_front",
            "particle": "solarion:block/gravestone_stone"
        },
        "elements": [
            {
                "from": [1, 0, 4], "to": [15, 2, 12],
                "faces": {
                    "north": {"texture": "#stone"}, "south": {"texture": "#stone"},
                    "east": {"texture": "#stone"}, "west": {"texture": "#stone"},
                    "up": {"texture": "#stone"}, "down": {"texture": "#stone"}
                }
            },
            {
                "from": [2.5, 2, 5.5], "to": [13.5, 12, 10.5],
                "faces": {
                    "north": {"texture": "#front", "uv": [2, 2, 14, 14]},
                    "south": {"texture": "#stone"},
                    "east": {"texture": "#stone"}, "west": {"texture": "#stone"},
                    "up": {"texture": "#stone"}, "down": {"texture": "#stone"}
                }
            },
            {
                "from": [4, 12, 5.5], "to": [12, 14, 10.5],
                "faces": {
                    "north": {"texture": "#stone"}, "south": {"texture": "#stone"},
                    "east": {"texture": "#stone"}, "west": {"texture": "#stone"},
                    "up": {"texture": "#stone"}
                }
            },
            {
                "from": [6, 14, 6], "to": [10, 15.5, 10],
                "faces": {
                    "north": {"texture": "#stone"}, "south": {"texture": "#stone"},
                    "east": {"texture": "#stone"}, "west": {"texture": "#stone"},
                    "up": {"texture": "#stone"}
                }
            }
        ]
    })
    write_json(BLOCKSTATES / "gravestone.json", {
        "variants": {
            "facing=north": {"model": "solarion:block/gravestone"},
            "facing=east": {"model": "solarion:block/gravestone", "y": 90},
            "facing=south": {"model": "solarion:block/gravestone", "y": 180},
            "facing=west": {"model": "solarion:block/gravestone", "y": 270}
        }
    })
    write_json(MODELS_ITEM / "gravestone.json", {"parent": "solarion:block/gravestone"})

    # Custom 3D Stone Cross
    write_json(MODELS_BLOCK / "stone_cross.json", {
        "textures": {
            "stone": "solarion:block/gravestone_stone",
            "particle": "solarion:block/gravestone_stone"
        },
        "elements": [
            {
                "from": [3, 0, 5], "to": [13, 2, 11],
                "faces": {
                    "north": {"texture": "#stone"}, "south": {"texture": "#stone"},
                    "east": {"texture": "#stone"}, "west": {"texture": "#stone"},
                    "up": {"texture": "#stone"}, "down": {"texture": "#stone"}
                }
            },
            {
                "from": [6.5, 2, 6.5], "to": [9.5, 16, 9.5],
                "faces": {
                    "north": {"texture": "#stone"}, "south": {"texture": "#stone"},
                    "east": {"texture": "#stone"}, "west": {"texture": "#stone"},
                    "up": {"texture": "#stone"}
                }
            },
            {
                "from": [3, 10.5, 6.75], "to": [13, 13, 9.25],
                "faces": {
                    "north": {"texture": "#stone"}, "south": {"texture": "#stone"},
                    "east": {"texture": "#stone"}, "west": {"texture": "#stone"},
                    "up": {"texture": "#stone"}, "down": {"texture": "#stone"}
                }
            }
        ]
    })
    write_json(BLOCKSTATES / "stone_cross.json", {
        "variants": {
            "facing=north": {"model": "solarion:block/stone_cross"},
            "facing=east": {"model": "solarion:block/stone_cross", "y": 90},
            "facing=south": {"model": "solarion:block/stone_cross", "y": 180},
            "facing=west": {"model": "solarion:block/stone_cross", "y": 270}
        }
    })
    write_json(MODELS_ITEM / "stone_cross.json", {"parent": "solarion:block/stone_cross"})

    # Iron Fence (IronBarsBlock multipart)
    write_json(MODELS_BLOCK / "iron_fence_post.json", {
        "parent": "minecraft:block/iron_bars_post",
        "render_type": "minecraft:cutout",
        "textures": {"bars": "solarion:block/iron_fence", "particle": "solarion:block/iron_fence"}
    })
    write_json(MODELS_BLOCK / "iron_fence_post_ends.json", {
        "parent": "minecraft:block/iron_bars_post_ends",
        "render_type": "minecraft:cutout",
        "textures": {"edge": "solarion:block/iron_fence", "particle": "solarion:block/iron_fence"}
    })
    write_json(MODELS_BLOCK / "iron_fence_cap.json", {
        "parent": "minecraft:block/iron_bars_cap",
        "render_type": "minecraft:cutout",
        "textures": {"bars": "solarion:block/iron_fence", "edge": "solarion:block/iron_fence", "particle": "solarion:block/iron_fence"}
    })
    write_json(MODELS_BLOCK / "iron_fence_cap_alt.json", {
        "parent": "minecraft:block/iron_bars_cap_alt",
        "render_type": "minecraft:cutout",
        "textures": {"bars": "solarion:block/iron_fence", "edge": "solarion:block/iron_fence", "particle": "solarion:block/iron_fence"}
    })
    write_json(MODELS_BLOCK / "iron_fence_side.json", {
        "parent": "minecraft:block/iron_bars_side",
        "render_type": "minecraft:cutout",
        "textures": {"bars": "solarion:block/iron_fence", "edge": "solarion:block/iron_fence", "particle": "solarion:block/iron_fence"}
    })
    write_json(MODELS_BLOCK / "iron_fence_side_alt.json", {
        "parent": "minecraft:block/iron_bars_side_alt",
        "render_type": "minecraft:cutout",
        "textures": {"bars": "solarion:block/iron_fence", "edge": "solarion:block/iron_fence", "particle": "solarion:block/iron_fence"}
    })
    write_json(BLOCKSTATES / "iron_fence.json", {
        "multipart": [
            {"apply": {"model": "solarion:block/iron_fence_post_ends"}},
            {"when": {"north": "false", "east": "false", "south": "false", "west": "false"}, "apply": {"model": "solarion:block/iron_fence_post"}},
            {"when": {"north": "true", "east": "false", "south": "false", "west": "false"}, "apply": {"model": "solarion:block/iron_fence_cap"}},
            {"when": {"north": "false", "east": "true", "south": "false", "west": "false"}, "apply": {"model": "solarion:block/iron_fence_cap", "y": 90}},
            {"when": {"north": "false", "east": "false", "south": "true", "west": "false"}, "apply": {"model": "solarion:block/iron_fence_cap_alt"}},
            {"when": {"north": "false", "east": "false", "south": "false", "west": "true"}, "apply": {"model": "solarion:block/iron_fence_cap_alt", "y": 90}},
            {"when": {"north": "true"}, "apply": {"model": "solarion:block/iron_fence_side"}},
            {"when": {"east": "true"}, "apply": {"model": "solarion:block/iron_fence_side", "y": 90}},
            {"when": {"south": "true"}, "apply": {"model": "solarion:block/iron_fence_side_alt"}},
            {"when": {"west": "true"}, "apply": {"model": "solarion:block/iron_fence_side_alt", "y": 90}}
        ]
    })
    write_json(MODELS_ITEM / "iron_fence.json", {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "solarion:block/iron_fence"}
    })

    # Gothic Lantern
    write_json(MODELS_BLOCK / "gothic_lantern.json", {
        "parent": "minecraft:block/template_lantern",
        "render_type": "minecraft:cutout",
        "textures": {"lantern": "solarion:block/gothic_lantern"}
    })
    write_json(MODELS_BLOCK / "gothic_lantern_hanging.json", {
        "parent": "minecraft:block/template_hanging_lantern",
        "render_type": "minecraft:cutout",
        "textures": {"lantern": "solarion:block/gothic_lantern"}
    })
    write_json(BLOCKSTATES / "gothic_lantern.json", {
        "variants": {
            "hanging=false": {"model": "solarion:block/gothic_lantern"},
            "hanging=true": {"model": "solarion:block/gothic_lantern_hanging"}
        }
    })
    write_json(MODELS_ITEM / "gothic_lantern.json", {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "solarion:block/gothic_lantern"}
    })


if __name__ == "__main__":
    make_ashen_soil()
    make_ashen_turf()
    make_gothic_cobble()
    make_ashen_log()
    make_ashen_planks()
    make_ashen_leaves()
    make_withered_grass()
    make_blood_briar()
    make_pale_nightshade()
    make_gravestone_textures()
    make_iron_fence_texture()
    make_gothic_lantern_texture()
    make_particles()
    make_models_and_blockstates()
    print("Generated Heretic Forest textures, particle sprites, blockstates, and models.")
