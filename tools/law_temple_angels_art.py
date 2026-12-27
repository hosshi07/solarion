import json
import math
import os
from PIL import Image, ImageDraw, ImageFont

ROOT = r"c:\Users\hosshi\Desktop\sub_project\solarion\src\main\resources\assets\solarion"
T_ENT = os.path.join(ROOT, "textures", "entity")
M_ENT = os.path.join(ROOT, "models", "entity")
ART_DIR = r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc\law_temple_previews"
BLD_DIR = r"c:\Users\hosshi\Desktop\sub_project\solarion\build\law_temple_previews"

for d in (T_ENT, M_ENT, ART_DIR, BLD_DIR):
    os.makedirs(d, exist_ok=True)

IVORY_HI = (252, 250, 244)
IVORY = (234, 229, 216)
MARBLE_MID = (202, 200, 198)
MARBLE_SH = (146, 154, 178)
MARBLE_DK = (96, 106, 134)
GOLD_HI = (255, 238, 158)
GOLD = (218, 168, 56)
GOLD_DK = (138, 92, 20)
AZURE_HI = (176, 230, 255)
AZURE = (58, 134, 218)
AZURE_DK = (28, 62, 128)
TEAL_HI = (168, 244, 234)
TEAL = (52, 164, 178)
TEAL_DK = (24, 88, 102)
SKIN = (244, 218, 204)
HAIR_GOLD = (246, 224, 162)
HAIR_SH = (196, 166, 106)
RADIANT = (255, 250, 206)


def lrgb(c1, c2, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(c1[i] + (c2[i] - c1[i]) * t)) for i in range(3))


def paint_box(img, u, v, w, h, d, fn):
    regions = [
        (u + d, v, w, d, "top"),
        (u + d + w, v, w, d, "bot"),
        (u, v + d, d, h, "right"),
        (u + d, v + d, w, h, "front"),
        (u + d + w, v + d, d, h, "left"),
        (u + 2 * d + w, v + d, w, h, "back"),
    ]
    px = img.load()
    iw, ih = img.size
    for rx, ry, rw, rh, fname in regions:
        for yy in range(max(0, int(rh))):
            for xx in range(max(0, int(rw))):
                if 0 <= rx + xx < iw and 0 <= ry + yy < ih:
                    px[rx + xx, ry + yy] = fn(xx, yy, rw, rh, fname)


