"""Build Solarion's Heretic Forest Gothic chapel ruin structure template. Python 3, no dependencies."""
import gzip
from pathlib import Path
from struct import pack


def string(value):
    raw = value.encode()
    return pack(">H", len(raw)) + raw


def encode(value):
    if isinstance(value, bool):
        return 1, pack(">b", value)
    if isinstance(value, int):
        return 3, pack(">i", value)
    if isinstance(value, float):
        return 6, pack(">d", value)
    if isinstance(value, str):
        return 8, string(value)
    if isinstance(value, list):
        entries = [encode(v) for v in value]
        kind = entries[0][0] if entries else 0
        assert all(t == kind for t, _ in entries)
        return 9, pack(">bi", kind, len(value)) + b"".join(v for _, v in entries)
    if isinstance(value, dict):
        result = bytearray()
        for name, child in value.items():
            kind, data = encode(child)
            result += bytes([kind]) + string(name) + data
        return 10, bytes(result) + b"\0"
    raise TypeError(value)


blocks = {}
palette = []
entities = []


def put(x, y, z, block, nbt=None, **props):
    name = block if ":" in block else "minecraft:" + block
    state = {"Name": name}
    if props:
        state["Properties"] = props
    if state not in palette:
        palette.append(state)
    entry = {"pos": [x, y, z], "state": palette.index(state)}
    if nbt:
        entry["nbt"] = nbt
    blocks[x, y, z] = entry


W, H, D = 15, 11, 19
cobble = "solarion:gothic_cobble"
turf = "solarion:ashen_turf"
soil = "solarion:ashen_soil"
log = "solarion:ashen_log"
planks = "solarion:ashen_planks"
fence = "solarion:iron_fence"
lantern = "solarion:gothic_lantern"
grave = "solarion:gravestone"
cross = "solarion:stone_cross"

# Clear air volume and lay weathered Gothic chapel floor + surrounding ashen yard
for x in range(W):
    for z in range(D):
        inside = (2 <= x <= 12) and (3 <= z <= 16)
        if inside:
            if (x + z) % 5 == 0 and (x, z) != (7, 14):
                floor = soil if (x * 3 + z) % 2 else "cracked_deepslate_tiles"
            elif x in (6, 7, 8) and 3 <= z <= 14:
                floor = "deepslate_tiles"
            else:
                floor = cobble
        else:
            floor = cobble if (x in (6, 7, 8) and z < 3) else turf
        put(x, 0, z, floor)
        for y in range(1, H):
            put(x, y, z, "air")

# Exterior perimeter wrought iron fence (partially ruined)
for x in range(W):
    for z in (0, D - 1):
        if z == 0 and x in (6, 7, 8):
            continue
        if (x + z) % 4 != 1:
            put(x, 1, z, fence)
for z in range(1, D - 1):
    for x in (0, W - 1):
        if (x + z) % 5 != 2:
            put(x, 1, z, fence)

# Entrance corner pillars with lanterns
for x in (5, 9):
    put(x, 1, 0, cobble)
    put(x, 2, 0, cobble)
    put(x, 3, 0, lantern, hanging="false", waterlogged="false")

# Chapel walls (ruined height profile)
for z in range(3, 17):
    for x in (2, 12):
        max_y = 6 if z in (3, 7, 11, 16) else (5 if (x + z) % 3 != 0 else 4)
        if z in (5, 9, 13):
            # Tall Gothic window slits
            put(x, 1, z, cobble)
            put(x, 2, z, fence)
            put(x, 3, z, "red_stained_glass_pane" if z == 9 else "gray_stained_glass_pane")
            put(x, 4, z, fence)
            if max_y >= 5:
                put(x, 5, z, cobble)
        else:
            for y in range(1, max_y + 1):
                put(x, y, z, "cracked_deepslate_bricks" if (y + z) % 4 == 0 else cobble)

# Back apse wall (z = 16) with Gothic arch pinnacle
for x in range(2, 13):
    dist = abs(x - 7)
    max_y = 9 - dist if dist <= 4 else 5
    for y in range(1, max_y + 1):
        if dist == 0 and y in (4, 5, 6):
            put(x, y, 16, "red_stained_glass_pane" if y == 5 else fence)
        elif dist == 1 and y in (4, 5):
            put(x, y, 16, "gray_stained_glass_pane")
        else:
            put(x, y, 16, "chiseled_deepslate" if (dist == 0 and y == 7) else cobble)

# Front facade (z = 3) with pointed Gothic archway
for x in range(2, 13):
    dist = abs(x - 7)
    if dist <= 1:
        # Open doorway up to y=4, pointed arch above
        for y in range(5 + (1 if dist == 0 else 0), 9 - dist):
            put(x, y, 3, cobble)
    else:
        max_y = 8 - dist if dist <= 3 else 5
        for y in range(1, max_y + 1):
            put(x, y, 3, cobble)

# Collapsed wooden roof rafters & hanging lanterns
for z in (7, 11):
    for x in range(3, 12):
        if (x + z) % 5 != 0:
            put(x, 6, z, log, axis="x")
    put(7, 5, z, lantern, hanging="true", waterlogged="false")

# Broken pews inside the nave
for z in (6, 9, 12):
    for x in (4, 5, 9, 10):
        if (x + z) % 4 != 0:
            put(x, 1, z, planks)

# Stone altar at the back apse with Stone Cross, lanterns, and loot chest
for x in range(5, 10):
    put(x, 1, 14, cobble)
    put(x, 1, 15, cobble)
put(7, 2, 15, cross, facing="north")
put(5, 2, 15, lantern, hanging="false", waterlogged="false")
put(9, 2, 15, lantern, hanging="false", waterlogged="false")
put(7, 2, 14, "chest", {"id": "minecraft:chest", "LootTable": "solarion:chests/heretic_ruin"},
    facing="north", type="single", waterlogged="false")

# Yard gravestones and Gothic flora
for x, z, block, facing in [
    (2, 1, grave, "north"),
    (12, 1, cross, "north"),
    (1, 8, grave, "west"),
    (13, 10, grave, "east"),
    (1, 14, cross, "west"),
]:
    put(x, 1, z, block, facing=facing)

for x, z, plant in [
    (3, 2, "solarion:pale_nightshade"),
    (11, 2, "solarion:pale_nightshade"),
    (1, 4, "solarion:blood_briar"),
    (13, 6, "solarion:blood_briar"),
    (4, 14, "solarion:pale_nightshade"),
    (10, 14, "solarion:blood_briar"),
    (1, 12, "solarion:withered_grass"),
    (13, 14, "solarion:withered_grass"),
]:
    put(x, 1, z, plant)

def foe(x, z, name):
    entities.append({
        "pos": [x + 0.5, 1.0, z + 0.5],
        "blockPos": [x, 1, z],
        "nbt": {"id": "solarion:" + name, "PersistenceRequired": True},
    })

foe(7, 8, "frankenstein")
foe(7, 13, "vampire")
foe(4, 2, "werewolf")
foe(10, 2, "ghoul")

template = {
    "DataVersion": 3465,
    "size": [W, H, D],
    "palette": palette,
    "blocks": list(blocks.values()),
    "entities": entities,
}
path = Path(__file__).resolve().parents[1] / "src/main/resources/data/solarion/structures/heretic_ruin.nbt"
path.parent.mkdir(parents=True, exist_ok=True)
path.write_bytes(gzip.compress(b"\x0a\x00\x00" + encode(template)[1], mtime=0))
print("Generated", path)
