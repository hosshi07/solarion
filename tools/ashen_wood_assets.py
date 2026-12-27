#!/usr/bin/env python3
"""Generate all JSON blockstates, bespoke 3D models, tags, recipes, and loot tables for Ashen Wood."""
from __future__ import annotations

import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "src/main/resources"
ASSETS = RES / "assets/solarion"
DATA = RES / "data"


def write_json(path: Path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


# ---------------------------------------------------------------------------
# 1. Bespoke 3D Block Models: Door (8 variants), Fence (3), Fence Gate (4), Chest (1 + item)
# ---------------------------------------------------------------------------
def door_faces(tex: str, uv):
    return {d: {"texture": tex, "uv": uv} for d in ("north", "south", "east", "west", "up", "down")}


def make_door_models():
    def box(frm, to, tex, uv=None):
        el = {"from": frm, "to": to}
        if uv is None:
            el["faces"] = {d: {"texture": tex} for d in ("north", "south", "east", "west", "up", "down")}
        else:
            el["faces"] = door_faces(tex, uv)
        return el

    # Bottom half base elements (hinged on WEST side x=0..3.2, z=0..16 for vanilla bottom_left)
    bottom_els = [
        # Outer ash frame rails (thick 3.2px cathedral frame)
        box([0, 0, 0], [3.2, 16, 3.0], "#bottom", [0, 0, 3, 16]),
        box([0, 0, 13], [3.2, 16, 16], "#bottom", [13, 0, 16, 16]),
        box([0, 0, 3], [3.2, 3.0, 13], "#bottom", [3, 13, 13, 16]),
        box([0, 13.0, 3], [3.2, 16, 13], "#bottom", [3, 0, 13, 3]),
        # Recessed inner carved wood panel (2.0px thick)
        box([0.6, 3.0, 3.0], [2.6, 13.0, 13.0], "#bottom", [3, 3, 13, 13]),
        # Protruding wrought-iron diamond boss center
        box([0.2, 5.5, 6.2], [3.0, 10.5, 9.8], "#metal", [8, 0, 16, 8]),
        # Protruding wrought-iron lower hinge strap
        box([-0.25, 4.0, 0.0], [3.45, 6.0, 5.5], "#metal", [8, 0, 16, 4]),
        # Ornate gold/iron protruding ring latch handle (on free edge z=12..14.8)
        box([-0.45, 11.5, 12.2], [3.65, 14.5, 14.6], "#finial", [8, 8, 16, 16]),
    ]
    top_els = [
        # Outer ash frame rails (thick 3.2px cathedral frame)
        box([0, 0, 0], [3.2, 16, 3.0], "#top", [0, 0, 3, 16]),
        box([0, 0, 13], [3.2, 16, 16], "#top", [13, 0, 16, 16]),
        box([0, 0, 3], [3.2, 2.2, 13], "#top", [3, 14, 13, 16]),
        box([0, 13.2, 3], [3.2, 16, 13], "#top", [3, 0, 13, 3]),
        # Stepped inner gothic arch spandrels
        box([0.4, 11.4, 3.0], [2.8, 13.2, 5.4], "#top", [3, 3, 5, 5]),
        box([0.4, 11.4, 10.6], [2.8, 13.2, 13.0], "#top", [11, 3, 13, 5]),
        # Upper wrought-iron hinge strap
        box([-0.25, 10.2, 0.0], [3.45, 12.2, 5.0], "#metal", [8, 0, 16, 4]),
        # 3D wrought-iron lancet window grille vertical spears
        box([1.1, 2.2, 7.5], [2.1, 13.2, 8.5], "#metal", [8, 0, 16, 8]),
        box([1.2, 2.2, 5.0], [2.0, 11.4, 5.8], "#metal", [8, 0, 16, 8]),
        box([1.2, 2.2, 10.2], [2.0, 11.4, 11.0], "#metal", [8, 0, 16, 8]),
        # Horizontal iron grille crossbars + central diamond mullion
        box([1.1, 6.8, 3.0], [2.1, 7.8, 13.0], "#metal", [8, 0, 16, 4]),
        box([1.2, 3.8, 3.0], [2.0, 4.6, 13.0], "#metal", [8, 0, 16, 4]),
        box([0.85, 6.1, 6.8], [2.35, 8.5, 9.2], "#finial", [8, 8, 16, 16]),
    ]

    def mirror_z(els):
        out = []
        for el in els:
            f, t = el["from"], el["to"]
            nf = [f[0], f[1], round(16.0 - t[2], 3)]
            nt = [t[0], t[1], round(16.0 - f[2], 3)]
            out.append({"from": nf, "to": nt, "faces": el["faces"]})
        return out

    def rotate_open(els, hinge_right: bool):
        # Rotate 90 degrees around the door hinge corner to lie along the perpendicular wall
        out = []
        for el in els:
            f, t = el["from"], el["to"]
            if not hinge_right:
                # Hinge at (0, _, 0): swap x <-> z
                nf = [f[2], f[1], f[0]]
                nt = [t[2], t[1], t[0]]
            else:
                # Hinge at (0, _, 16): x' = 16 - z, z' = 16 - x
                nf = [round(16.0 - t[2], 3), f[1], round(16.0 - t[0], 3)]
                nt = [round(16.0 - f[2], 3), t[1], round(16.0 - f[0], 3)]
            out.append({"from": nf, "to": nt, "faces": el["faces"]})
        return out

    textures = {
        "particle": "solarion:block/ashen_door_bottom",
        "bottom": "solarion:block/ashen_door_bottom",
        "top": "solarion:block/ashen_door_top",
        "metal": "solarion:block/ashen_fence_detail",
        "finial": "solarion:block/ashen_fence_detail",
    }

    variants = {
        "ashen_door_bottom_left": bottom_els,
        "ashen_door_bottom_left_open": rotate_open(bottom_els, False),
        "ashen_door_bottom_right": mirror_z(bottom_els),
        "ashen_door_bottom_right_open": rotate_open(mirror_z(bottom_els), True),
        "ashen_door_top_left": top_els,
        "ashen_door_top_left_open": rotate_open(top_els, False),
        "ashen_door_top_right": mirror_z(top_els),
        "ashen_door_top_right_open": rotate_open(mirror_z(top_els), True),
    }
    for name, els in variants.items():
        write_json(ASSETS / f"models/block/{name}.json", {
            "ambientocclusion": False,
            "textures": textures,
            "elements": els,
        })

    # Door blockstate matching vanilla DoorBlock facing/half/hinge/open
    bs = {"variants": {}}
    y_map = {"east": 0, "south": 90, "west": 180, "north": 270}
    for facing, base_y in y_map.items():
        for half in ("lower", "upper"):
            part = "bottom" if half == "lower" else "top"
            for hinge in ("left", "right"):
                for op in ("false", "true"):
                    is_open = (op == "true")
                    if not is_open:
                        rot_y = base_y
                    elif hinge == "left":
                        rot_y = (base_y + 90) % 360
                    else:
                        rot_y = (base_y - 90) % 360
                    model = f"solarion:block/ashen_door_{part}_{hinge}" + ("_open" if is_open else "")
                    # Because our custom open variants already swing cleanly into place, keep base_y when open
                    # Wait: align with vanilla BlockState orientation by using base_y directly!
                    rot_y = base_y
                    key = f"facing={facing},half={half},hinge={hinge},open={op}"
                    entry = {"model": model}
                    if rot_y != 0:
                        entry["y"] = rot_y
                    bs["variants"][key] = entry
    write_json(ASSETS / "blockstates/ashen_door.json", bs)

    write_json(ASSETS / "models/item/ashen_door.json", {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "solarion:item/ashen_door"},
    })


