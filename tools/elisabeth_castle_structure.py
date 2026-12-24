"""Generate Elisabeth's 3-story Gothic Castle structure NBT and coordinate layout manifest.
Pure Python stdlib (no external deps). Run from solarion root:
    python tools/elisabeth_castle_structure.py
"""
import gzip
import json
import math
from pathlib import Path
from struct import pack

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources"
ORIGIN = (-44, 62, -6)  # World min corner. Local pos = (x - ORIGIN[0], y - ORIGIN[1], z - ORIGIN[2])
DIMS = (89, 68, 114)    # World X: [-44..44], Y: [62..129], Z: [-6..107]

# --- NBT binary encoder (Minecraft 1.20.1 DataVersion 3465) ---
def _nbt_str(s: str) -> bytes:
    b = s.encode("utf-8")
    return pack(">H", len(b)) + b


def _nbt_val(v):
    if isinstance(v, bool):
        return 1, pack(">b", 1 if v else 0)
    if isinstance(v, int):
        return 3, pack(">i", v)
    if isinstance(v, str):
        return 8, _nbt_str(v)
    if isinstance(v, list):
        items = [_nbt_val(x) for x in v]
        tid = items[0][0] if items else 0
        return 9, pack(">bi", tid, len(items)) + b"".join(b for _, b in items)
    body = b"".join(bytes([k]) + _nbt_str(n) + b for n, x in v.items() for k, b in [_nbt_val(x)])
    return 10, body + b"\x00"


# --- Block placement helpers ---
blocks: dict[tuple[int, int, int], tuple[str, dict]] = {}
palette: list[dict] = []
palette_idx: dict[str, int] = {}

F1 = 64  # Ground/1F solid floor Y (player feet at 65)
F2 = 78  # 2F solid floor Y (player feet at 79)
F3 = 92  # 3F solid floor Y (player feet at 93)

# High-contrast custom Solarion Gothic block shorthand (32x32 + 3D models)
BS = "solarion:obsidian_ashlar"
CB = "solarion:obsidian_ashlar"
PB = "solarion:obsidian_pillar"
GB = "solarion:gilded_obsidian_trim"
DS = "solarion:crimson_marble_tile"
CDS = "solarion:obsidian_ashlar"
BR = "solarion:obsidian_ashlar"
RN = "solarion:blood_slate_roof"
DR = "dark_oak_planks"
OBS = "obsidian"
COBS = "crying_obsidian"
RW = "solarion:blood_velvet_block"
RC = "solarion:crimson_velvet_carpet"
RG = "solarion:bloodmoon_stained_glass"
PG = "solarion:bloodmoon_stained_glass"
BG = "black_stained_glass"
TG = "tinted_glass"
SL = "solarion:crimson_lumina"
FL = "solarion:crimson_lumina"
SF = "solarion:bloodflame_lantern"
LN = "solarion:bloodflame_lantern"
ER = "end_rod"
CH = "chain"
GC = "gold_block"
AM = "amethyst_block"
LAVA = "solarion:crimson_blood"
CREST = "solarion:elisabeth_throne_crest"
BSL = "solarion:arcane_bookshelf"
QRT = "chiseled_quartz_block"
BAL = "solarion:castle_balustrade"
BANNER = "solarion:vampire_banner"
STAIR_CARPET = "solarion:crimson_carpet_stairs"
STAIR_STONE = "solarion:obsidian_castle_stairs"
PEDESTAL = "solarion:royal_pedestal"
CHANDELIER = "solarion:gothic_chandelier"
BRAZIER = "solarion:bloodflame_brazier"


def put(x: int, y: int, z: int, name: str, **states):
    if "chest" in name.lower():
        raise ValueError(f"Chest blocks are forbidden in Step 1 structure NBT: {name}")
    ox, oy, oz = ORIGIN
    lx, ly, lz = x - ox, y - oy, z - oz
    if not (0 <= lx < DIMS[0] and 0 <= ly < DIMS[1] and 0 <= lz < DIMS[2]):
        raise ValueError(f"Block out of bounds: world=({x},{y},{z}) local=({lx},{ly},{lz}) dims={DIMS}")
    full = name if ":" in name else "minecraft:" + name
    if states:
        props = {k: str(v).lower() if isinstance(v, bool) else str(v) for k, v in states.items()}
        blocks[(x, y, z)] = (full, props)
    else:
        blocks[(x, y, z)] = (full, {})


def clear(x: int, y: int, z: int):
    blocks.pop((x, y, z), None)


def fill(x0: int, y0: int, z0: int, x1: int, y1: int, z1: int, name: str, **states):
    for x in range(min(x0, x1), max(x0, x1) + 1):
        for y in range(min(y0, y1), max(y0, y1) + 1):
            for z in range(min(z0, z1), max(z0, z1) + 1):
                put(x, y, z, name, **states)


def carve(x0: int, y0: int, z0: int, x1: int, y1: int, z1: int):
    for x in range(min(x0, x1), max(x0, x1) + 1):
        for y in range(min(y0, y1), max(y0, y1) + 1):
            for z in range(min(z0, z1), max(z0, z1) + 1):
                clear(x, y, z)


def floor_tile(x: int, z: int, accent: str = DS) -> str:
    h = (x * 73856093 ^ z * 19349663) & 15
    if (x + z) % 2 == 0:
        return accent if h < 12 else CDS
    return BS if h < 13 else CB


def wall_block(x: int, y: int, z: int, base: str = BS) -> str:
    h = (x * 19349663 ^ y * 83492791 ^ z * 73856093) & 31
    if base == BS and h < 4:
        return CB
    if base == BS and h == 4:
        return GB
    return base


