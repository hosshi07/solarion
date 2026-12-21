"""Build Solarion's original single-piece jigsaw template. Python 3, no dependencies."""
import gzip
from pathlib import Path
from struct import pack

# A small NBT writer for the tag types used by structure templates.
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
    entry = {"pos": [x,y,z], "state": palette.index(state)}
    if nbt:
        entry["nbt"] = nbt
    blocks[x,y,z] = entry

def foe(x, z, name, **overrides):
    data = {"id":"solarion:"+name, "PersistenceRequired":True}
    if overrides:
        data["ForgeData"] = {"solarion_resistance":overrides}
    entities.append({"pos":[x+.5,1.,z+.5],"blockPos":[x,1,z],"nbt":data})

stone = "deepslate_bricks"
trim = "oxidized_cut_copper"
gold = "cut_copper"
for x in range(19):
    for z in range(25):
        tile = "polished_deepslate" if (x+z)%2 else "deepslate_tiles"
        if x in (6,12) or z in (3,11,21):
            tile = trim
        radius = abs(x-9)+abs(z-17)
        if radius in (2,4):
            tile = gold
        if radius == 0 or (x in (6,12) and z in (3,11,21)):
            tile = "sea_lantern"
        put(x,0,z,tile)
        for y in range(1,8):
            wall = x in (0,18) or z == 24 or (z in (0,10) and abs(x-9)>2)
            if wall and y<=5:
                b = trim if y==5 else stone
                if y in (2,3) and x in (0,18) and z%4==2:
                    b = "cyan_stained_glass"
            elif y==6 and z>=10:
                b = "purple_stained_glass" if radius<=3 else "deepslate_tiles"
            else:
                b = "air"
            put(x,y,z,b)

# Entrance and inner gate. Small flowering beds line the courtyard.
for z in (0,10):
    for x in range(6,13):
        for y in range(4+int(abs(x-9)<2),7):
            put(x,y,z,trim if y==6 else stone)
    for x in (6,12):
        for y in range(1,7):
            put(x,y,z,"chiseled_deepslate" if y in (1,5) else "polished_basalt", **({} if y in (1,5) else {"axis":"y"}))
        put(x,7,z,"sea_lantern")
    put(9,5,z,"amethyst_block")
for x in (2,3,15,16):
    for z in range(2,9):
        put(x,0,z,"grass_block")
        put(x,1,z,"solarion:light_bloom")
for x in (4,14):
    for z in (5,14,20):
        for y in range(1,7):
            put(x,y,z,["chiseled_deepslate",stone,"sea_lantern",stone,trim,"chiseled_deepslate"][y-1])
for x in range(7,12):
    put(x,1,22,trim)
    put(x,1,23,"chiseled_deepslate")
for x in (7,11):
    put(x,2,22,"sea_lantern")
    put(x,3,22,"amethyst_block")
put(9,2,22,"chest",{"id":"minecraft:chest","LootTable":"solarion:chests/petal_vault"},facing="north",type="single",waterlogged="false")
foe(5,6,"sprout")
foe(13,7,"sprout",ORDER=1.25)
foe(9,15,"briar")
foe(13,19,"vesper")
template = {"DataVersion":3465,"size":[19,8,25],"palette":palette,"blocks":list(blocks.values()),"entities":entities}
path = Path(__file__).resolve().parents[1] / "src/main/resources/data/solarion/structures/petal_vault.nbt"
path.parent.mkdir(parents=True, exist_ok=True)
path.write_bytes(gzip.compress(b"\x0a\x00\x00" + encode(template)[1], mtime=0))