def make_fence_models():
    textures = {
        "particle": "solarion:block/ashen_planks",
        "detail": "solarion:block/ashen_fence_detail",
    }

    def el(frm, to, uv):
        return {"from": frm, "to": to, "faces": door_faces("#detail", uv)}

    wood_uv = [0, 0, 8, 16]
    iron_uv = [8, 0, 16, 8]
    finial_uv = [8, 8, 16, 16]

    post_els = [
        # Stepped iron plinth base
        el([5.5, 0, 5.5], [10.5, 2.0, 10.5], iron_uv),
        # Main carved ash post
        el([6.0, 2.0, 6.0], [10.0, 14.0, 10.0], wood_uv),
        # Wrought-iron mid & collar bands
        el([5.7, 11.2, 5.7], [10.3, 12.6, 10.3], iron_uv),
        el([5.7, 4.5, 5.7], [10.3, 5.7, 10.3], iron_uv),
        # Pointed gothic spearhead finial cap
        el([6.6, 14.0, 6.6], [9.4, 15.6, 9.4], iron_uv),
        el([7.3, 15.6, 7.3], [8.7, 17.6, 8.7], finial_uv),
    ]
    side_els = [
        # Upper & lower ash timber rails extending north (z=0..8)
        el([7.0, 12.0, 0.0], [9.0, 14.2, 8.0], wood_uv),
        el([7.0, 4.0, 0.0], [9.0, 6.2, 8.0], wood_uv),
        # Vertical wrought-iron picket spears + spearhead tips
        el([7.5, 2.0, 1.5], [8.5, 14.6, 2.5], iron_uv),
        el([7.35, 14.6, 1.35], [8.65, 16.0, 2.65], finial_uv),
        el([7.5, 2.0, 4.2], [8.5, 15.2, 5.2], iron_uv),
        el([7.3, 15.2, 4.0], [8.7, 16.8, 5.4], finial_uv),
    ]

    write_json(ASSETS / "models/block/ashen_fence_post.json", {"textures": textures, "elements": post_els})
    write_json(ASSETS / "models/block/ashen_fence_side.json", {"textures": textures, "elements": side_els})

    # Inventory model showing two finial posts joined by gothic iron spear rails
    inv_els = []
    for ox in (-5.0, 5.0):
        for e in post_els:
            inv_els.append({
                "from": [round(e["from"][0] + ox, 3), e["from"][1], e["from"][2]],
                "to": [round(e["to"][0] + ox, 3), e["to"][1], e["to"][2]],
                "faces": e["faces"],
            })
    inv_els.extend([
        el([3.0, 12.0, 7.0], [13.0, 14.2, 9.0], wood_uv),
        el([3.0, 4.0, 7.0], [13.0, 6.2, 9.0], wood_uv),
        el([5.4, 2.0, 7.5], [6.4, 14.8, 8.5], iron_uv),
        el([7.5, 2.0, 7.5], [8.5, 15.6, 8.5], iron_uv),
        el([9.6, 2.0, 7.5], [10.6, 14.8, 8.5], iron_uv),
        el([7.3, 15.6, 7.3], [8.7, 17.0, 8.7], finial_uv),
    ])
    write_json(ASSETS / "models/block/ashen_fence_inventory.json", {
        "parent": "minecraft:block/block",
        "textures": textures,
        "elements": inv_els,
    })

    write_json(ASSETS / "blockstates/ashen_fence.json", {
        "multipart": [
            {"apply": {"model": "solarion:block/ashen_fence_post"}},
            {"when": {"north": "true"}, "apply": {"model": "solarion:block/ashen_fence_side", "uvlock": True}},
            {"when": {"east": "true"}, "apply": {"model": "solarion:block/ashen_fence_side", "y": 90, "uvlock": True}},
            {"when": {"south": "true"}, "apply": {"model": "solarion:block/ashen_fence_side", "y": 180, "uvlock": True}},
            {"when": {"west": "true"}, "apply": {"model": "solarion:block/ashen_fence_side", "y": 270, "uvlock": True}},
        ]
    })
    write_json(ASSETS / "models/item/ashen_fence.json", {"parent": "solarion:block/ashen_fence_inventory"})