def build_uv_atlas(name, role):
    S = 256
    base = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    glow = Image.new("RGBA", (S, S), (0, 0, 0, 0))

    robe_lo, robe_hi = {
        "judgment": (AZURE_DK, AZURE),
        "prayer": ((166, 186, 220), IVORY_HI),
        "support": (TEAL_DK, TEAL),
        "guardian": (MARBLE_DK, MARBLE_MID),
        "archangel": (AZURE_DK, (74, 130, 226)),
    }[role]

    def armor_fn(x, y, rw, rh, fn):
        e = min(x, y, rw - 1 - x, rh - 1 - y)
        if e == 0 and (x == 0 or x == rw - 1 or y == 0 or y == rh - 1) and (role == "archangel" or (x + y) % 3 == 0):
            return GOLD + (255,)
        t = (x + y) / max(1.0, rw + rh - 2)
        c = lrgb(IVORY_HI, MARBLE_MID, t * 0.52)
        if fn == "front" and abs(x - rw * 0.5) < 0.7 and 1 <= y <= rh - 2:
            c = GOLD_HI if role == "archangel" else GOLD
        return c + (255,)

    def armor_glow(x, y, rw, rh, fn):
        if fn == "front" and abs(x - rw * 0.5) < 1.0 and abs(y - rh * 0.45) < 1.6:
            return (RADIANT if role == "archangel" else AZURE_HI) + (235,)
        return (0, 0, 0, 0)

    def robe_fn(x, y, rw, rh, fn):
        pleat = math.sin(x * 1.6) * 0.5 + 0.5
        c = lrgb(robe_lo, robe_hi, 0.30 + pleat * 0.50)
        if y == rh - 1:
            c = GOLD_DK
        elif y == rh - 2:
            c = GOLD_HI
        elif y == 0:
            c = GOLD
        elif fn == "front" and abs(x - rw * 0.5) < 0.9:
            c = GOLD_HI
        return c + (255,)

    def head_fn(x, y, rw, rh, fn):
        if fn == "front":
            # Serene porcelain face with detailed brows, glowing eyes, pale-gold bangs
            if y == 0 or (y == 1 and x in (0, 1, 6, 7)):
                return HAIR_GOLD + (255,)
            if y == 3 and x in (1, 2, 5, 6):
                return (GOLD_DK if role == "archangel" else MARBLE_DK) + (255,)
            if y == 4 and x in (2, 5):
                return (RADIANT if role == "archangel" else (TEAL_HI if role == "support" else AZURE_HI)) + (255,)
            if y == 4 and x in (1, 6):
                return IVORY_HI + (255,)
            if y == 5 and x in (2, 5):
                return lrgb(SKIN, (238, 178, 176), 0.45) + (255,)
            return lrgb(SKIN, IVORY_HI, 0.18 if y < 4 else 0.0) + (255,)
        if fn == "top":
            return lrgb(HAIR_GOLD, IVORY_HI, 0.25 if (x + y) % 3 == 0 else 0.0) + (255,)
        return lrgb(HAIR_GOLD, HAIR_SH, y / max(1.0, rh - 1)) + (255,)

    def head_glow(x, y, rw, rh, fn):
        if fn == "front" and y == 4 and x in (2, 5):
            return (RADIANT if role == "archangel" else (TEAL_HI if role == "support" else AZURE_HI)) + (255,)
        return (0, 0, 0, 0)

    def feather_fn(x, y, rw, rh, fn):
        u = x / max(1.0, rw - 1)
        v = y / max(1.0, rh - 1)
        tip = lrgb(IVORY_HI, (AZURE_HI if role in ("prayer", "judgment") else (TEAL_HI if role == "support" else GOLD_HI)), max(0.0, (u - 0.52) / 0.48))
        rib = math.sin(y * 1.9) * 0.5 + 0.5
        c = lrgb(MARBLE_SH, tip, 0.45 + rib * 0.50)
        if v < 0.2:
            c = lrgb(c, GOLD_HI, 0.42 if role == "archangel" else 0.18)
        return c + (255,)

    def feather_glow(x, y, rw, rh, fn):
        u = x / max(1.0, rw - 1)
        if u > 0.68:
            col = GOLD_HI if role == "archangel" else (TEAL_HI if role == "support" else AZURE_HI)
            return col + (int(120 + 135 * (u - 0.68) / 0.32),)
        return (0, 0, 0, 0)

    def gold_fn(x, y, rw, rh, fn):
        return lrgb(GOLD_HI, GOLD_DK, (x + y) / max(1.0, rw + rh - 2) * 0.72) + (255,)

    def gold_glow(x, y, rw, rh, fn):
        return (RADIANT if role == "archangel" else GOLD_HI) + (215,)

    def light_fn(x, y, rw, rh, fn):
        col = RADIANT if role == "archangel" else (TEAL_HI if role == "support" else AZURE_HI)
        return lrgb(AZURE if role != "archangel" else GOLD, col, 1.0 - y / max(1.0, rh - 1) * 0.55) + (255,)

    def light_glow(x, y, rw, rh, fn):
        return (RADIANT if role == "archangel" else (TEAL_HI if role == "support" else AZURE_HI)) + (255,)

    def shield_fn(x, y, rw, rh, fn):
        e = min(x, y, rw - 1 - x, rh - 1 - y)
        if e == 0:
            return GOLD_DK + (255,)
        if e == 1:
            return GOLD_HI + (255,)
        cx, cy = (rw - 1) * 0.5, (rh - 1) * 0.48
        if abs(x - cx) < 1.1 or abs(y - cy) < 1.1:
            return GOLD + (255,)
        if abs(x - cx) + abs(y - cy) < 3.0:
            return AZURE_HI + (255,)
        return lrgb(IVORY_HI, MARBLE_SH, y / max(1.0, rh - 1) * 0.55) + (255,)

    # Clean non-overlapping atlas
    paint_box(base, 0, 0, 8, 12, 4, armor_fn)
    paint_box(glow, 0, 0, 8, 12, 4, armor_glow)
    paint_box(base, 36, 0, 9, 8, 5, armor_fn)
    paint_box(glow, 36, 0, 9, 8, 5, armor_glow)
    paint_box(base, 76, 0, 10, 11, 6, robe_fn)
    paint_box(base, 0, 32, 8, 8, 8, head_fn)
    paint_box(glow, 0, 32, 8, 8, 8, head_glow)
    paint_box(base, 44, 32, 9, 9, 9, robe_fn)
    paint_box(base, 92, 32, 8, 10, 2, lambda x, y, rw, rh, fn: lrgb(HAIR_GOLD, HAIR_SH, y / max(1.0, rh - 1)) + (255,))
    # Limb & pauldron
    paint_box(base, 0, 64, 4, 12, 4, armor_fn)
    paint_box(base, 24, 64, 5, 5, 5, armor_fn)
    # Feather blades (long narrow wing segments!)
    paint_box(base, 56, 64, 14, 3, 1, feather_fn)
    paint_box(glow, 56, 64, 14, 3, 1, feather_glow)
    paint_box(base, 96, 64, 10, 3, 1, feather_fn)
    paint_box(glow, 96, 64, 10, 3, 1, feather_glow)
    paint_box(base, 128, 64, 18, 4, 1, feather_fn)
    paint_box(glow, 128, 64, 18, 4, 1, feather_glow)
    # Gold halo bar / rays / crown + dedicated crest/belt blocks so zero transparent UVs occur in-game!
    paint_box(base, 0, 96, 6, 1, 1, gold_fn)
    paint_box(glow, 0, 96, 6, 1, 1, gold_glow)
    paint_box(base, 148, 96, 11, 3, 7, gold_fn)   # belt / sash / crest block
    paint_box(glow, 148, 96, 11, 3, 7, gold_glow)
    paint_box(base, 188, 96, 2, 5, 8, gold_fn)    # guardian helm crest
    # Weapon shafts, glowing blades/orbs, tower shield, law tablet
    paint_box(base, 24, 96, 2, 22, 2, gold_fn)
    paint_box(base, 48, 96, 4, 18, 2, light_fn)
    paint_box(glow, 48, 96, 4, 18, 2, light_glow)
    paint_box(base, 88, 96, 10, 16, 2, shield_fn)
    paint_box(glow, 88, 96, 10, 16, 2, lambda x, y, rw, rh, fn: (AZURE_HI + (255,)) if (fn == "front" and abs(x - 4.5) + abs(y - 7.5) < 2.6) else (0, 0, 0, 0))
    paint_box(base, 124, 96, 6, 10, 1, armor_fn)
    paint_box(glow, 124, 96, 6, 10, 1, lambda x, y, rw, rh, fn: (GOLD_HI + (220,)) if (y in (2, 5, 7) and 1 <= x <= 4) else (0, 0, 0, 0))

    base.save(os.path.join(T_ENT, f"{name}.png"))
    glow.save(os.path.join(T_ENT, f"{name}_glow.png"))