def pillar(x: int, y0: int, y1: int, z: int, base=PB, accent=GB):
    for y in range(y0, y1 + 1):
        if y in (y0, y1, y0 + (y1 - y0) // 2):
            put(x, y, z, accent)
        else:
            put(x, y, z, base, axis="y")


def brazier(x: int, y: int, z: int, soul: bool = True):
    put(x, y, z, GB)
    put(x, y + 1, z, BRAZIER)


def chandelier(x: int, top_y: int, z: int, drop: int = 3, light_block: str = SL):
    for y in range(top_y, top_y - drop, -1):
        put(x, y, z, CH, axis="y", waterlogged="false")
    put(x, top_y - drop, z, CHANDELIER)


def pedestal(x: int, y: int, z: int):
    """Bespoke 3D royal velvet altar plinth marking a Step 2 treasure chest spot (no chest block in Step 1)."""
    put(x, y, z, PEDESTAL)
    for dx, dz in ((-1, 0), (1, 0), (0, -1), (0, 1)):
        if (x + dx, y - 1, z + dz) in blocks:
            put(x + dx, y - 1, z + dz, GB)


def spire(cx: int, z_center: int, base_y: int, shaft_h: int, roof_h: int, radius: int = 2,
          light_color: str = RG, tip: str = ER):
    """Black Gothic turret spire with crimson-slit windows and pointed red-nether-brick roof."""
    for y in range(base_y, base_y + shaft_h):
        for dx in range(-radius, radius + 1):
            for dz in range(-radius, radius + 1):
                m = max(abs(dx), abs(dz))
                if m != radius:
                    continue
                if abs(dx) == radius and abs(dz) == radius:
                    put(cx + dx, y, z_center + dz, GB if y % 6 == 0 else PB)
                    continue
                b = PB if y % 5 == 0 else wall_block(cx + dx, y, z_center + dz)
                if (dx == 0 or dz == 0) and (y - base_y) % 5 in (2, 3):
                    b = light_color
                put(cx + dx, y, z_center + dz, b)
        # Interior glow behind slit windows
        if (y - base_y) % 5 in (2, 3):
            put(cx, y, z_center, SL)
    # Battlement corbel collar
    collar_y = base_y + shaft_h
    for dx in range(-radius - 1, radius + 2):
        for dz in range(-radius - 1, radius + 2):
            if max(abs(dx), abs(dz)) == radius + 1 and (dx + dz) % 2 == 0:
                put(cx + dx, collar_y, z_center + dz, PB)
            elif max(abs(dx), abs(dz)) <= radius:
                put(cx + dx, collar_y, z_center + dz, GB if max(abs(dx), abs(dz)) == radius else BR)
    # Pointed conical spire roof
    for i in range(roof_h):
        t = 1.0 - i / max(1, roof_h - 1)
        r = max(0, int(round((radius + 1) * t)))
        ry = collar_y + 1 + i
        if r == 0:
            put(cx, ry, z_center, GB if i == roof_h - 1 else RN)
        else:
            for dx in range(-r, r + 1):
                for dz in range(-r, r + 1):
                    if abs(dx) + abs(dz) <= r + 1 and max(abs(dx), abs(dz)) == r:
                        put(cx + dx, ry, z_center + dz, RN if (i % 3 != 0) else OBS)
    if collar_y + roof_h + 1 < ORIGIN[1] + DIMS[1]:
        put(cx, collar_y + roof_h + 1, z_center, tip)


def arch_wall_z(x0: int, x1: int, y0: int, y1: int, z: int, opening_half_w: int, opening_h: int,
                fill_b=BS, trim_b=GB, glass=None):
    for x in range(x0, x1 + 1):
        for y in range(y0, y1 + 1):
            ax = abs(x - (x0 + x1) // 2)
            thresh = opening_h - max(0, ax - 1)
            if ax <= opening_half_w and (y - y0) < thresh:
                if glass:
                    put(x, y, z, glass)
                continue
            if ax == opening_half_w + 1 and (y - y0) <= thresh:
                put(x, y, z, trim_b)
            elif ax <= opening_half_w and (y - y0) == thresh:
                put(x, y, z, trim_b)
            else:
                put(x, y, z, wall_block(x, y, z, fill_b))


def gothic_window_x(x: int, y0: int, y1: int, z_center: int, half_w: int = 1, glass=RG):
    for dz in range(-half_w, half_w + 1):
        for y in range(y0, y1 + 1):
            if y == y1 and abs(dz) == half_w:
                put(x, y, z_center + dz, PB)
            else:
                put(x, y, z_center + dz, glass)
        put(x, y0 - 1, z_center + dz, GB)
        put(x, y1 + 1, z_center + dz, PB)


def gothic_window_z(x_center: int, y0: int, y1: int, z: int, half_w: int = 1, glass=RG):
    for dx in range(-half_w, half_w + 1):
        for y in range(y0, y1 + 1):
            if y == y1 and abs(dx) == half_w:
                put(x_center + dx, y, z, PB)
            else:
                put(x_center + dx, y, z, glass)
        put(x_center + dx, y0 - 1, z, GB)
        put(x_center + dx, y1 + 1, z, PB)


def build_box_room(x0: int, x1: int, z0: int, z1: int, fy: int, ceil_y: int,
                   floor_accent=DS, wall_mat=BS, border_mat=GB):
    """Build enclosed stone box room: floor at fy, walls fy+1..ceil_y-1, ceiling at ceil_y."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            put(x, fy, z, floor_tile(x, z, floor_accent))
            put(x, ceil_y, z, BS if (x + z) % 2 else BR)
            if x in (x0, x1) or z in (z0, z1):
                for y in range(fy + 1, ceil_y):
                    if y in (fy + 1, ceil_y - 1) and (x % 4 == 0 or z % 4 == 0):
                        put(x, y, z, border_mat)
                    else:
                        put(x, y, z, wall_block(x, y, z, wall_mat))


def make_stair_z(x0: int, x1: int, z_start: int, y_start: int, z_end: int, y_end: int,
                 carpet: bool = True, balustrade: bool = True):
    """Smooth no-jump StairBlock staircase ascending +Z (facing=south, half=bottom) with generous headroom."""
    steps = abs(z_end - z_start) + 1
    dy = y_end - y_start
    assert abs(dy) == steps - 1 or abs(dy) == steps, f"Non-unit slope: dz={steps} dy={dy}"
    dz_dir = 1 if z_end >= z_start else -1
    step_facing = "south" if dz_dir > 0 else "north"
    step_count = abs(dy) + 1
    for i in range(step_count):
        z = z_start + i * dz_dir
        y = y_start + (i if dy >= 0 else -i)
        for x in range(x0, x1 + 1):
            put(x, y - 1, z, BS)
            carve(x, y + 1, z, x, y + 6, z)
            if balustrade and x in (x0, x1):
                put(x, y, z, GB)
                put(x, y + 1, z, BAL)
                if i % 4 == 0:
                    put(x, y + 2, z, LN, hanging="false", waterlogged="false")
            elif carpet and x0 + 1 <= x <= x1 - 1:
                put(x, y, z, STAIR_CARPET, facing=step_facing, half="bottom",
                    shape="straight", waterlogged="false")
            else:
                put(x, y, z, STAIR_STONE, facing=step_facing, half="bottom",
                    shape="straight", waterlogged="false")


# ===========================================================================
# 1. ENTRANCE BRIDGE, RETURN MIRROR & OUTER GATEHOUSE (Z = -6..27, F1 = 64)
# ===========================================================================
# Approach bridge (X=-5..5, Z=-6..13) with side parapets & iron fences
for z in range(-6, 28):
    w = 5 if z < 12 else 15 if z < 23 else 13
    for x in range(-w, w + 1):
        # Thick under-deck support arch
        put(x, F1 - 1, z, BR)
        if abs(x) == 3 and z % 4 == 0:
            put(x, F1, z, GB)
        elif abs(x) == 3:
            put(x, F1, z, PB)
        else:
            put(x, F1, z, floor_tile(x, z, DS))
        if abs(x) <= 2:
            put(x, F1 + 1, z, RC)
    # Protective balustrades & glowing Gothic lamp posts
    for sign in (-1, 1):
        ex = sign * w
        put(ex, F1 + 1, z, PB if z % 4 != 0 else GB)
        if z % 4 == 0:
            put(ex, F1 + 2, z, SL)
            put(ex, F1 + 3, z, LN, hanging="false", waterlogged="false")
        else:
            put(ex, F1 + 2, z, BAL)
# Rear bridge wall (Z = -6)
for x in range(-5, 6):
    put(x, F1 + 1, -6, PB if abs(x) % 2 else GB)
    put(x, F1 + 2, -6, BAL)

# Return Mirror shrine (exact existing coordinates: solarion:return_mirror at (4, 66..67, 3))
for x in range(3, 6):
    for y in range(F1 + 1, F1 + 5):
        if x == 4 and y in (F1 + 2, F1 + 3):
            put(x, y, 3, "solarion:return_mirror")
        elif y in (F1 + 1, F1 + 4):
            put(x, y, 3, GB)
        else:
            put(x, y, 3, PB)
# Ensure clear walkway right in front of the mirror
put(3, F1 + 1, 2, DS)
clear(4, F1 + 1, 2)
clear(4, F1 + 2, 2)
clear(4, F1 + 3, 2)

# Outer Gatehouse Arch (Z = 16) — crest kept <= Y=76 so the Blood Moon shines clear above it!
for x in range(-15, 16):
    ax = abs(x)
    threshold = 8 - max(0, ax - 1)
    for y in range(F1 + 1, F1 + 11):
        if ax <= 4 and (y - F1) <= threshold:
            continue
        b = GB if (y - F1 == threshold + 1 or y == F1 + 10) else wall_block(x, y, 16)
        put(x, y, 16, b)
        if ax <= 4 and (y - F1) == threshold + 1:
            put(x, y, 15, FL)
    # Battlements along crest (max Y = 75)
    if ax % 2 == 0:
        put(x, F1 + 11, 16, PB)

# Twin Gatehouse Spires (framing Blood Moon at X=±9 and outer turrets at X=±15)
for sign in (-1, 1):
    spire(sign * 9, 16, F1 + 1, shaft_h=17, roof_h=9, radius=2, light_color=RG)
    spire(sign * 15, 16, F1 + 1, shaft_h=12, roof_h=7, radius=2, light_color=PG)
    for z in (12, 21, 25):
        brazier(sign * 4, F1 + 1, z, soul=True)


# ===========================================================================
# 2. MAIN CASTLE BODY — 1F GRAND CRIMSON NAVE (X=-12..12, Z=28..62, F1=64)
# ===========================================================================
build_box_room(-12, 12, 28, 62, F1, F2 - 1, floor_accent=DS, wall_mat=BS)
# Carve central nave completely open to 2F Atrium ceiling (Y=91) for breathtaking cathedral height!
carve(-7, F2 - 1, 29, 7, F3 - 1, 61)

# Main Portal Arch at Z=28 (entrance from forecourt)
carve(-4, F1 + 1, 28, 4, F1 + 9, 28)
arch_wall_z(-12, 12, F1 + 1, F2 - 1, 28, opening_half_w=4, opening_h=9, fill_b=BS, trim_b=GB)

# Grand Nave carpet runner, pillars & stained glass
for z in range(28, 63):
    for x in range(-2, 3):
        put(x, F1 + 1, z, RC)
    if z in (34, 42, 50, 58):
        for sign in (-1, 1):
            pillar(sign * 6, F1 + 1, F2 - 1, z, base=PB, accent=GB)
            put(sign * 5, F1 + 4, z, SL)
            put(sign * 5, F1 + 5, z, LN, hanging="false", waterlogged="false")
            if z in (34, 50):
                put(sign * 5, F1 + 8, z, BANNER, facing="west" if sign > 0 else "east")
for z in (35, 51):
    chandelier(0, F3 - 2, z, drop=6, light_block=SL)

# Entrance side turrets framing main facade (X=±14, Z=28)
for sign in (-1, 1):
    spire(sign * 14, 28, F1 + 1, shaft_h=24, roof_h=10, radius=2, light_color=RG)

# Soaring front facade gable (Y=78..86 kept low near X=0 for Blood Moon sightline!)
for x in range(-12, 13):
    peak = F2 + 8 if abs(x) <= 5 else F2 + 12
    for y in range(F2, peak + 1):
        if abs(x) <= 3 and F2 + 2 <= y <= F2 + 6:
            put(x, y, 28, RG if (x + y) % 2 else PG)
        else:
            put(x, y, 28, GB if y == peak else wall_block(x, y, 28))

# North center passage under twin grand stairs to 1F Crypt (X=-4..4, Z=62..73)
for z in range(62, 74):
    for x in range(-5, 6):
        put(x, F1, z, floor_tile(x, z, DS))
        if abs(x) <= 2:
            put(x, F1 + 1, z, RC)
        if abs(x) == 5:
            for y in range(F1 + 1, F1 + 8):
                put(x, y, z, wall_block(x, y, z))
    for x in range(-5, 6):
        put(x, F1 + 8, z, BR)
    if z % 4 == 0:
        for sign in (-1, 1):
            put(sign * 4, F1 + 5, z, LN, hanging="true", waterlogged="false")
carve(-4, F1 + 1, 62, 4, F1 + 7, 73)


# ===========================================================================
# 3. 1F NORTH CRYPT VAULT (X=-18..18, Z=74..94, F1=64, ceiling=77)
# ===========================================================================
build_box_room(-18, 18, 74, 94, F1, F2 - 1, floor_accent=CDS, wall_mat=BR, border_mat=PB)
carve(-4, F1 + 1, 74, 4, F1 + 7, 74)  # Open arch from central passage
for sign in (-1, 1):
    # Gravestone rows & soul braziers
    for gx in (7, 11, 15):
        for gz in (79, 86):
            put(sign * gx, F1 + 1, gz, "solarion:gravestone" if (gx + gz) % 2 else "solarion:stone_cross",
                facing="south")
            put(sign * gx, F1, gz, "solarion:ashen_soil")
    brazier(sign * 5, F1 + 1, 77, soul=True)
    brazier(sign * 5, F1 + 1, 90, soul=True)
    gothic_window_z(sign * 10, F1 + 4, F1 + 9, 94, half_w=1, glass=PG)
for z in range(74, 92):
    for x in range(-1, 2):
        put(x, F1 + 1, z, RC)
chandelier(0, F2 - 2, 84, drop=4, light_block=FL)
# Chest Pedestal #5 (Crypt back altar)
for x in range(-2, 3):
    for z in range(90, 93):
        put(x, F1, z, GB if abs(x) == 2 else OBS)
pedestal(0, F1 + 1, 91)


# ===========================================================================
# 4. 1F WEST CLOISTER & LIEUTENANT #1 HALL: ARCANE SCRIPTORIUM (Staff)
# ===========================================================================
# West Cloister connecting Nave (X=-12) to West Wing (X=-22)
build_box_room(-22, -12, 42, 50, F1, F1 + 9, floor_accent=DS)
carve(-22, F1 + 1, 43, -12, F1 + 7, 49)
for x in range(-22, -11):
    put(x, F1 + 1, 46, RC)
# Chest #1 north alcove off West Cloister (-17, 65, 38)
build_box_room(-20, -14, 36, 42, F1, F1 + 8, floor_accent=DS)
carve(-19, F1 + 1, 42, -15, F1 + 6, 42)
carve(-19, F1 + 1, 37, -15, F1 + 6, 41)
pedestal(-17, F1 + 1, 38)
put(-17, F1 + 5, 39, LN, hanging="true", waterlogged="false")

# Arcane Scriptorium Hall (X=-42..-22, Z=32..62, F1=64)
build_box_room(-42, -22, 32, 62, F1, F2 - 1, floor_accent=DS, wall_mat=BS, border_mat=GB)
carve(-22, F1 + 1, 43, -22, F1 + 7, 49)  # Open cloister doorway
# Bookshelf alcoves along walls
for z in range(34, 60):
    if z in (43, 44, 45, 46, 47, 48, 49):
        continue
    if z % 5 != 0:
        for y in range(F1 + 1, F1 + 6):
            put(-41, y, z, BSL)
            if z < 41 or z > 51:
                put(-23, y, z, BSL)
for x in range(-40, -24):
    if x % 4 != 0:
        for y in range(F1 + 1, F1 + 6):
            put(x, y, 33, BSL)
# Glowing amethyst/crying-obsidian ritual circle around center (-32, 65, 47)
for dx in range(-5, 6):
    for dz in range(-5, 6):
        dist = math.hypot(dx, dz)
        if 3.6 <= dist <= 4.8:
            put(-32 + dx, F1, 47 + dz, COBS if (dx + dz) % 2 else AM)
        elif dist < 1.8:
            put(-32 + dx, F1, 47 + dz, GB)
put(-32, F1, 47, SL)
# Study lecterns & purple lancets
for sign in (-1, 1):
    gothic_window_x(-42, F1 + 6, F1 + 10, 47 + sign * 8, half_w=1, glass=PG)
    brazier(-36, F1 + 1, 47 + sign * 10, soul=True)
    brazier(-28, F1 + 1, 47 + sign * 10, soul=True)
    put(-36, F1 + 1, 47 + sign * 5, "lectern", facing="east", has_book="false")
chandelier(-32, F2 - 2, 47, drop=3, light_block=FL)
# Chest Pedestal #2 (-39, 65, 47)
pedestal(-39, F1 + 1, 47)


# ===========================================================================
# 5. 1F EAST CLOISTER & LIEUTENANT #2 HALL: MOONSHADOW MENAGERIE (Feline)
# ===========================================================================
build_box_room(12, 22, 42, 50, F1, F1 + 9, floor_accent=DS)
carve(12, F1 + 1, 43, 22, F1 + 7, 49)
for x in range(12, 23):
    put(x, F1 + 1, 46, RC)
# Chest #3 north alcove off East Cloister (17, 65, 38)
build_box_room(14, 20, 36, 42, F1, F1 + 8, floor_accent=DS)
carve(15, F1 + 1, 42, 19, F1 + 6, 42)
carve(15, F1 + 1, 37, 19, F1 + 6, 41)
pedestal(17, F1 + 1, 38)
put(17, F1 + 5, 39, LN, hanging="true", waterlogged="false")

# Moonshadow Menagerie Hall (X=22..42, Z=32..62, F1=64)
build_box_room(22, 42, 32, 62, F1, F2 - 1, floor_accent=DS, wall_mat=BS, border_mat=GB)
carve(22, F1 + 1, 43, 22, F1 + 7, 49)  # Open cloister doorway
# Hunting arena pillars & Gothic crimson/nightshade planters
for px in (27, 37):
    for pz in (38, 56):
        pillar(px, F1 + 1, F2 - 2, pz, base=PB, accent=GB)
        put(px, F1 + 4, pz, SL)
for x in (25, 39):
    for z in (35, 59):
        put(x, F1, z, "solarion:ashen_turf")
        put(x, F1 + 1, z, "solarion:pale_nightshade")
# Silver-quartz moon arena circle around center (32, 65, 47)
for dx in range(-5, 6):
    for dz in range(-5, 6):
        dist = math.hypot(dx, dz)
        if 3.6 <= dist <= 4.8:
            put(32 + dx, F1, 47 + dz, QRT if (dx + dz) % 2 else PB)
        elif dist < 1.8:
            put(32 + dx, F1, 47 + dz, GB)
for sign in (-1, 1):
    gothic_window_x(42, F1 + 4, F1 + 10, 47 + sign * 8, half_w=1, glass=RG)
    brazier(32 + sign * 6, F1 + 1, 47, soul=False)
chandelier(32, F2 - 2, 47, drop=3, light_block=SL)
# Chest Pedestal #4 (39, 65, 47)
pedestal(39, F1 + 1, 47)


# ===========================================================================
# 6. 1F → 2F STAIRCASES (Twin Grand Stairs + West/East Wing Stair Towers)
# ===========================================================================
# Carve doorways on 1F nave north wall (Z=62) BEFORE building the Twin Grand Stairs!
carve(-11, F1 + 1, 62, -8, F1 + 7, 62)
carve(8, F1 + 1, 62, 11, F1 + 7, 62)
# Twin Grand Central Staircases: X=-11..-8 & X=8..11, Z=62 (Y=65) -> Z=75 (Y=78)
make_stair_z(-11, -8, 62, F1 + 1, 75, F2, carpet=True, balustrade=True)
make_stair_z(8, 11, 62, F1 + 1, 75, F2, carpet=True, balustrade=True)
# Top landing connectors into 2F North Gallery (Z=76, Y=78)
for sign in (-1, 1):
    for x in range(8, 12):
        put(sign * x, F2, 76, GB if x in (8, 11) else PB)
        if x in (9, 10):
            put(sign * x, F2 + 1, 76, RC)
        carve(sign * x, F2 + 1, 76, sign * x, F2 + 8, 76)

# West & East Wing Stair Towers: X=±34..±30, Z=63 (Y=65) -> Z=76 (Y=78)
for sign in (-1, 1):
    xa, xb = min(sign * 30, sign * 34), max(sign * 30, sign * 34)
    # Tower outer shell enclosing Z=62..76
    for z in range(62, 77):
        for y in range(F1, F2 + 12):
            put(sign * 39, y, z, wall_block(sign * 39, y, z, BS))
            put(sign * 25, y, z, wall_block(sign * 25, y, z, BS))
        for x in range(min(sign * 25, sign * 39), max(sign * 25, sign * 39) + 1):
            put(x, F2 + 12, z, BR)
            if z == 62 and y >= F1:
                pass
    # Solid lower floor under wing stair tower
    fill(min(sign * 25, sign * 38), F1, 62, max(sign * 25, sign * 38), F1, 76, DS)
    # Carve doorway from 1F Wing Hall (Z=62) to stair foot
    carve(xa + 1, F1 + 1, 62, xb - 1, F1 + 7, 62)
    # Build the wing staircase ascending +Z
    make_stair_z(xa, xb, 63, F1 + 1, 76, F2, carpet=True, balustrade=True)
    # Side 2F parapet walkways connecting 2F North Gallery (Z=77) straight back to 2F Wing Hall (Z=62)
    outer_x0 = -38 if sign < 0 else 35
    outer_x1 = -35 if sign < 0 else 38
    for z in range(62, 78):
        for x in range(outer_x0, outer_x1 + 1):
            put(x, F2, z, floor_tile(x, z, DS))
            carve(x, F2 + 1, z, x, F2 + 8, z)
        # Inner balustrade guarding stair drop
        bx = -35 if sign < 0 else 35
        put(bx, F2 + 1, z, BAL)
    # Open 2F portal at Z=62 connecting walkway straight into 2F Wing Sanctums
    carve(outer_x0, F2 + 1, 62, outer_x1, F2 + 7, 62)
    # Inner side safety parapet at 2F edge next to inner stair wall
    inner_x0 = -29 if sign < 0 else 26
    inner_x1 = -26 if sign < 0 else 29
    for z in range(62, 78):
        for x in range(inner_x0, inner_x1 + 1):
            put(x, F2, z, floor_tile(x, z, DS))
            carve(x, F2 + 1, z, x, F2 + 8, z)
        bx = -29 if sign < 0 else 29
        put(bx, F2 + 1, z, BAL)
    carve(inner_x0, F2 + 1, 62, inner_x1, F2 + 7, 62)


# ===========================================================================
# 7. 2F NORTH GALLERY, OVERLOOK BALCONIES & SOUTH MOONLIT GALLERY (F2 = 78)
# ===========================================================================
# 2F North Gallery (X=-38..38, Z=77..86, Y=78..90) linking both wing stairs & central grand stairs
build_box_room(-38, 38, 77, 86, F2, F3 - 1, floor_accent=DS, wall_mat=BS, border_mat=GB)
# Open southern wall segments where Twin Grand Stairs & Wing Stairs/Walkways enter
for x0, x1 in ((-38, -26), (-11, -8), (8, 11), (26, 38)):
    carve(x0, F2 + 1, 77, x1, F2 + 8, 77)
for x in range(-36, 37):
    put(x, F2 + 1, 81, RC)
    if x % 8 == 0:
        gothic_window_z(x, F2 + 3, F2 + 8, 86, half_w=1, glass=RG if x % 16 else PG)
for x in (-28, -16, 0, 16, 28):
    chandelier(x, F3 - 2, 81, drop=3, light_block=SL)

# 2F West & East Overlook Balconies (X=±12..±8, Z=29..61) + South Moonlit Gallery (X=-12..12, Z=29..36)
for sign in (-1, 1):
    for z in range(29, 62):
        for x in range(8, 13):
            put(sign * x, F2, z, floor_tile(sign * x, z, DS))
            carve(sign * x, F2 + 1, z, sign * x, F3 - 2, z)
            if x == 12:
                for y in range(F2 + 1, F3 - 1):
                    put(sign * x, y, z, wall_block(sign * x, y, z))
        # Protective balustrade overlooking 1F Nave
        put(sign * 8, F2 + 1, z, BAL)
        if z % 6 == 0:
            put(sign * 8, F2 + 2, z, LN, hanging="false", waterlogged="false")
        if z % 8 == 4:
            gothic_window_x(sign * 12, F2 + 3, F2 + 8, z, half_w=1, glass=RG)
# 2F South Moonlit Gallery (X=-12..12, Z=29..36) + Chest Pedestal #6
for z in range(29, 37):
    for x in range(-12, 13):
        put(x, F2, z, floor_tile(x, z, DS))
        carve(x, F2 + 1, z, x, F3 - 2, z)
        if abs(x) <= 2:
            put(x, F2 + 1, z, RC)
    put(-12, F2 + 1, z, wall_block(-12, F2 + 1, z))
    put(12, F2 + 1, z, wall_block(12, F2 + 1, z))
# Guardrail along north edge of South Gallery (except stairs X=-3..3)
for x in range(-7, 8):
    if abs(x) >= 4:
        put(x, F2 + 1, 36, BAL)
pedestal(0, F2 + 1, 30)

# Exterior ceiling/roof cap over 2F Atrium sides (Z=29..50)
for z in range(28, 50):
    for x in range(-12, 13):
        if (x, F3, z) not in blocks:
            put(x, F3, z, BS if (x + z) % 2 else BR)
        if abs(x) == 12:
            for y in range(F2 + 1, F3):
                put(x, y, z, wall_block(x, y, z))


# ===========================================================================
# 8. 2F WEST SANCTUM — LIEUTENANT #3 HALL: REAPER'S OSSUARY (Scythe Reaper)
# ===========================================================================
# Upper West Bridge (X=-22..-12, Z=42..50, F2=78)
build_box_room(-22, -12, 42, 50, F2, F2 + 9, floor_accent=DS)
carve(-22, F2 + 1, 43, -12, F2 + 7, 49)
for x in range(-22, -11):
    put(x, F2 + 1, 46, RC)

# Reaper's Ossuary Hall (X=-42..-22, Z=32..62, F2=78, ceiling=91)
build_box_room(-42, -22, 32, 62, F2, F3 - 1, floor_accent=CDS, wall_mat=BR, border_mat=PB)
carve(-22, F2 + 1, 43, -22, F2 + 7, 49)  # Open upper bridge doorway
carve(-38, F2 + 1, 62, -26, F2 + 7, 62)  # Open north parapet walkways / stair tower access
# Execution dais at center (-32, 79, 47)
for dx in range(-4, 5):
    for dz in range(-4, 5):
        if abs(dx) <= 3 and abs(dz) <= 3:
            put(-32 + dx, F2, 47 + dz, OBS if (dx + dz) % 2 else GB)
        elif abs(dx) == 4 or abs(dz) == 4:
            put(-32 + dx, F2, 47 + dz, PB)
# Hanging iron chains & soul-fire braziers + gravestones
for sign in (-1, 1):
    for dz in (-9, 9):
        brazier(-32 + sign * 6, F2 + 1, 47 + dz, soul=True)
        for cy in range(F2 + 6, F3 - 1):
            put(-32 + sign * 5, cy, 47 + dz // 2, CH, axis="y", waterlogged="false")
        put(-32 + sign * 5, F2 + 5, 47 + dz // 2, SF, hanging="true", waterlogged="false")
    put(-40, F2 + 1, 47 + sign * 6, "solarion:stone_cross", facing="east")
    put(-40, F2, 47 + sign * 6, "solarion:ashen_soil")
    gothic_window_x(-42, F2 + 4, F2 + 10, 47 + sign * 8, half_w=1, glass=PG)
chandelier(-32, F3 - 2, 47, drop=3, light_block=SF.replace("soul_lantern", "shroomlight"))
# Exterior corner spires on West Wing
spire(-40, 32, F2 + 1, shaft_h=12, roof_h=9, radius=2, light_color=PG)
spire(-40, 62, F2 + 1, shaft_h=12, roof_h=9, radius=2, light_color=PG)
# Chest Pedestal #7 (-39, 79, 47)
pedestal(-39, F2 + 1, 47)


# ===========================================================================
# 9. 2F EAST SANCTUM — LIEUTENANT #4 HALL: INFERNAL CRUCIBLE (Large Demon)
# ===========================================================================
# Upper East Bridge (X=12..22, Z=42..50, F2=78)
build_box_room(12, 22, 42, 50, F2, F2 + 9, floor_accent=DS)
carve(12, F2 + 1, 43, 22, F2 + 7, 49)
for x in range(12, 23):
    put(x, F2 + 1, 46, RC)

# Infernal Crucible Hall (X=22..42, Z=32..62, F2=78, extra-high vault F3+1 = 93!)
build_box_room(22, 42, 32, 62, F2, F3 + 1, floor_accent=BR, wall_mat=RN, border_mat=GB)
carve(22, F2 + 1, 43, 22, F2 + 7, 49)  # Open upper bridge doorway
carve(26, F2 + 1, 62, 38, F2 + 7, 62)  # Open north parapet walkways / stair tower access
# Sealed crimson blood glow channels under tinted_glass (solid floor below at Y=F2-2, solid walls at Y=F2-1 -> ZERO LEAK!)
for x in range(22, 43):
    for z in range(32, 63):
        put(x, F2 - 2, z, BS)
        if (x, F2 - 1, z) not in blocks:
            put(x, F2 - 1, z, BS)
for dx in (-6, 6):
    for dz in range(-10, 11):
        put(32 + dx, F2 - 2, 47 + dz, SL if (dz % 5 == 0) else BS)
        put(32 + dx, F2 - 1, 47 + dz, LAVA, level="0")
        put(32 + dx, F2, 47 + dz, TG)
for dx in range(-4, 5):
    for dz in range(-4, 5):
        dist = math.hypot(dx, dz)
        if 3.5 <= dist <= 4.6:
            put(32 + dx, F2 - 2, 47 + dz, SL if ((dx + dz) % 2 == 0) else BS)
            put(32 + dx, F2 - 1, 47 + dz, LAVA, level="0")
            put(32 + dx, F2, 47 + dz, TG)
        elif dist < 1.8:
            put(32 + dx, F2, 47 + dz, GB)
# Obsidian war monoliths at arena corners
for px in (26, 38):
    for pz in (36, 58):
        for y in range(F2 + 1, F3):
            put(px, y, pz, OBS if y % 4 else GB)
        put(px, F2 + 5, pz, SL)
for sign in (-1, 1):
    gothic_window_x(42, F2 + 4, F2 + 11, 47 + sign * 8, half_w=1, glass=RG)
    brazier(32 + sign * 7, F2 + 1, 47, soul=False)
chandelier(32, F3, 47, drop=3, light_block=SL)
# Exterior corner spires on East Wing
spire(40, 32, F2 + 1, shaft_h=14, roof_h=9, radius=2, light_color=RG)
spire(40, 62, F2 + 1, shaft_h=14, roof_h=9, radius=2, light_color=RG)
# Chest Pedestal #8 (39, 79, 47)
pedestal(39, F2 + 1, 47)


# ===========================================================================
# 11. 3F ANTECHAMBER, GREAT DOOR & ELISABETH'S THRONE CATHEDRAL (F3 = 92)
# ===========================================================================
# 3F Antechamber (X=-10..10, Z=50..60, F3=92..108)
build_box_room(-10, 10, 50, 60, F3, F3 + 16, floor_accent=DS, wall_mat=BS, border_mat=GB)
# Carve south opening so Imperial Stairway enters cleanly, and north opening revealing the full Great Door!
carve(-2, F3 + 1, 50, 2, F3 + 8, 50)
carve(-5, F3 + 1, 60, 5, F3 + 11, 60)
for z in range(51, 61):
    for x in range(-2, 3):
        put(x, F3 + 1, z, RC)

# ===========================================================================
# 10. 2F → 3F IMPERIAL STAIRWAY BRIDGE (X=-3..3, Z=37..50, Y=79 -> 92)
# Built AFTER 3F Antechamber so the final step at Z=50 is a smooth StairBlock!
# ===========================================================================
make_stair_z(-3, 3, 37, F2 + 1, 50, F3, carpet=True, balustrade=True)
for sign in (-1, 1):
    brazier(sign * 6, F3 + 1, 54, soul=True)
    brazier(sign * 6, F3 + 1, 58, soul=True)
    gothic_window_x(sign * 10, F3 + 3, F3 + 10, 55, half_w=1, glass=RG)
chandelier(0, F3 + 15, 55, drop=4, light_block=SL)

# 3F Monumental Great Door Wall at Z=61 (X=-16..16, Y=93..114)
for x in range(-16, 17):
    for y in range(F3 + 1, F3 + 23):
        put(x, y, 61, wall_block(x, y, 61, BS))
# Ornate pointed portal frame (X=-5..5, Y=93..103)
for x in range(-5, 6):
    for y in range(F3 + 1, F3 + 12):
        ax = abs(x)
        arch_top = 11 - max(0, ax - 2)
        if ax <= 4 and (y - F3) < arch_top:
            # Parted double-door wings at X=-4..-2 and X=2..4 (clear 3x6 central walk for Step 1!)
            if ax >= 2:
                put(x, y, 61, OBS if (x + y) % 2 else DR)
                if ax == 2 or y in (F3 + 3, F3 + 6):
                    put(x, y, 61, GB)
            elif (y - F3) >= 7:
                put(x, y, 61, GB if (y - F3) == 7 else DR)
            else:
                clear(x, y, 61)
        elif ax == 5 and (y - F3) <= arch_top:
            put(x, y, 61, GB)
        elif ax <= 4 and (y - F3) == arch_top:
            put(x, y, 61, GB)
# Glowing crimson keystone above the Great Door
put(0, F3 + 12, 60, SL)
put(0, F3 + 12, 62, SL)
put(0, F3 + 12, 61, GC)

# Elisabeth's Throne Cathedral (X=-16..16, Z=62..102, F3=92..114)
build_box_room(-16, 16, 62, 102, F3, F3 + 22, floor_accent=DS, wall_mat=BS, border_mat=GB)
# Open Great Door central walkway on Z=61..62 with gilded threshold floor!
for x in range(-5, 6):
    put(x, F3, 61, GB if abs(x) >= 2 else PB)
carve(-1, F3 + 1, 61, 1, F3 + 6, 62)
for x in range(-1, 2):
    put(x, F3 + 1, 61, RC)

# Grand Arena perimeter colonnade & soaring stained glass lancets
for z in range(62, 102):
    for x in range(-2, 3):
        put(x, F3 + 1, z, RC)
    if z in (68, 76, 84, 92):
        for sign in (-1, 1):
            pillar(sign * 12, F3 + 1, F3 + 21, z, base=PB, accent=GB)
            put(sign * 11, F3 + 6, z, SL)
            put(sign * 11, F3 + 7, z, LN, hanging="false", waterlogged="false")
            put(sign * 11, F3 + 12, z, BANNER, facing="west" if sign > 0 else "east")
    if z in (72, 80, 88, 96):
        for sign in (-1, 1):
            gothic_window_x(sign * 16, F3 + 4, F3 + 16, z, half_w=2, glass=RG if z % 16 else PG)
# Circular arena gilded inlay centered at (0, 93, 79)
for dx in range(-9, 10):
    for dz in range(-9, 10):
        dist = math.hypot(dx, dz)
        if 7.8 <= dist <= 9.0:
            put(dx, F3, 79 + dz, GB if (dx + dz) % 2 else RN)
        elif 2.5 <= dist <= 3.5:
            put(dx, F3, 79 + dz, RN)
chandelier(0, F3 + 21, 79, drop=6, light_block=SL)
chandelier(-7, F3 + 21, 72, drop=4, light_block=FL)
chandelier(7, F3 + 21, 72, drop=4, light_block=FL)

# Elevated Throne Dais (Z=91..99, 2 smooth StairBlock steps up to Y=94)
for z in range(91, 100):
    for x in range(-6, 7):
        if z == 91 and abs(x) <= 5:
            put(x, F3 + 1, z, STAIR_CARPET if abs(x) <= 1 else STAIR_STONE,
                facing="south", half="bottom", shape="straight", waterlogged="false")
        else:
            put(x, F3 + 1, z, GB if abs(x) == 6 else PB)
        if z >= 93 and abs(x) <= 4:
            if z == 93 and abs(x) <= 3:
                put(x, F3 + 2, z, STAIR_CARPET if abs(x) <= 1 else STAIR_STONE,
                    facing="south", half="bottom", shape="straight", waterlogged="false")
            else:
                put(x, F3 + 2, z, GB if abs(x) == 4 else OBS)
        if abs(x) <= 1 and 94 <= z <= 96:
            put(x, F3 + 3, z, RC)

# Elisabeth's Colossal Original Vampire Queen Throne & Gilded Baldachin Canopy (Z=93..99, Y=95..107)
# 4 soaring fluted canopy columns framing the dais
for sign in (-1, 1):
    for cz in (94, 99):
        pillar(sign * 5, F3 + 2, F3 + 12, cz, base=PB, accent=GB)
    # Gilded hanging banners & braziers flanking the throne
    put(sign * 5, F3 + 10, 95, BANNER, facing="south")
    brazier(sign * 5, F3 + 2, 92, soul=False)
    brazier(sign * 4, F3 + 3, 95, soul=False)
# Baldachin vaulted canopy crown (Y=105..107)
for x in range(-5, 6):
    for z in range(94, 100):
        edge = abs(x) == 5 or z in (94, 99)
        put(x, F3 + 13, z, GB if edge else RN)
        if abs(x) <= 4 and 95 <= z <= 98:
            put(x, F3 + 14, z, GB if abs(x) == 4 or z in (95, 98) else OBS)
    put(x, F3 + 15, 97, GB if abs(x) in (0, 2, 5) else RN)
put(0, F3 + 12, 96, CHANDELIER)

# Sculpted Queen's Throne: royal tufted velvet seat, towering gilded-obsidian backrest, glowing ruby armrests & winged crest
for x in range(-3, 4):
    # Plinth back wall foundation
    put(x, F3 + 3, 98, GB if abs(x) == 3 else OBS)
    if abs(x) <= 2:
        # Plush velvet seat cushion & inner base
        put(x, F3 + 3, 96, RW if abs(x) <= 1 else GB)
        put(x, F3 + 3, 97, RW if abs(x) <= 1 else GB)
        # Towering gothic backrest (Y=96..101)
        back_top = F3 + 9 - max(0, abs(x) - 1)
        for y in range(F3 + 4, back_top + 1):
            if abs(x) == 2:
                put(x, y, 98, GB if y % 2 == 0 else OBS)
            elif abs(x) == 1:
                put(x, y, 98, RW if y < back_top else GB)
            else:
                put(x, y, 98, SL if y == F3 + 8 else RW)
    # Sculpted curved armrests with glowing crimson lumina finials
    if abs(x) == 2:
        put(x, F3 + 4, 96, STAIR_STONE, facing="west" if x > 0 else "east",
            half="bottom", shape="straight", waterlogged="false")
        put(x, F3 + 4, 97, GB)
        put(x, F3 + 5, 96, SL)
    # Side wing buttresses with wrought-iron & gold balustrade filigree
    if abs(x) == 3:
        put(x, F3 + 4, 97, BAL)
        put(x, F3 + 5, 97, BAL)
        put(x, F3 + 6, 97, GB)
        put(x, F3 + 7, 97, SL)
# Bespoke 3D winged Blood-Moon Crest crowning the peak of Elisabeth's Throne!
put(0, F3 + 10, 98, CREST, facing="north")

# Giant 13x13 Glowing Crimson Rose Window behind the Throne (Z=102, Y=96..108)
for dx in range(-6, 7):
    for dy in range(-6, 7):
        r = math.hypot(dx, dy)
        wx, wy = dx, F3 + 10 + dy
        if r <= 6.2:
            if 5.2 <= r <= 6.2:
                put(wx, wy, 102, GB)
            elif abs(dx) == 0 or abs(dy) == 0 or abs(dx) == abs(dy):
                put(wx, wy, 102, GC if r < 2.2 else PB)
            else:
                put(wx, wy, 102, SL if r < 2.0 else (RG if (int(r) % 2 == 0) else PG))

# Soaring Cathedral Spires (Belfry Twins + Central Apse Spire peaking at Y=129!)
spire(-16, 61, F3 + 1, shaft_h=19, roof_h=10, radius=2, light_color=RG)
spire(16, 61, F3 + 1, shaft_h=19, roof_h=10, radius=2, light_color=RG)
spire(0, 101, F3 + 22, shaft_h=5, roof_h=8, radius=2, light_color=RG)


# ===========================================================================
# 12. WRITE STRUCTURE NBT & LAYOUT MANIFEST
# ===========================================================================
def write_outputs():
    # Post-pass: compute balustrade connection states so wrought-iron railings link cleanly with UPDATE_CLIENTS
    non_connect = {
        RC, LN, BRAZIER, CHANDELIER, BANNER, PEDESTAL, CREST, CH, ER, "solarion:gravestone",
        "solarion:stone_cross", "solarion:pale_nightshade", "solarion:blood_velvet_block", "red_carpet"
    }
    for (x, y, z), (name, _) in list(blocks.items()):
        if name != BAL:
            continue
        def connects(nx, ny, nz):
            nb = blocks.get((nx, ny, nz))
            if nb is None:
                return False
            return nb[0] == BAL or nb[0] not in non_connect
        blocks[(x, y, z)] = (BAL, {
            "north": str(connects(x, y, z - 1)).lower(),
            "south": str(connects(x, y, z + 1)).lower(),
            "west": str(connects(x - 1, y, z)).lower(),
            "east": str(connects(x + 1, y, z)).lower(),
            "waterlogged": "false",
        })

    # Add royal banners framing the outer gatehouse and 3F Great Door
    for sign in (-1, 1):
        put(sign * 5, F1 + 7, 15, BANNER, facing="north")
        put(sign * 6, F3 + 8, 59, BANNER, facing="south")
        put(sign * 8, F3 + 8, 62, BANNER, facing="south")

    # Ensure exact arrival column safety for CastleTest
    assert (0, F1, 0) in blocks, "Arrival floor missing"
    assert blocks[(0, F1 + 1, 0)][0] == RC
    clear(0, F1 + 2, 0)
    clear(0, F1 + 3, 0)
    assert blocks[(4, F1 + 2, 3)][0] == "solarion:return_mirror"
    assert blocks[(4, F1 + 3, 3)][0] == "solarion:return_mirror"

    nbt_blocks = []
    ox, oy, oz = ORIGIN
    for (x, y, z), (name, props) in sorted(blocks.items()):
        key = name + json.dumps(props, sort_keys=True)
        if key not in palette_idx:
            entry = {"Name": name}
            if props:
                entry["Properties"] = props
            palette_idx[key] = len(palette)
            palette.append(entry)
        nbt_blocks.append({"pos": [x - ox, y - oy, z - oz], "state": palette_idx[key]})

    template = {
        "DataVersion": 3465,
        "size": list(DIMS),
        "palette": palette,
        "blocks": nbt_blocks,
        "entities": [],
    }
    nbt_path = ROOT / "data/solarion/structures/elisabeth_castle.nbt"
    nbt_path.parent.mkdir(parents=True, exist_ok=True)
    nbt_path.write_bytes(gzip.compress(b"\x0a\x00\x00" + _nbt_val(template)[1], mtime=0))

    layout = {
        "origin": list(ORIGIN),
        "dims": list(DIMS),
        "arrival": [0, F1 + 1, 0],
        "returnMirror": [4, F1 + 2, 3],
        "floors": {
            "f1": F1,
            "f2": F2,
            "f3": F3,
        },
        "lieutenantHalls": [
            {
                "id": "staff_scriptorium",
                "role": "staff_mage",
                "floor": 1,
                "center": [-32, F1 + 1, 47],
                "bounds": [-42, F1, 32, -22, F2 - 1, 62],
            },
            {
                "id": "feline_menagerie",
                "role": "feline",
                "floor": 1,
                "center": [32, F1 + 1, 47],
                "bounds": [22, F1, 32, 42, F2 - 1, 62],
            },
            {
                "id": "reaper_ossuary",
                "role": "scythe_reaper",
                "floor": 2,
                "center": [-32, F2 + 1, 47],
                "bounds": [-42, F2, 32, -22, F3 - 1, 62],
            },
            {
                "id": "demon_crucible",
                "role": "great_demon",
                "floor": 2,
                "center": [32, F2 + 1, 47],
                "bounds": [22, F2, 32, 42, F3 + 1, 62],
            },
        ],
        "chests": [
            {"id": "west_cloister_1f", "floor": 1, "room": "west_cloister", "pos": [-17, F1 + 1, 38]},
            {"id": "scriptorium_1f", "floor": 1, "room": "staff_scriptorium", "pos": [-39, F1 + 1, 47]},
            {"id": "east_cloister_1f", "floor": 1, "room": "east_cloister", "pos": [17, F1 + 1, 38]},
            {"id": "menagerie_1f", "floor": 1, "room": "feline_menagerie", "pos": [39, F1 + 1, 47]},
            {"id": "crypt_altar_1f", "floor": 1, "room": "north_crypt", "pos": [0, F1 + 1, 91]},
            {"id": "south_gallery_2f", "floor": 2, "room": "south_gallery", "pos": [0, F2 + 1, 30]},
            {"id": "reaper_ossuary_2f", "floor": 2, "room": "reaper_ossuary", "pos": [-39, F2 + 1, 47]},
            {"id": "demon_crucible_2f", "floor": 2, "room": "demon_crucible", "pos": [39, F2 + 1, 47]},
        ],
        "mobZones": [
            {"id": "nave_south", "floor": 1, "room": "grand_nave", "pos": [0, F1 + 1, 38]},
            {"id": "nave_north", "floor": 1, "room": "grand_nave", "pos": [0, F1 + 1, 54]},
            {"id": "west_cloister_1f", "floor": 1, "room": "west_cloister", "pos": [-17, F1 + 1, 46]},
            {"id": "east_cloister_1f", "floor": 1, "room": "east_cloister", "pos": [17, F1 + 1, 46]},
            {"id": "crypt_west", "floor": 1, "room": "north_crypt", "pos": [-10, F1 + 1, 84]},
            {"id": "crypt_east", "floor": 1, "room": "north_crypt", "pos": [10, F1 + 1, 84]},
            {"id": "gallery_west", "floor": 2, "room": "west_balcony", "pos": [-10, F2 + 1, 47]},
            {"id": "gallery_east", "floor": 2, "room": "east_balcony", "pos": [10, F2 + 1, 47]},
        ],
        "greatDoor": {
            "min": [-4, F3 + 1, 61],
            "max": [4, F3 + 10, 61],
            "center": [0, F3 + 1, 61],
            "trigger": [0, F3 + 1, 56],
        },
        "throneRoom": {
            "arenaCenter": [0, F3 + 1, 79],
            "thronePos": [0, F3 + 3, 95],
            "bossSpawn": [0, F3 + 3, 94],
            "bounds": [-16, F3, 62, 16, F3 + 22, 102],
        },
    }
    layout_path = ROOT / "solarion-castle-layout.json"
    layout_path.write_text(json.dumps(layout, indent=2) + "\n", encoding="utf-8")
    print(f"Wrote {nbt_path} ({len(nbt_blocks)} blocks, {len(palette)} states, dims={DIMS})")
    print(f"Wrote {layout_path}")


if __name__ == "__main__":
    write_outputs()