def make_fence_gate_models():
    textures = {
        "particle": "solarion:block/ashen_planks",
        "detail": "solarion:block/ashen_fence_detail",
    }

    def el(frm, to, uv):
        return {"from": frm, "to": to, "faces": door_faces("#detail", uv)}

    wood_uv = [0, 0, 8, 16]
    iron_uv = [8, 0, 16, 8]
    finial_uv = [8, 8, 16, 16]

    def build(is_open: bool, y_off: float):
        dy = y_off
        els = [
            # Left & right outer posts with iron collars & golden finials
            el([0, 2 + dy, 6.5], [2.5, 16 + dy, 9.5], wood_uv),
            el([-0.2, 12.2 + dy, 6.3], [2.7, 13.6 + dy, 9.7], iron_uv),
            el([0.5, 16 + dy, 7.2], [2.0, 18.0 + dy, 8.8], finial_uv),
            el([13.5, 2 + dy, 6.5], [16, 16 + dy, 9.5], wood_uv),
            el([13.3, 12.2 + dy, 6.3], [16.2, 13.6 + dy, 9.7], iron_uv),
            el([14.0, 16 + dy, 7.2], [15.5, 18.0 + dy, 8.8], finial_uv),
        ]
        if not is_open:
            els.extend([
                # Stepped arch double gate leaves
                el([2.5, 4.0 + dy, 7.0], [13.5, 6.2 + dy, 9.0], wood_uv),
                el([2.5, 12.0 + dy, 7.0], [7.8, 14.2 + dy, 9.0], wood_uv),
                el([8.2, 12.0 + dy, 7.0], [13.5, 14.2 + dy, 9.0], wood_uv),
                el([5.0, 14.2 + dy, 7.0], [11.0, 16.0 + dy, 9.0], wood_uv),
                # Iron center meeting stiles + latch + spear pickets
                el([6.8, 3.8 + dy, 6.8], [7.8, 16.2 + dy, 9.2], iron_uv),
                el([8.2, 3.8 + dy, 6.8], [9.2, 16.2 + dy, 9.2], iron_uv),
                el([4.0, 4.5 + dy, 7.5], [4.9, 13.5 + dy, 8.5], iron_uv),
                el([11.1, 4.5 + dy, 7.5], [12.0, 13.5 + dy, 8.5], iron_uv),
                el([7.0, 8.8 + dy, 6.5], [9.0, 11.2 + dy, 9.5], finial_uv),
            ])
        else:
            # Open double leaves swung forward (+z)
            els.extend([
                el([0.2, 4.0 + dy, 9.5], [2.2, 14.2 + dy, 15.8], wood_uv),
                el([0.0, 12.0 + dy, 9.5], [2.4, 15.4 + dy, 15.9], iron_uv),
                el([13.8, 4.0 + dy, 9.5], [15.8, 14.2 + dy, 15.8], wood_uv),
                el([13.6, 12.0 + dy, 9.5], [16.0, 15.4 + dy, 15.9], iron_uv),
            ])
        return els

    write_json(ASSETS / "models/block/ashen_fence_gate.json", {"textures": textures, "elements": build(False, 0.0)})
    write_json(ASSETS / "models/block/ashen_fence_gate_open.json", {"textures": textures, "elements": build(True, 0.0)})
    write_json(ASSETS / "models/block/ashen_fence_gate_wall.json", {"textures": textures, "elements": build(False, -3.0)})
    write_json(ASSETS / "models/block/ashen_fence_gate_wall_open.json", {"textures": textures, "elements": build(True, -3.0)})

    variants = {}
    for facing, y in (("south", 0), ("west", 90), ("north", 180), ("east", 270)):
        for in_wall in ("false", "true"):
            for op in ("false", "true"):
                name = "ashen_fence_gate" + ("_wall" if in_wall == "true" else "") + ("_open" if op == "true" else "")
                entry = {"model": f"solarion:block/{name}", "uvlock": True}
                if y:
                    entry["y"] = y
                variants[f"facing={facing},in_wall={in_wall},open={op}"] = entry
    write_json(ASSETS / "blockstates/ashen_fence_gate.json", {"variants": variants})
    write_json(ASSETS / "models/item/ashen_fence_gate.json", {"parent": "solarion:block/ashen_fence_gate"})


