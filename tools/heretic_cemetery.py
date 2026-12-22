"""Build Solarion's Heretic Forest Gothic Cemetery structure template. Python 3, no dependencies."""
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


def foe(x, z, name):
    entities.append({
        "pos": [x + 0.5, 1.0, z + 0.5],
        "blockPos": [x, 1, z],
        "nbt": {"id": "solarion:" + name, "PersistenceRequired": True},
    })


W, H, D = 13, 7, 13
cobble = "solarion:gothic_cobble"
turf = "solarion:ashen_turf"
soil = "solarion:ashen_soil"
fence = "solarion:iron_fence"
lantern = "solarion:gothic_lantern"
grave = "solarion:gravestone"
cross = "solarion:stone_cross"

# Ground slab and clear air volume
for x in range(W):
    for z in range(D):
        path = (x in (5, 6, 7) and z <= 9) or (z == 6 and 2 <= x <= 10)
        if path:
            floor = "cracked_deepslate_tiles" if (x + z) % 4 == 0 else cobble
        elif (x in (2, 3, 9, 10)) and (z in (3, 4, 8, 9)):
            floor = soil
        else:
            floor = turf
        put(x, 0, z, floor)
        for y in range(1, H):
            put(x, y, z, "air")

# Wrought-iron perimeter fence with stone corner pillars and front gate
for x in range(W):
    for z in (0, D - 1):
        if z == 0 and x in (5, 6, 7):
            continue
        if x in (0, W - 1):
            put(x, 1, z, cobble)
            put(x, 2, z, cobble)
            if (x, z) in ((0, 0), (W - 1, 0), (0, D - 1), (W - 1, D - 1)):
                put(x, 3, z, lantern, hanging="false", waterlogged="false")
        elif (x + z) % 6 != 2:
            put(x, 1, z, fence)

for z in range(1, D - 1):
    for x in (0, W - 1):
        if (x + z) % 5 != 3:
            put(x, 1, z, fence)

# Front Gothic gate archway
for x in (4, 8):
    for y in range(1, 5):
        put(x, y, 0, cobble)
    put(x, 5, 0, lantern, hanging="false", waterlogged="false")
for x in (5, 6, 7):
    put(x, 4 if x != 6 else 5, 0, cobble)
put(6, 4, 0, lantern, hanging="true", waterlogged="false")

# Grave rows
for x, z, block, facing in [
    (2, 2, grave, "south"),
    (3, 2, cross, "south"),
    (9, 2, cross, "south"),
    (10, 2, grave, "south"),
    (2, 7, grave, "north"),
    (3, 7, grave, "north"),
    (9, 7, grave, "north"),
    (10, 7, cross, "north"),
]:
    put(x, 1, z, block, facing=facing)

# Rear shrine altar with stone cross, lanterns & loot chest
for x in (4, 5, 6, 7, 8):
    put(x, 1, 10, cobble)
    put(x, 1, 11, cobble)
put(6, 2, 11, cross, facing="north")
put(4, 2, 11, lantern, hanging="false", waterlogged="false")
put(8, 2, 11, lantern, hanging="false", waterlogged="false")
put(6, 2, 10, "chest", {"id": "minecraft:chest", "LootTable": "solarion:chests/heretic_ruin"},
    facing="north", type="single", waterlogged="false")

# Eerie Gothic flora
for x, z, plant in [
    (2, 4, "solarion:pale_nightshade"),
    (10, 4, "solarion:pale_nightshade"),
    (3, 8, "solarion:blood_briar"),
    (9, 8, "solarion:blood_briar"),
    (1, 10, "solarion:withered_grass"),
    (11, 10, "solarion:withered_grass"),
    (1, 5, "solarion:withered_grass"),
    (11, 5, "solarion:withered_grass"),
]:
    put(x, 1, z, plant)

# Guardian mobs
foe(3, 5, "ghoul")
foe(9, 5, "ghoul")
foe(6, 8, "werewolf")

template = {
    "DataVersion": 3465,
    "size": [W, H, D],
    "palette": palette,
    "blocks": list(blocks.values()),
    "entities": entities,
}
path = Path(__file__).resolve().parents[1] / "src/main/resources/data/solarion/structures/heretic_cemetery.nbt"
path.parent.mkdir(parents=True, exist_ok=True)
path.write_bytes(gzip.compress(b"\x0a\x00\x00" + encode(template)[1], mtime=0))
print("Generated", path)