def b(org, sz, uv, tone="armor", glow=False, rot=None):
    return {"origin": [round(v, 3) for v in org], "size": [round(v, 3) for v in sz], "uv": uv, "tone": tone, "glow": glow, "rotation": rot}


def add_halo_ring(target_list, cy, cz, radius, segs=8, thick=1.1, tilt_deg=0, vertical=False):
    # Open hollow octagonal glowing gold ring!
    for i in range(segs):
        a0 = (i / segs) * 2.0 * math.pi
        a1 = ((i + 1) / segs) * 2.0 * math.pi
        am = (a0 + a1) * 0.5
        seg_len = max(1.6, 2.0 * radius * math.sin(math.pi / segs) + 0.5)
        if vertical:
            mx = math.cos(am) * radius
            my = cy + math.sin(am) * radius
            target_list.append(b([mx - seg_len * 0.5, my - thick * 0.5, cz - thick * 0.5],
                                 [seg_len, thick, thick], [0, 96], "gold", True,
                                 rot=([mx, my, cz], "z", math.degrees(am) + 90)))
        else:
            mx = math.cos(am) * radius
            mz = cz + math.sin(am) * radius
            target_list.append(b([mx - seg_len * 0.5, cy - thick * 0.5, mz - thick * 0.5],
                                 [seg_len, thick, thick], [0, 96], "gold", True,
                                 rot=([mx, cy, mz], "y", -math.degrees(am) + 90)))