def make_chest_models():
    write_json(ASSETS / "models/block/ashen_chest.json", {
        "textures": {"particle": "solarion:block/ashen_planks"}
    })
    write_json(ASSETS / "blockstates/ashen_chest.json", {
        "variants": {"": {"model": "solarion:block/ashen_chest"}}
    })
    write_json(ASSETS / "models/item/ashen_chest.json", {
        "parent": "minecraft:builtin/entity",
        "textures": {"particle": "solarion:block/ashen_planks"},
        "display": {
            "gui": {"rotation": [30, 45, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
            "head": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
            "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
            "thirdperson_righthand": {"rotation": [75, 315, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
            "firstperson_righthand": {"rotation": [0, 315, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
        },
    })


# ---------------------------------------------------------------------------
# 2. Companion Ashen Wood Blocks (logs, wood, stairs, slab, trapdoor, plate, button)
# ---------------------------------------------------------------------------
def make_companion_models():
    # Pillar blocks: ashen_wood, stripped_ashen_log, stripped_ashen_wood
    pillars = [
        ("ashen_wood", "solarion:block/ashen_log", "solarion:block/ashen_log"),
        ("stripped_ashen_log", "solarion:block/stripped_ashen_log_top", "solarion:block/stripped_ashen_log"),
        ("stripped_ashen_wood", "solarion:block/stripped_ashen_log", "solarion:block/stripped_ashen_log"),
    ]
    for name, end, side in pillars:
        write_json(ASSETS / f"models/block/{name}.json", {
            "parent": "minecraft:block/cube_column",
            "textures": {"end": end, "side": side},
        })
        write_json(ASSETS / f"models/block/{name}_horizontal.json", {
            "parent": "minecraft:block/cube_column_horizontal",
            "textures": {"end": end, "side": side},
        })
        write_json(ASSETS / f"blockstates/{name}.json", {
            "variants": {
                "axis=x": {"model": f"solarion:block/{name}_horizontal", "x": 90, "y": 90},
                "axis=y": {"model": f"solarion:block/{name}"},
                "axis=z": {"model": f"solarion:block/{name}_horizontal", "x": 90},
            }
        })
        write_json(ASSETS / f"models/item/{name}.json", {"parent": f"solarion:block/{name}"})

    planks_tex = {"bottom": "solarion:block/ashen_planks", "top": "solarion:block/ashen_planks", "side": "solarion:block/ashen_planks"}
    # Stairs
    write_json(ASSETS / "models/block/ashen_stairs.json", {"parent": "minecraft:block/stairs", "textures": planks_tex})
    write_json(ASSETS / "models/block/ashen_stairs_inner.json", {"parent": "minecraft:block/inner_stairs", "textures": planks_tex})
    write_json(ASSETS / "models/block/ashen_stairs_outer.json", {"parent": "minecraft:block/outer_stairs", "textures": planks_tex})
    st_vars = {}
    rot_map = {
        ("east", "bottom", "straight"): (0, 0),
        ("west", "bottom", "straight"): (0, 180),
        ("south", "bottom", "straight"): (0, 90),
        ("north", "bottom", "straight"): (0, 270),
        ("east", "bottom", "outer_right"): (0, 0),
        ("west", "bottom", "outer_right"): (0, 180),
        ("south", "bottom", "outer_right"): (0, 90),
        ("north", "bottom", "outer_right"): (0, 270),
        ("east", "bottom", "outer_left"): (0, 270),
        ("west", "bottom", "outer_left"): (0, 90),
        ("south", "bottom", "outer_left"): (0, 0),
        ("north", "bottom", "outer_left"): (0, 180),
        ("east", "bottom", "inner_right"): (0, 0),
        ("west", "bottom", "inner_right"): (0, 180),
        ("south", "bottom", "inner_right"): (0, 90),
        ("north", "bottom", "inner_right"): (0, 270),
        ("east", "bottom", "inner_left"): (0, 270),
        ("west", "bottom", "inner_left"): (0, 90),
        ("south", "bottom", "inner_left"): (0, 0),
        ("north", "bottom", "inner_left"): (0, 180),
        ("east", "top", "straight"): (180, 0),
        ("west", "top", "straight"): (180, 180),
        ("south", "top", "straight"): (180, 90),
        ("north", "top", "straight"): (180, 270),
        ("east", "top", "outer_right"): (180, 90),
        ("west", "top", "outer_right"): (180, 270),
        ("south", "top", "outer_right"): (180, 180),
        ("north", "top", "outer_right"): (180, 0),
        ("east", "top", "outer_left"): (180, 0),
        ("west", "top", "outer_left"): (180, 180),
        ("south", "top", "outer_left"): (180, 90),
        ("north", "top", "outer_left"): (180, 270),
        ("east", "top", "inner_right"): (180, 90),
        ("west", "top", "inner_right"): (180, 270),
        ("south", "top", "inner_right"): (180, 180),
        ("north", "top", "inner_right"): (180, 0),
        ("east", "top", "inner_left"): (180, 0),
        ("west", "top", "inner_left"): (180, 180),
        ("south", "top", "inner_left"): (180, 90),
        ("north", "top", "inner_left"): (180, 270),
    }
    for (f, h, sh), (rx, ry) in rot_map.items():
        m = "ashen_stairs" if sh == "straight" else ("ashen_stairs_inner" if sh.startswith("inner") else "ashen_stairs_outer")
        entry = {"model": f"solarion:block/{m}"}
        if rx:
            entry["x"] = rx
        if ry:
            entry["y"] = ry
        if rx or ry:
            entry["uvlock"] = True
        st_vars[f"facing={f},half={h},shape={sh}"] = entry
    write_json(ASSETS / "blockstates/ashen_stairs.json", {"variants": st_vars})
    write_json(ASSETS / "models/item/ashen_stairs.json", {"parent": "solarion:block/ashen_stairs"})

    # Slab
    write_json(ASSETS / "models/block/ashen_slab.json", {"parent": "minecraft:block/slab", "textures": planks_tex})
    write_json(ASSETS / "models/block/ashen_slab_top.json", {"parent": "minecraft:block/slab_top", "textures": planks_tex})
    write_json(ASSETS / "blockstates/ashen_slab.json", {
        "variants": {
            "type=bottom": {"model": "solarion:block/ashen_slab"},
            "type=double": {"model": "solarion:block/ashen_planks"},
            "type=top": {"model": "solarion:block/ashen_slab_top"},
        }
    })
    write_json(ASSETS / "models/item/ashen_slab.json", {"parent": "solarion:block/ashen_slab"})

    # Trapdoor (uses bespoke gothic iron lattice texture)
    td_tex = {"texture": "solarion:block/ashen_trapdoor"}
    write_json(ASSETS / "models/block/ashen_trapdoor_bottom.json", {"parent": "minecraft:block/template_orientable_trapdoor_bottom", "textures": td_tex})
    write_json(ASSETS / "models/block/ashen_trapdoor_top.json", {"parent": "minecraft:block/template_orientable_trapdoor_top", "textures": td_tex})
    write_json(ASSETS / "models/block/ashen_trapdoor_open.json", {"parent": "minecraft:block/template_orientable_trapdoor_open", "textures": td_tex})
    td_vars = {}
    for f, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for h in ("bottom", "top"):
            for op in ("false", "true"):
                m = f"solarion:block/ashen_trapdoor_{'open' if op == 'true' else h}"
                entry = {"model": m}
                if op == "true" and h == "top":
                    entry["x"] = 180
                    entry["y"] = (y + 180) % 360
                elif y:
                    entry["y"] = y
                td_vars[f"facing={f},half={h},open={op}"] = entry
    write_json(ASSETS / "blockstates/ashen_trapdoor.json", {"variants": td_vars})
    write_json(ASSETS / "models/item/ashen_trapdoor.json", {"parent": "solarion:block/ashen_trapdoor_bottom"})

    # Pressure Plate
    write_json(ASSETS / "models/block/ashen_pressure_plate.json", {"parent": "minecraft:block/pressure_plate_up", "textures": {"texture": "solarion:block/ashen_planks"}})
    write_json(ASSETS / "models/block/ashen_pressure_plate_down.json", {"parent": "minecraft:block/pressure_plate_down", "textures": {"texture": "solarion:block/ashen_planks"}})
    write_json(ASSETS / "blockstates/ashen_pressure_plate.json", {
        "variants": {
            "powered=false": {"model": "solarion:block/ashen_pressure_plate"},
            "powered=true": {"model": "solarion:block/ashen_pressure_plate_down"},
        }
    })
    write_json(ASSETS / "models/item/ashen_pressure_plate.json", {"parent": "solarion:block/ashen_pressure_plate"})

    # Button
    write_json(ASSETS / "models/block/ashen_button.json", {"parent": "minecraft:block/button", "textures": {"texture": "solarion:block/ashen_planks"}})
    write_json(ASSETS / "models/block/ashen_button_pressed.json", {"parent": "minecraft:block/button_pressed", "textures": {"texture": "solarion:block/ashen_planks"}})
    write_json(ASSETS / "models/block/ashen_button_inventory.json", {"parent": "minecraft:block/button_inventory", "textures": {"texture": "solarion:block/ashen_planks"}})
    btn_vars = {}
    for face, x in (("floor", 0), ("wall", 90), ("ceiling", 180)):
        for f, y in (("east", 90), ("west", 270), ("south", 180), ("north", 0)):
            for pw in ("false", "true"):
                m = "solarion:block/ashen_button_pressed" if pw == "true" else "solarion:block/ashen_button"
                entry = {"model": m}
                if x:
                    entry["x"] = x
                if y:
                    entry["y"] = y
                if face == "wall":
                    entry["uvlock"] = True
                btn_vars[f"face={face},facing={f},powered={pw}"] = entry
    write_json(ASSETS / "blockstates/ashen_button.json", {"variants": btn_vars})
    write_json(ASSETS / "models/item/ashen_button.json", {"parent": "solarion:block/ashen_button_inventory"})


# ---------------------------------------------------------------------------
# 3. Tags (blocks & items — unlocks vanilla sticks, tools, crafting table, charcoal, etc.)
# ---------------------------------------------------------------------------
def make_tags():
    ashen_logs = [
        "solarion:ashen_log",
        "solarion:ashen_wood",
        "solarion:stripped_ashen_log",
        "solarion:stripped_ashen_wood",
    ]
    write_json(DATA / "solarion/tags/blocks/ashen_logs.json", {"replace": False, "values": ashen_logs})
    write_json(DATA / "solarion/tags/items/ashen_logs.json", {"replace": False, "values": ashen_logs})

    def add_pair(tag_path: str, values: list[str]):
        for kind in ("blocks", "items"):
            write_json(DATA / f"minecraft/tags/{kind}/{tag_path}.json", {"replace": False, "values": values})

    add_pair("logs_that_burn", ["#solarion:ashen_logs"])
    add_pair("logs", ["#solarion:ashen_logs"])
    add_pair("planks", ["solarion:ashen_planks"])
    add_pair("wooden_stairs", ["solarion:ashen_stairs"])
    add_pair("wooden_slabs", ["solarion:ashen_slab"])
    add_pair("wooden_fences", ["solarion:ashen_fence"])
    add_pair("fence_gates", ["solarion:ashen_fence_gate"])
    add_pair("wooden_doors", ["solarion:ashen_door"])
    add_pair("wooden_trapdoors", ["solarion:ashen_trapdoor"])
    add_pair("wooden_pressure_plates", ["solarion:ashen_pressure_plate"])
    add_pair("wooden_buttons", ["solarion:ashen_button"])

    write_json(DATA / "forge/tags/blocks/chests/wooden.json", {"replace": False, "values": ["solarion:ashen_chest"]})
    write_json(DATA / "forge/tags/items/chests/wooden.json", {"replace": False, "values": ["solarion:ashen_chest"]})

    axe_path = DATA / "minecraft/tags/blocks/mineable/axe.json"
    axe_values = [
        "solarion:ashen_log", "solarion:ashen_planks",
        "solarion:ashen_wood", "solarion:stripped_ashen_log", "solarion:stripped_ashen_wood",
        "solarion:ashen_stairs", "solarion:ashen_slab",
        "solarion:ashen_fence", "solarion:ashen_fence_gate",
        "solarion:ashen_door", "solarion:ashen_trapdoor",
        "solarion:ashen_pressure_plate", "solarion:ashen_button", "solarion:ashen_chest",
    ]
    write_json(axe_path, {"replace": False, "values": axe_values})


# ---------------------------------------------------------------------------
# 4. Recipes (all 12 Solarion wood recipes + vanilla chest fallback override)
# ---------------------------------------------------------------------------
def make_recipes():
    r = DATA / "solarion/recipes"
    write_json(r / "ashen_planks.json", {
        "type": "minecraft:crafting_shapeless",
        "group": "planks",
        "ingredients": [{"tag": "solarion:ashen_logs"}],
        "result": {"item": "solarion:ashen_planks", "count": 4},
    })
    write_json(r / "ashen_wood.json", {
        "type": "minecraft:crafting_shaped",
        "group": "bark",
        "pattern": ["##", "##"],
        "key": {"#": {"item": "solarion:ashen_log"}},
        "result": {"item": "solarion:ashen_wood", "count": 3},
    })
    write_json(r / "stripped_ashen_wood.json", {
        "type": "minecraft:crafting_shaped",
        "group": "bark",
        "pattern": ["##", "##"],
        "key": {"#": {"item": "solarion:stripped_ashen_log"}},
        "result": {"item": "solarion:stripped_ashen_wood", "count": 3},
    })
    write_json(r / "ashen_stairs.json", {
        "type": "minecraft:crafting_shaped",
        "group": "wooden_stairs",
        "pattern": ["#  ", "## ", "###"],
        "key": {"#": {"item": "solarion:ashen_planks"}},
        "result": {"item": "solarion:ashen_stairs", "count": 4},
    })
    write_json(r / "ashen_slab.json", {
        "type": "minecraft:crafting_shaped",
        "group": "wooden_slab",
        "pattern": ["###"],
        "key": {"#": {"item": "solarion:ashen_planks"}},
        "result": {"item": "solarion:ashen_slab", "count": 6},
    })
    write_json(r / "ashen_fence.json", {
        "type": "minecraft:crafting_shaped",
        "group": "wooden_fence",
        "pattern": ["W#W", "W#W"],
        "key": {"W": {"item": "solarion:ashen_planks"}, "#": {"item": "minecraft:stick"}},
        "result": {"item": "solarion:ashen_fence", "count": 3},
    })
    write_json(r / "ashen_fence_gate.json", {
        "type": "minecraft:crafting_shaped",
        "group": "wooden_fence_gate",
        "pattern": ["#W#", "#W#"],
        "key": {"W": {"item": "solarion:ashen_planks"}, "#": {"item": "minecraft:stick"}},
        "result": {"item": "solarion:ashen_fence_gate", "count": 1},
    })
    write_json(r / "ashen_door.json", {
        "type": "minecraft:crafting_shaped",
        "group": "wooden_door",
        "pattern": ["##", "##", "##"],
        "key": {"#": {"item": "solarion:ashen_planks"}},
        "result": {"item": "solarion:ashen_door", "count": 3},
    })
    write_json(r / "ashen_trapdoor.json", {
        "type": "minecraft:crafting_shaped",
        "group": "wooden_trapdoor",
        "pattern": ["###", "###"],
        "key": {"#": {"item": "solarion:ashen_planks"}},
        "result": {"item": "solarion:ashen_trapdoor", "count": 2},
    })
    write_json(r / "ashen_pressure_plate.json", {
        "type": "minecraft:crafting_shaped",
        "group": "wooden_pressure_plate",
        "pattern": ["##"],
        "key": {"#": {"item": "solarion:ashen_planks"}},
        "result": {"item": "solarion:ashen_pressure_plate", "count": 1},
    })
    write_json(r / "ashen_button.json", {
        "type": "minecraft:crafting_shapeless",
        "group": "wooden_button",
        "ingredients": [{"item": "solarion:ashen_planks"}],
        "result": {"item": "solarion:ashen_button", "count": 1},
    })
    write_json(r / "ashen_chest.json", {
        "type": "minecraft:crafting_shaped",
        "group": "chests",
        "pattern": ["###", "# #", "###"],
        "key": {"#": {"item": "solarion:ashen_planks"}},
        "result": {"item": "solarion:ashen_chest", "count": 1},
    })
    # Vanilla chest recipe override: yields to solarion:ashen_chest when all 8 planks are ashen planks
    write_json(DATA / "minecraft/recipes/chest.json", {
        "type": "solarion:vanilla_chest_fallback",
        "category": "misc",
        "key": {"#": {"tag": "minecraft:planks"}},
        "pattern": ["###", "# #", "###"],
        "result": {"item": "minecraft:chest"},
        "show_notification": True,
    })


# ---------------------------------------------------------------------------
# 5. Loot Tables for all 12 new blocks
# ---------------------------------------------------------------------------
def make_loot_tables():
    lt = DATA / "solarion/loot_tables/blocks"
    simple = [
        "ashen_wood", "stripped_ashen_log", "stripped_ashen_wood",
        "ashen_stairs", "ashen_fence", "ashen_fence_gate",
        "ashen_trapdoor", "ashen_pressure_plate", "ashen_button",
    ]
    for name in simple:
        write_json(lt / f"{name}.json", {
            "type": "minecraft:block",
            "pools": [{
                "rolls": 1,
                "entries": [{"type": "minecraft:item", "name": f"solarion:{name}"}],
                "conditions": [{"condition": "minecraft:survives_explosion"}],
            }],
        })
    write_json(lt / "ashen_slab.json", {
        "type": "minecraft:block",
        "pools": [{
            "rolls": 1,
            "entries": [{
                "type": "minecraft:item",
                "name": "solarion:ashen_slab",
                "functions": [
                    {
                        "function": "minecraft:set_count",
                        "count": 2,
                        "conditions": [{
                            "condition": "minecraft:block_state_property",
                            "block": "solarion:ashen_slab",
                            "properties": {"type": "double"},
                        }],
                    },
                    {"function": "minecraft:explosion_decay"},
                ],
            }],
        }],
    })
    write_json(lt / "ashen_door.json", {
        "type": "minecraft:block",
        "pools": [{
            "rolls": 1,
            "entries": [{
                "type": "minecraft:item",
                "name": "solarion:ashen_door",
                "conditions": [{
                    "condition": "minecraft:block_state_property",
                    "block": "solarion:ashen_door",
                    "properties": {"half": "lower"},
                }],
            }],
            "conditions": [{"condition": "minecraft:survives_explosion"}],
        }],
    })
    write_json(lt / "ashen_chest.json", {
        "type": "minecraft:block",
        "pools": [{
            "rolls": 1,
            "entries": [{
                "type": "minecraft:item",
                "name": "solarion:ashen_chest",
                "functions": [{"function": "minecraft:copy_name", "source": "block_entity"}],
            }],
            "conditions": [{"condition": "minecraft:survives_explosion"}],
        }],
    })


def main():
    make_door_models()
    make_fence_models()
    make_fence_gate_models()
    make_chest_models()
    make_companion_models()
    make_tags()
    make_recipes()
    make_loot_tables()
    print("Generated all Ashen Wood blockstates, models, tags, recipes, and loot tables.")


if __name__ == "__main__":
    main()
