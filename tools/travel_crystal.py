"""Rebuild the pedestal and inventory model. The floating gem uses CrystalClient in-world."""
import json
from pathlib import Path

assets = Path(__file__).resolve().parents[1] / "src/main/resources/assets/solarion"
textures = {"particle": "minecraft:block/polished_blackstone", "stone": "#particle",
            "trim": "minecraft:block/gold_block", "core": "minecraft:block/blue_ice",
            "rim": "minecraft:block/crying_obsidian"}
parts = []


def cut(start, end, texture, axis=None, angle=45):
    part = {"from": start, "to": end, "faces": {
        face: {"texture": "#" + texture} for face in "up down east west north south".split()}}
    if axis:
        part["rotation"] = {"axis": axis, "angle": angle, "origin": [8, (start[1]+end[1])/2, 8]}
    parts.append(part)


def write(folder):
    target = assets / "models" / folder / "travel_crystal.json"
    target.write_text(json.dumps({"parent": "minecraft:block/block", "textures": textures,
                                  "elements": parts}, indent=2) + "\n", encoding="utf8")


cut([1,0,1], [15,1,15], "stone")
cut([1.5,1,1.5], [14.5,1.5,14.5], "trim")
cut([2,1.5,2], [14,2,14], "stone")
cut([3,2,3], [13,2.4,13], "trim", "y")
cut([3.5,2.4,3.5], [12.5,2.8,12.5], "rim", "y")
cut([6,2.8,6], [10,3,10], "trim", "y")
for x in (2,12):
    for z in (2,12):
        cut([x,2,z], [x+2,3.5,z+2], "stone")
        cut([x+.25,3.5,z+.25], [x+1.75,4,z+1.75], "trim")
write("block")
cut([6,6,6], [10,14,10], "core", "y")
for y in (6,14):
    cut([6.6,y-1.4,6.6], [9.4,y+1.4,9.4], "core", "z")
for x in (3,12):
    cut([x,9,7.5], [x+1,11,8.5], "trim")
write("item")