def add_feathered_wing(target_list, side, pivot_y, pivot_z, count, base_len, sweep_deg, rise_deg=0, uv=(56, 64), thick=2.6):
    # Layered stepped fan of distinct sculpted feathers (NEVER a flat rectangle!)
    for i in range(count):
        t = i / max(1, count - 1)
        flen = base_len * (1.0 - t * 0.42)
        pitch = -18.0 + t * 52.0 - rise_deg
        yaw = side * (-sweep_deg - t * 10.0)
        fy = pivot_y + i * (thick * 0.72) - count * thick * 0.25
        if side > 0:
            target_list.append(b([1.5, fy, pivot_z], [flen, thick, 1.0], list(uv), "wing", i == 0,
                                 rot=([1.5, fy + thick * 0.5, pivot_z], "y", yaw)))
            # Rotate angle in z for graceful arched fan spread
            target_list[-1]["rotation"] = ([1.5, fy + thick * 0.5, pivot_z], "z", pitch)
            target_list[-1]["yaw_offset"] = yaw
        else:
            target_list.append(b([-1.5 - flen, fy, pivot_z], [flen, thick, 1.0], list(uv), "wing", i == 0,
                                 rot=([-1.5, fy + thick * 0.5, pivot_z], "z", -pitch)))
            target_list[-1]["yaw_offset"] = yaw


def build_angel_geo(name, role):
    scale = {"judgment": 1.0, "prayer": 1.0, "support": 1.0, "guardian": 1.12, "archangel": 1.45}[role]
    parts = [
        {"name": "body", "pivot": [0, 0, 0], "boxes": [
            b([-4, -12, -2], [8, 12, 4], [0, 0], "armor", glow=True),
            b([-4.5, -12, -2.5], [9, 8, 5], [36, 0], "armor", glow=True),
            b([-5, -2, -3], [10, 11, 6], [76, 0], "robe"),
            # Layered hip tassets / waist sash
            b([-5.2, -3.5, -3.2], [10.4, 2.2, 6.4], [148, 96], "gold", True),
        ]},
        {"name": "head", "pivot": [0, -12, 0], "boxes": [
            b([-4, -8, -4], [8, 8, 8], [0, 32], "head", glow=True),
            b([-4.1, -2.5, 2.6], [8.2, 10.5, 2.0], [92, 32], "hair"),  # flowing golden back hair!
        ]},
        {"name": "right_arm", "pivot": [-5.5, -10.5, 0], "boxes": [
            b([-2, -1, -2], [4, 12, 4], [0, 64], "armor"),
            b([-2.8, -2.8, -2.5], [5.2, 4.8, 5.2], [24, 64], "armor"),
        ]},
        {"name": "left_arm", "pivot": [5.5, -10.5, 0], "boxes": [
            b([-2, -1, -2], [4, 12, 4], [0, 64], "armor"),
            b([-2.4, -2.8, -2.5], [5.2, 4.8, 5.2], [24, 64], "armor"),
        ]},
    ]
    if role != "prayer":
        parts.append({"name": "right_leg", "pivot": [-2.2, 0, 0], "boxes": [b([-2, 0, -2], [4, 12, 4], [0, 64], "armor")]})
        parts.append({"name": "left_leg", "pivot": [2.2, 0, 0], "boxes": [b([-2, 0, -2], [4, 12, 4], [0, 64], "armor")]})

    head_b = parts[1]["boxes"]
    r_arm = parts[2]["boxes"]
    l_arm = parts[3]["boxes"]
    wings = []

    if role == "judgment":
        add_halo_ring(head_b, -11.8, 0.0, 5.4, segs=8, thick=1.0, vertical=False)
        for s in (-1, 1):
            add_feathered_wing(wings, s, -9.0, 2.5, count=5, base_len=14.5, sweep_deg=26, rise_deg=12, uv=(56, 64), thick=2.8)
        r_arm.extend([
            b([-0.8, -14, -3.5], [1.6, 29, 1.6], [24, 96], "gold"),
            b([-1.8, -22, -3.8], [3.6, 9, 2.0], [48, 96], "light", True),
            b([-3.0, -13.5, -3.6], [6.0, 1.3, 1.6], [0, 96], "gold", True),
        ])
    elif role == "prayer":
        head_b.append(b([-4.5, -8.5, -4.5], [9, 9, 9], [44, 32], "robe"))
        add_halo_ring(head_b, -11.6, 0.0, 5.2, segs=8, thick=1.0, vertical=False)
        add_halo_ring(head_b, -13.4, 0.0, 3.6, segs=6, thick=0.85, vertical=False)
        for s in (-1, 1):
            add_feathered_wing(wings, s, -8.5, 2.5, count=4, base_len=12.5, sweep_deg=34, rise_deg=4, uv=(56, 64), thick=2.6)
        orb_b = [b([-2.2, -2.2, -2.2], [4.4, 4.4, 4.4], [48, 96], "light", True)]
        add_halo_ring(orb_b, 0.0, 0.0, 4.0, segs=8, thick=0.75, vertical=False)
        parts.append({"name": "prayer_orb", "pivot": [0, -6.5, -7.8], "boxes": orb_b})
    elif role == "support":
        add_halo_ring(head_b, -11.4, 0.8, 5.4, segs=8, thick=1.0, vertical=False)
        for s in (-1, 1):
            add_feathered_wing(wings, s, -8.5, 2.5, count=5, base_len=15.0, sweep_deg=20, rise_deg=18, uv=(56, 64), thick=2.8)
        r_arm.extend([
            b([-0.9, -15, -3.5], [1.8, 28, 1.8], [24, 96], "gold"),
            b([-2.2, -20.5, -4.0], [4.4, 4.4, 3.0], [48, 96], "light", True, rot=([0, -18.3, -2.5], "z", 45)),
        ])
        add_halo_ring(r_arm, -18.3, -2.5, 3.8, segs=8, thick=0.8, vertical=True)
    elif role == "guardian":
        head_b.append(b([-4.5, -8.6, -4.5], [9, 8.8, 9], [44, 32], "armor"))
        head_b.append(b([-1.0, -13.0, -3.8], [2.0, 4.6, 7.6], [188, 96], "gold", True))
        for s in (-1, 1):
            add_feathered_wing(wings, s, -9.0, 2.8, count=4, base_len=11.0, sweep_deg=32, rise_deg=6, uv=(96, 64), thick=2.8)
        l_arm.append(b([0.2, -4.5, -5.0], [9.8, 16.0, 2.0], [88, 96], "shield", True))
        r_arm.extend([
            b([-0.8, 9.0, -4.5], [1.6, 2.5, 4.5], [24, 96], "gold"),
            b([-2.8, 7.5, -4.6], [5.6, 1.4, 1.8], [0, 96], "gold", True),
            b([-1.4, -7.0, -4.6], [2.8, 14.5, 1.4], [48, 96], "light", True),
        ])
    else:
        # ARCHANGEL BOSS: Open multi-ring sun-ray halo, crowned helm, 6 majestic feathered wing fans, 2 law tablets, huge radiant greatsword
        add_halo_ring(head_b, -11.5, 2.8, 10.2, segs=12, thick=1.35, vertical=True)
        add_halo_ring(head_b, -11.5, 3.6, 6.8, segs=8, thick=1.0, vertical=True)
        # Sun-ray spikes radiating from outer halo
        for i in range(8):
            ang = math.radians(i * 45)
            rx = math.cos(ang) * 12.6
            ry = -11.5 + math.sin(ang) * 12.6
            head_b.append(b([rx - 0.7, ry - 2.2, 2.8], [1.4, 4.4, 1.0], [0, 96], "gold", True,
                            rot=([rx, ry, 3.3], "z", math.degrees(ang) - 90)))
        # Golden imperial crown band
        head_b.append(b([-4.6, -10.2, -4.6], [9.2, 2.0, 9.2], [148, 96], "gold", True))
        head_b.append(b([-1.2, -13.4, -4.8], [2.4, 4.0, 1.2], [148, 96], "gold", True))
        # 6 majestic layered feathered wings (upper pair soaring, mid pair sweeping wide, lower pair guarding)
        for s in (-1, 1):
            add_feathered_wing(wings, s, -15.5, 2.8, count=5, base_len=19.5, sweep_deg=18, rise_deg=26, uv=(128, 64), thick=3.2)
            add_feathered_wing(wings, s, -6.5, 3.4, count=5, base_len=21.5, sweep_deg=22, rise_deg=6, uv=(128, 64), thick=3.2)
            add_feathered_wing(wings, s, 2.0, 4.0, count=4, base_len=14.5, sweep_deg=26, rise_deg=-18, uv=(56, 64), thick=2.6)
        # 2 floating rune-carved Law Tablets flanking shoulders
        parts.append({"name": "law_tablets", "pivot": [0, -11, 0], "boxes": [
            b([-16.5, -8.5, -2.5], [6, 10, 1.2], [124, 96], "tablet", True, rot=([-13.5, -3.5, -2], "y", 24)),
            b([10.5, -8.5, -2.5], [6, 10, 1.2], [124, 96], "tablet", True, rot=([13.5, -3.5, -2], "y", -24)),
        ]})
        # Towering Radiant Law Greatsword
        r_arm.extend([
            b([-1.1, 8.0, -5.0], [2.2, 4.0, 2.2], [24, 96], "gold"),
            b([-5.6, 6.2, -4.8], [11.2, 2.2, 2.2], [0, 96], "gold", True),
            b([-2.2, -20.5, -4.5], [4.4, 27.0, 1.8], [48, 96], "light", True),
        ])

    parts.append({"name": "wings", "pivot": [0, 0, 0], "boxes": wings})
    geo = {"texture_size": [256, 256], "scale": scale, "role": role, "parts": parts}
    with open(os.path.join(M_ENT, f"{name}.geo.json"), "w", encoding="utf-8") as fh:
        json.dump(geo, fh, indent=2)
    return geo


# ---------------------------------------------------------------------------
# UV-sampled 3D preview renderer (reads ACTUAL generated 256x256 base + glow!)
# ---------------------------------------------------------------------------
def r3(p, rx, ry, rz):
    x, y, z = p
    c, s = math.cos(ry), math.sin(ry); x, z = x * c + z * s, -x * s + z * c
    c, s = math.cos(rx), math.sin(rx); y, z = y * c - z * s, y * s + z * c
    c, s = math.cos(rz), math.sin(rz); x, y = x * c - y * s, x * s + y * c
    return (x, y, z)


def sample_face_color(img, glow_img, uv, w, h, d, fname):
    u, v = int(uv[0]), int(uv[1])
    w, h, d = max(1, int(round(w))), max(1, int(round(h))), max(1, int(round(d)))
    rx, ry, rw, rh = {
        "top": (u + d, v, w, d),
        "bot": (u + d + w, v, w, d),
        "right": (u, v + d, d, h),
        "front": (u + d, v + d, w, h),
        "left": (u + d + w, v + d, d, h),
        "back": (u + 2 * d + w, v + d, w, h),
    }[fname]
    iw, ih = img.size
    rx = max(0, min(iw - 1, rx)); ry = max(0, min(ih - 1, ry))
    rw = max(1, min(iw - rx, rw)); rh = max(1, min(ih - ry, rh))
    px = img.load(); gpx = glow_img.load()
    rs = gs = bs = gr = gg = gb = ga = n = 0
    for yy in range(ry, ry + rh, max(1, rh // 4)):
        for xx in range(rx, rx + rw, max(1, rw // 4)):
            c = px[xx, yy]; g = gpx[xx, yy]
            if c[3] < 40 and g[3] < 40:
                continue
            rs += c[0]; gs += c[1]; bs += c[2]
            gr += g[0] * g[3]; gg += g[1] * g[3]; gb += g[2] * g[3]; ga += g[3]
            n += 1
    if n == 0:
        return (230, 226, 218), False
    base = (rs // n, gs // n, bs // n)
    if ga > 80 * n:
        mix = min(0.75, (ga / (255.0 * n)))
        base = lrgb(base, (gr // max(1, ga), gg // max(1, ga), gb // max(1, ga)), mix)
        return base, True
    return base, False


def render_geo(geo, tex_img, glow_img, size, yaw_deg, scale_px=4.0, cy_off=14):
    w, h = size
    panel = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(panel, "RGBA")
    ry = math.radians(yaw_deg)
    rx = math.radians(5)
    s = geo["scale"]
    quads = []
    for part in geo["parts"]:
        px, py, pz = part["pivot"]
        for bx in part["boxes"]:
            ox, oy, oz = bx["origin"]
            sx, sy, sz = bx["size"]
            x0, y0, z0 = ox + px, oy + py, oz + pz
            x1, y1, z1 = x0 + sx, y0 + sy, z0 + sz
            vs = {
                "000": (x0, y0, z0), "100": (x1, y0, z0), "110": (x1, y1, z0), "010": (x0, y1, z0),
                "001": (x0, y0, z1), "101": (x1, y0, z1), "111": (x1, y1, z1), "011": (x0, y1, z1),
            }
            ri = bx.get("rotation")
            yaw_off = bx.get("yaw_offset", 0)
            for k in list(vs.keys()):
                vx, vy, vz = vs[k]
                if ri:
                    rx0, ry0, rz0 = ri[0][0] + px, ri[0][1] + py, ri[0][2] + pz
                    ax, ang = ri[1], math.radians(ri[2])
                    rv = r3((vx - rx0, vy - ry0, vz - rz0),
                            ang if ax == "x" else 0,
                            ang if ax == "y" else 0,
                            ang if ax == "z" else 0)
                    vx, vy, vz = rv[0] + rx0, rv[1] + ry0, rv[2] + rz0
                    if yaw_off:
                        rv2 = r3((vx - rx0, vy - ry0, vz - rz0), 0, math.radians(yaw_off), 0)
                        vx, vy, vz = rv2[0] + rx0, rv2[1] + ry0, rv2[2] + rz0
                vs[k] = r3((vx * s, vy * s, vz * s), rx, ry, 0)
            for fname, ks in [
                ("front", ("000", "010", "110", "100")),
                ("back", ("101", "111", "011", "001")),
                ("right", ("001", "011", "010", "000")),
                ("left", ("100", "110", "111", "101")),
                ("bot", ("010", "011", "111", "110")),
                ("top", ("001", "000", "100", "101")),
            ]:
                ps = [vs[k] for k in ks]
                ax, ay, az = ps[1][0]-ps[0][0], ps[1][1]-ps[0][1], ps[1][2]-ps[0][2]
                cx_, cy_, cz_ = ps[2][0]-ps[0][0], ps[2][1]-ps[0][1], ps[2][2]-ps[0][2]
                nx, ny, nz = ay*cz_-az*cy_, az*cx_-ax*cz_, ax*cy_-ay*cx_
                nl = max(1e-6, math.sqrt(nx*nx+ny*ny+nz*nz))
                ld = max(0.0, (nx/nl)*(-0.32)+(ny/nl)*(-0.55)+(nz/nl)*(-0.58))
                col, is_gl = sample_face_color(tex_img, glow_img, bx["uv"], sx, sy, sz, fname)
                sh = 1.0 if (is_gl or bx["glow"]) else (0.76 + 0.26 * ld)
                col = tuple(min(255, int(c * sh)) for c in col)
                quads.append((sum(p[2] for p in ps)*0.25, ps, col, is_gl or bx["glow"]))
    quads.sort(key=lambda q: q[0], reverse=True)
    for _, ps, col, gl in quads:
        pts = [(w*0.5 + p[0]*scale_px/(1+p[2]*0.008), h*0.5 + cy_off + p[1]*scale_px/(1+p[2]*0.008)) for p in ps]
        edge = (255, 240, 186, 200) if gl else tuple(max(0, int(c*0.62)) for c in col) + (255,)
        d.polygon(pts, fill=col + (255,), outline=edge)
    return panel


def main():
    specs = [
        ("angel_judgment", "judgment", "審判型エンジェル (長槍・羽根5枚翼・傾斜光輪)"),
        ("angel_prayer", "prayer", "祈祷型エンジェル (ベール・二重光輪・浮遊光球)"),
        ("angel_support", "support", "支援型エンジェル (碧衣・羽根5枚翼・癒しの錫杖)"),
        ("angel_guardian", "guardian", "守護型エンジェル (重甲冑・白亜大盾・秩序の剣)"),
        ("archangel", "archangel", "大天使 [BOSS] (6枚翼扇・多重太陽輪・大剣・浮遊石板)"),
    ]
    geos = {}
    imgs = {}
    for name, role, _ in specs:
        build_uv_atlas(name, role)
        geos[name] = build_angel_geo(name, role)
        imgs[name] = (
            Image.open(os.path.join(T_ENT, f"{name}.png")).convert("RGBA"),
            Image.open(os.path.join(T_ENT, f"{name}_glow.png")).convert("RGBA"),
        )

    W, H = 1480, 960
    canvas = Image.new("RGBA", (W, H), (20, 24, 38, 255))
    d = ImageDraw.Draw(canvas, "RGBA")
    try:
        fl = ImageFont.truetype(r"C:\Windows\Fonts\meiryo.ttc", 22)
        fm = ImageFont.truetype(r"C:\Windows\Fonts\meiryo.ttc", 14)
        fs = ImageFont.truetype(r"C:\Windows\Fonts\meiryo.ttc", 12)
    except OSError:
        fl = fm = fs = ImageFont.load_default()

    d.rectangle([0, 0, W, 56], fill=(32, 38, 60, 255))
    d.line([(0, 56), (W, 56)], fill=GOLD_HI + (220,), width=2)
    d.text((20, 14), "Law Temple Entities — エンジェル4型 & 大天使ボス（多層羽翼・中空光輪・UV参照プレビュー）", fill=IVORY_HI + (255,), font=fl)

    def card(x, y, cw, ch, label, outline=GOLD):
        d.rounded_rectangle([x, y, x + cw, y + ch], radius=8, fill=(26, 32, 50, 255), outline=outline + (200,), width=2)
        d.text((x + 12, y + 8), label, fill=GOLD_HI + (255,), font=fm)

    for i, (name, role, title) in enumerate(specs[:4]):
        cx = 20 + (i % 2) * 726
        cy = 72 + (i // 2) * 282
        card(cx, cy, 714, 268, title)
        t_im, g_im = imgs[name]
        for v_i, (vlbl, vyaw) in enumerate([("正面", 0), ("横", 90), ("背面", 180)]):
            vx = cx + 14 + v_i * 232
            r = render_geo(geos[name], t_im, g_im, (222, 212), vyaw, scale_px=4.0, cy_off=24)
            canvas.alpha_composite(r, (vx, cy + 32))
            d.text((vx + 96, cy + 244), vlbl, fill=IVORY + (255,), font=fs)

    card(20, 636, 860, 304, specs[4][2], outline=GOLD_HI)
    at_im, ag_im = imgs["archangel"]
    for v_i, (vlbl, vyaw) in enumerate([("正面", 0), ("横", 90), ("背面", 180)]):
        vx = 36 + v_i * 280
        r = render_geo(geos["archangel"], at_im, ag_im, (264, 246), vyaw, scale_px=2.8, cy_off=32)
        canvas.alpha_composite(r, (vx, 668))
        d.text((vx + 116, 916), vlbl, fill=GOLD_HI + (255,), font=fs)

    card(896, 636, 564, 304, "シルエット・サイズ比較（同一縮尺）", outline=AZURE_HI)
    for i, (name, _, _) in enumerate(specs):
        vx = 904 + i * 110
        t_im, g_im = imgs[name]
        r = render_geo(geos[name], t_im, g_im, (116, 232), 0, scale_px=2.1, cy_off=36)
        canvas.alpha_composite(r, (vx, 676))
        d.text((vx + 40, 912), ["審判", "祈祷", "支援", "守護", "大天使"][i], fill=GOLD_HI + (255,) if i == 4 else IVORY + (255,), font=fs)

    for out_d in (ART_DIR, BLD_DIR):
        canvas.save(os.path.join(out_d, "law_temple_angels_preview.png"))
    print("Saved refined law_temple_angels_preview.png")


if __name__ == "__main__":
    main()
