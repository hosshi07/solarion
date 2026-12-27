"""Generate 3D model, textures, animated glow strip, HUD frames, skill icons, and previews
for 「断罪の鐘」 (solarion:judgment_bell).

Outputs:
  src/main/resources/assets/solarion/textures/item/judgment_bell.png
  src/main/resources/assets/solarion/textures/item/judgment_bell_anim.png (+ .mcmeta)
  src/main/resources/assets/solarion/models/item/judgment_bell.json
  src/main/resources/assets/solarion/textures/gui/abilities/law_bell.png          (40x40)
  src/main/resources/assets/solarion/textures/gui/abilities/law_bell_crown.png    (40x40)
  src/main/resources/assets/solarion/textures/gui/abilities/seraph_orbs.png       (24x24)
  src/main/resources/assets/solarion/textures/gui/abilities/sacred_pillars.png    (24x24)
  law_temple_judgment_bell_preview.png
  law_temple_judgment_bell_ui_preview.png
"""
from pathlib import Path
import json
import math
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
TEX_ITEM = ROOT / "src/main/resources/assets/solarion/textures/item"
MODEL_ITEM = ROOT / "src/main/resources/assets/solarion/models/item"
GUI_AB = ROOT / "src/main/resources/assets/solarion/textures/gui/abilities"
ART_OUT = Path(r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc\law_temple_previews")
BUILD_OUT = ROOT / "build/law_temple_previews"
for d in (TEX_ITEM, MODEL_ITEM, GUI_AB, ART_OUT, BUILD_OUT):
    d.mkdir(parents=True, exist_ok=True)

def load_font(sz):
    for p in [r"C:\Windows\Fonts\meiryo.ttc", r"C:\Windows\Fonts\msgothic.ttc", r"C:\Windows\Fonts\YuGothM.ttc"]:
        if Path(p).exists():
            return ImageFont.truetype(p, sz)
    return ImageFont.load_default()

def lerp_c(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))

# ---------------------------------------------------------------------------
# 1. 64x64 Material Atlas (judgment_bell.png)
# ---------------------------------------------------------------------------
CHALK_HI = (250, 248, 242)
CHALK_MD = (224, 220, 208)
CHALK_SH = (176, 170, 156)
GOLD_HI = (255, 232, 134)
GOLD_MD = (226, 178, 56)
GOLD_SH = (138, 96, 22)
BRONZE = (88, 60, 22)
CYAN_HI = (210, 250, 255)
CYAN_MD = (92, 214, 248)
CYAN_SH = (32, 118, 168)

atlas = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
ad = ImageDraw.Draw(atlas)

# Tile A (0..31, 0..31): Chalk marble bell body with subtle gold filigree & flute lines
for y in range(32):
    for x in range(32):
        flute = 0.5 + 0.5 * math.sin(x * math.pi / 4.0)
        v = y / 31.0
        col = lerp_c(CHALK_SH, CHALK_HI, 0.35 + 0.45 * flute + 0.15 * (1.0 - v))
        if y in (2, 3, 28, 29):
            col = lerp_c(GOLD_MD, GOLD_HI, flute)
        elif y in (1, 30):
            col = GOLD_SH
        elif y in (14, 15, 16, 17) and ((x // 2) % 2 == 0):
            col = lerp_c(CYAN_SH, CYAN_MD, 0.6)
        atlas.putpixel((x, y), col + (255,))

# Tile B (32..63, 0..31): Clean radiant burnished gold filigree plate (no dark center seam)
for y in range(32):
    for x in range(32):
        edge = min(x, 31 - x, y, 31 - y)
        if edge == 0:
            col = GOLD_SH
        elif edge == 1:
            col = GOLD_HI
        else:
            sheen = 0.5 + 0.5 * math.sin((x * 0.25 + y * 0.2))
            col = lerp_c(GOLD_MD, GOLD_HI, 0.28 + 0.58 * sheen)
            if y in (8, 23) or x in (8, 23):
                col = lerp_c(GOLD_HI, CHALK_HI, 0.30)
            elif y in (15, 16) and x in (15, 16):
                col = CHALK_HI
        atlas.putpixel((32 + x, y), col + (255,))

# Tile C (0..31, 32..63): Seraph wing feathers (ivory tips, chalk body, gold spine)
for y in range(32):
    for x in range(32):
        u = x / 31.0
        v = y / 31.0
        rib = 0.5 + 0.5 * math.sin(y * 1.45)
        base = lerp_c(CHALK_SH, CHALK_HI, 0.35 + 0.6 * rib)
        if u > 0.62:
            base = lerp_c(base, CYAN_HI, (u - 0.62) / 0.38 * 0.65)
        if v < 0.16:
            base = lerp_c(base, GOLD_HI, 0.85)
        elif v < 0.24:
            base = GOLD_MD
        atlas.putpixel((x, 32 + y), base + (255,))

# Tile D (32..63, 32..63): Ivory grip & carved dark-bronze interior recess
for y in range(32):
    for x in range(32):
        if x < 16:  # grip wrap
            stripe = ((x + y) // 3) % 2
            col = lerp_c(CHALK_MD, CHALK_HI, 0.7) if stripe == 0 else lerp_c(GOLD_SH, GOLD_MD, 0.55)
        else:       # dark interior & bronze shadow recess
            d_val = (y / 31.0)
            col = lerp_c((38, 34, 44), (96, 78, 52), d_val)
            if y > 24:
                col = lerp_c(col, CYAN_SH, (y - 24) / 7.0 * 0.6)
        atlas.putpixel((32 + x, 32 + y), col + (255,))

atlas.save(TEX_ITEM / "judgment_bell.png")

# ---------------------------------------------------------------------------
# 2. Animated Glow Strip (judgment_bell_anim.png 16x64, 4 frames)
# ---------------------------------------------------------------------------
anim = Image.new("RGBA", (16, 64), (0, 0, 0, 0))
for f in range(4):
    pulse = 0.55 + 0.45 * math.sin(f * math.tau / 4.0)
    for y in range(16):
        for x in range(16):
            cx, cy = abs(x - 7.5) / 7.5, abs(y - 7.5) / 7.5
            r = math.hypot(cx, cy)
            c = lerp_c(CYAN_MD, (255, 250, 206), max(0.0, 1.0 - r * 0.75) * 0.55 + 0.35 * pulse)
            if r < 0.35:
                c = lerp_c(c, (255, 255, 255), 0.7)
            elif r > 0.85:
                c = lerp_c(GOLD_MD, GOLD_HI, pulse)
            anim.putpixel((x, f * 16 + y), c + (255,))
anim.save(TEX_ITEM / "judgment_bell_anim.png")
(TEX_ITEM / "judgment_bell_anim.png.mcmeta").write_text(
    json.dumps({"animation": {"frametime": 4, "interpolate": True}}, indent=2),
    encoding="utf-8",
)

# ---------------------------------------------------------------------------
# 3. Sculpted 3D Handbell-Scepter Model (models/item/judgment_bell.json)
#    Coordinate space: center X=8, Z=8, Y=0 (mouth/base) .. Y=16+ (halo)
# ---------------------------------------------------------------------------
def face(uv, tex="#main"):
    return {"uv": uv, "texture": tex}

def all_faces(uv, tex="#main"):
    return {k: face(uv, tex) for k in ("north", "south", "east", "west", "up", "down")}

def box(name, f, t, uv, tex="#main", rot=None):
    el = {"name": name, "from": f, "to": t, "faces": all_faces(uv, tex)}
    if rot:
        el["rotation"] = rot
    return el

elements = []
# UVs mapped in 0..16 units over 64x64 atlas:
UV_CHALK = [0.2, 0.2, 7.8, 7.8]
UV_GOLD = [8.2, 0.2, 15.8, 7.8]
UV_WING = [0.2, 8.2, 7.8, 15.8]
UV_GRIP = [8.2, 8.2, 11.8, 15.8]
UV_DARK = [12.2, 8.2, 15.8, 15.8]
UV_GLOW = [0, 0, 16, 16]

# A. Bell Skirt (flared stepped sanctuary bell, Y=1.0..8.5)
elements.append(box("bell_rim_outer", [3.6, 1.0, 3.6], [12.4, 2.2, 12.4], UV_GOLD))
elements.append(box("bell_rim_bevel", [4.1, 2.0, 4.1], [11.9, 2.8, 11.9], UV_CHALK))
elements.append(box("bell_interior", [4.6, 1.2, 4.6], [11.4, 2.4, 11.4], UV_DARK))
elements.append(box("bell_lower_wall", [4.6, 2.8, 4.6], [11.4, 4.8, 11.4], UV_CHALK))
elements.append(box("bell_rune_waist", [4.8, 4.6, 4.8], [11.2, 5.5, 11.2], UV_GLOW, "#glow"))
elements.append(box("bell_mid_body", [5.2, 5.5, 5.2], [10.8, 7.2, 10.8], UV_CHALK))
elements.append(box("bell_shoulder", [5.8, 7.1, 5.8], [10.2, 8.2, 10.2], UV_GOLD))
elements.append(box("bell_dome_cap", [6.4, 8.1, 6.4], [9.6, 8.9, 9.6], UV_CHALK))

# 4 vertical sculpted embossed gold ribs along the bell sides
for ang_deg, sx, sz, dx, dz in [
    (0, 0.7, 0.5, 0, -3.55),
    (0, 0.7, 0.5, 0, 3.05),
    (0, 0.5, 0.7, -3.55, 0),
    (0, 0.5, 0.7, 3.05, 0),
]:
    if dz != 0:
        elements.append(box("rib_z", [7.65, 2.0, 8 + dz], [8.35, 7.9, 8 + dz + sz], UV_GOLD))
    else:
        elements.append(box("rib_x", [8 + dx, 2.0, 7.65], [8 + dx + sx, 7.9, 8.35], UV_GOLD))

# Suspended glowing diamond clapper inside the bell mouth
elements.append(box("clapper_rod", [7.7, 0.6, 7.7], [8.3, 3.2, 8.3], UV_GOLD))
elements.append(box("clapper_orb", [7.0, -0.3, 7.0], [9.0, 1.3, 9.0], UV_GLOW, "#glow"))

# B. Handle & Pommel (fluted upright ceremonial scepter handle Y=8.9..14.6)
elements.append(box("collar_ring", [6.6, 8.8, 6.6], [9.4, 9.6, 9.4], UV_GOLD))
elements.append(box("handle_lower", [7.2, 9.6, 7.2], [8.8, 12.6, 8.8], UV_GRIP))
elements.append(box("handle_band", [6.9, 12.2, 6.9], [9.1, 12.8, 9.1], UV_GOLD))
elements.append(box("handle_upper", [7.2, 12.8, 7.2], [8.8, 14.0, 8.8], UV_GRIP))
elements.append(box("pommel_crown", [6.9, 13.8, 6.9], [9.1, 14.7, 9.1], UV_GOLD))
elements.append(box("pommel_gem", [7.2, 14.5, 7.2], [8.8, 15.9, 8.8], UV_GLOW, "#glow",
                    rot={"origin": [8, 15.2, 8], "axis": "z", "angle": 45}))

# C. Twin Swept Seraph Wings mounted on the bell shoulder
for side in (-1, 1):
    # Primary upper feather sweep
    elements.append(box(f"wing_hi_{side}", [8 + (2.0 if side > 0 else -7.4), 7.6, 7.55],
                        [8 + (7.4 if side > 0 else -2.0), 9.2, 8.45], UV_WING,
                        rot={"origin": [8 + side * 2.1, 8.4, 8.0], "axis": "z", "angle": -22.5 * side}))
    # Secondary mid feather
    elements.append(box(f"wing_mid_{side}", [8 + (1.8 if side > 0 else -6.3), 6.2, 7.6],
                        [8 + (6.3 if side > 0 else -1.8), 7.5, 8.4], UV_WING,
                        rot={"origin": [8 + side * 1.9, 6.8, 8.0], "axis": "z", "angle": -0.0}))
    # Lower glowing feather tip
    elements.append(box(f"wing_lo_{side}", [8 + (1.8 if side > 0 else -5.2), 4.9, 7.7],
                        [8 + (5.2 if side > 0 else -1.8), 6.0, 8.3], UV_GLOW, "#glow",
                        rot={"origin": [8 + side * 1.8, 5.4, 8.0], "axis": "z", "angle": 22.5 * side}))

# D. Continuous Hollow Golden Halo Ring behind the crown (Z=9.4, centered Y=12.4, R=3.4)
# Built as a seamless connected octagon using Minecraft-valid 0° / ±45° rotations!
halo_bars = [
    ("halo_top",    [6.6, 15.3, 9.2], [9.4, 16.0, 9.8], None),
    ("halo_bot",    [6.6,  8.8, 9.2], [9.4,  9.5, 9.8], None),
    ("halo_left",   [4.4, 11.0, 9.2], [5.1, 13.8, 9.8], None),
    ("halo_right",  [10.9,11.0, 9.2], [11.6,13.8, 9.8], None),
    ("halo_tl",     [4.6, 14.3, 9.2], [7.2, 15.0, 9.8], {"origin": [5.9, 14.65, 9.5], "axis": "z", "angle": 45}),
    ("halo_tr",     [8.8, 14.3, 9.2], [11.4,15.0, 9.8], {"origin": [10.1,14.65, 9.5], "axis": "z", "angle": -45}),
    ("halo_bl",     [4.6,  9.8, 9.2], [7.2, 10.5, 9.8], {"origin": [5.9, 10.15, 9.5], "axis": "z", "angle": -45}),
    ("halo_br",     [8.8,  9.8, 9.2], [11.4,10.5, 9.8], {"origin": [10.1,10.15, 9.5], "axis": "z", "angle": 45}),
]
for hname, hf, ht, hrot in halo_bars:
    elements.append(box(hname, hf, ht, UV_GOLD, rot=hrot))

model = {
    "textures": {
        "main": "solarion:item/judgment_bell",
        "glow": "solarion:item/judgment_bell_anim",
        "particle": "solarion:item/judgment_bell",
    },
    "elements": elements,
    "display": {
        "gui": {"rotation": [16, -32, 0], "translation": [0, 0.2, 0], "scale": [0.92, 0.92, 0.92]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 3.0, 0], "scale": [0.58, 0.58, 0.58]},
        "fixed": {"rotation": [0, 0, 0], "translation": [0, 0.2, 0], "scale": [0.88, 0.88, 0.88]},
        "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, -1.6, 0.6], "scale": [0.78, 0.78, 0.78]},
        "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, -1.6, 0.6], "scale": [0.78, 0.78, 0.78]},
        "firstperson_righthand": {"rotation": [-6, -18, 4], "translation": [0.4, 0.6, -0.4], "scale": [0.66, 0.66, 0.66]},
        "firstperson_lefthand": {"rotation": [-6, 18, -4], "translation": [-0.4, 0.6, -0.4], "scale": [0.66, 0.66, 0.66]},
    },
}
(MODEL_ITEM / "judgment_bell.json").write_text(json.dumps(model, indent=2), encoding="utf-8")

# ---------------------------------------------------------------------------
# 4. Multi-Ability HUD Frames (40x40) & Skill Icons (24x24)
# ---------------------------------------------------------------------------
ink = "#161826"
chalk = "#F4F1E8"
chalk_sh = "#B8B2A2"
gold_hi = "#FFE88E"
gold = "#E6BD5A"
gold_dk = "#9E7324"
cyan = "#7CEBFF"
cyan_dk = "#2C7FA8"
white = "#FFFFF4"

def draw_frame(active: bool) -> Image.Image:
    im = Image.new("RGBA", (40, 40), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    def half(pts, fill, edge=None):
        for s in (1, -1):
            d.polygon([(x if s == 1 else 39 - x, y) for x, y in pts], fill=fill, outline=edge)

    # Sanctuary octagonal frame layers
    layers = [
        ink,
        gold_hi if active else gold_dk,
        "#3A3D52" if active else "#262938",
        cyan if active else gold,
        "#181B29",
    ]
    for k, c in enumerate(layers):
        a = 2 + k
        b = 39 - a
        d.polygon([(a, 10), (10, a), (29, a), (b, 10), (b, 29), (29, b), (10, b), (a, 29)], fill=c)

    if active:
        # Spread feathered white-gold seraph wings embracing the selected bell slot
        half([(7, 20), (1, 13), (0, 4), (7, 7), (14, 12)], chalk, gold_dk)
        half([(5, 13), (2, 6), (8, 8), (11, 12)], white)
        half([(7, 21), (1, 27), (3, 35), (11, 31)], chalk_sh, gold_dk)
        half([(5, 25), (3, 31), (8, 28)], cyan)
        # Crowning hollow golden halo arch at top
        d.arc([11, 0, 28, 12], start=190, end=350, fill=gold_hi, width=2)
        d.polygon([(19, 1), (23, 5), (19, 9), (15, 5)], fill=cyan, outline=gold_hi)
        d.point((19, 4), fill=white)
        # Bottom radiant diamond gem
        d.polygon([(19, 32), (23, 35), (19, 39), (15, 35)], fill=cyan, outline=gold_hi)
        d.point((19, 35), fill=white)
        for sx in (5, 34):
            d.polygon([(sx, 17), (sx + 2, 19), (sx, 21), (sx - 2, 19)], fill=gold_hi)
    else:
        # Subtle closed ivory wing-fins & small top gold diamond crest
        half([(7, 17), (2, 13), (2, 23), (7, 25)], chalk_sh, ink)
        half([(6, 18), (3, 15), (3, 21), (6, 22)], chalk)
        d.polygon([(19, 2), (22, 5), (19, 8), (16, 5)], fill=gold, outline=ink)
        d.point((19, 4), fill=gold_hi)
        for sx in (5, 34):
            d.polygon([(sx, 18), (sx + 1, 19), (sx, 20), (sx - 1, 19)], fill=gold)
    return im

frame_idle = draw_frame(False)
frame_active = draw_frame(True)
frame_idle.save(GUI_AB / "law_bell.png")
frame_active.save(GUI_AB / "law_bell_crown.png")

# Icon 1: seraph_orbs.png (24x24) — 7 golden-cyan Order orbs fanning from thin magic arc
orb_ic = Image.new("RGBA", (24, 24), (0, 0, 0, 0))
od = ImageDraw.Draw(orb_ic)
od.arc([2, 11, 22, 25], start=195, end=345, fill=gold_dk, width=2)
od.arc([3, 12, 21, 24], start=195, end=345, fill=gold_hi, width=1)
orb_pts = [
    (4, 10, 2, gold), (7, 6, 2, cyan), (10, 4, 2, gold_hi),
    (12, 9, 3, white),
    (14, 4, 2, gold_hi), (17, 6, 2, cyan), (20, 10, 2, gold),
]
for ox, oy, r, col in orb_pts:
    od.line([(12, 19), (ox, oy)], fill=gold, width=1)
for ox, oy, r, col in orb_pts:
    od.ellipse([ox - r - 1, oy - r - 1, ox + r + 1, oy + r + 1], fill=ink)
    od.ellipse([ox - r, oy - r, ox + r, oy + r], fill=col)
    od.point((ox - r // 2, oy - r // 2), fill=white)
# Origin crystal spark
od.polygon([(12, 16), (14, 19), (12, 22), (10, 19)], fill=cyan, outline=gold_hi)
orb_ic.save(GUI_AB / "seraph_orbs.png")

# Icon 2: sacred_pillars.png (24x24) — vertical blazing judgment pillar through halo ring
pil_ic = Image.new("RGBA", (24, 24), (0, 0, 0, 0))
pd = ImageDraw.Draw(pil_ic)
# Outer halo at top
pd.ellipse([3, 2, 20, 7], outline=gold_dk, width=2)
pd.ellipse([4, 3, 19, 6], outline=gold_hi, width=1)
# Descending radiant beam
pd.rectangle([7, 4, 16, 20], fill=gold_dk)
pd.rectangle([8, 4, 15, 20], fill=gold)
pd.rectangle([10, 2, 13, 21], fill=gold_hi)
pd.rectangle([11, 2, 12, 21], fill=white)
# Ground impact magic ring
pd.ellipse([2, 16, 21, 22], outline=cyan_dk, width=2)
pd.ellipse([3, 17, 20, 21], outline=cyan, width=1)
pd.ellipse([6, 18, 17, 20], fill=white)
# Side miniature pillars hinting at multi-column rain
for sx in (4, 19):
    pd.line([(sx, 7), (sx, 18)], fill=gold, width=2)
    pd.line([(sx, 7), (sx, 17)], fill=white, width=1)
pil_ic.save(GUI_AB / "sacred_pillars.png")

# ---------------------------------------------------------------------------
# 5. Render 3D Model Preview & HUD Preview Sheets
# ---------------------------------------------------------------------------
def rot3(p, rx, ry, rz):
    x, y, z = p
    if rx:
        c, s = math.cos(rx), math.sin(rx)
        y, z = y * c - z * s, y * s + z * c
    if ry:
        c, s = math.cos(ry), math.sin(ry)
        x, z = x * c + z * s, -x * s + z * c
    if rz:
        c, s = math.cos(rz), math.sin(rz)
        x, y = x * c - y * s, x * s + y * c
    return (x, y, z)

def sample_col(uv, tex_key):
    if tex_key == "#glow":
        return (198, 244, 255), True
    u0, v0, u1, v1 = [int(v * 4) for v in uv]
    u0 = max(0, min(63, u0)); u1 = max(u0 + 1, min(64, u1))
    v0 = max(0, min(63, v0)); v1 = max(v0 + 1, min(64, v1))
    rs = gs = bs = n = 0
    for yy in range(v0, v1, 2):
        for xx in range(u0, u1, 2):
            c = atlas.getpixel((xx, yy))
            rs += c[0]; gs += c[1]; bs += c[2]; n += 1
    return (rs // n, gs // n, bs // n), False

def render_bell(size, yaw_deg=0, pitch_deg=10, roll_deg=0, scale_px=15.0, cy_off=26):
    w, h = size
    im = Image.new("RGBA", (w, h), (22, 26, 38, 255))
    d = ImageDraw.Draw(im)
    for y in range(h):
        t = y / max(1, h - 1)
        d.line([(0, y), (w, y)], fill=(int(20 + 22 * t), int(26 + 26 * t), int(44 + 34 * t), 255))

    rx, ry, rz = math.radians(pitch_deg), math.radians(yaw_deg), math.radians(roll_deg)
    quads = []
    for el in elements:
        fx, fy, fz = el["from"]
        tx, ty, tz = el["to"]
        vs = {
            "000": (fx - 8, fy - 8, fz - 8), "100": (tx - 8, fy - 8, fz - 8),
            "110": (tx - 8, ty - 8, fz - 8), "010": (fx - 8, ty - 8, fz - 8),
            "001": (fx - 8, fy - 8, tz - 8), "101": (tx - 8, fy - 8, tz - 8),
            "111": (tx - 8, ty - 8, tz - 8), "011": (fx - 8, ty - 8, tz - 8),
        }
        ri = el.get("rotation")
        for k in list(vs.keys()):
            vx, vy, vz = vs[k]
            if ri:
                px, py, pz = ri["origin"][0] - 8, ri["origin"][1] - 8, ri["origin"][2] - 8
                ang = math.radians(ri["angle"])
                ax = ri["axis"]
                rv = rot3((vx - px, vy - py, vz - pz),
                          ang if ax == "x" else 0,
                          ang if ax == "y" else 0,
                          ang if ax == "z" else 0)
                vx, vy, vz = rv[0] + px, rv[1] + py, rv[2] + pz
            vs[k] = rot3((vx, vy, vz), rx, ry, rz)
        for fk, ks in [
            ("north", ("000", "010", "110", "100")),
            ("south", ("101", "111", "011", "001")),
            ("west", ("001", "011", "010", "000")),
            ("east", ("100", "110", "111", "101")),
            ("up", ("010", "011", "111", "110")),
            ("down", ("001", "000", "100", "101")),
        ]:
            ps = [vs[k] for k in ks]
            finfo = el["faces"][fk]
            base, gl = sample_col(finfo["uv"], finfo["texture"])
            ax_, ay_, az_ = ps[1][0]-ps[0][0], ps[1][1]-ps[0][1], ps[1][2]-ps[0][2]
            cx_, cy_, cz_ = ps[2][0]-ps[0][0], ps[2][1]-ps[0][1], ps[2][2]-ps[0][2]
            nx, ny, nz = ay_*cz_-az_*cy_, az_*cx_-ax_*cz_, ax_*cy_-ay_*cx_
            nl = max(1e-6, math.sqrt(nx*nx+ny*ny+nz*nz))
            ld = max(0.0, (nx/nl)*(-0.35)+(ny/nl)*(0.65)+(nz/nl)*(0.55))
            sh = 1.05 if gl else (0.70 + 0.36 * ld)
            col = tuple(min(255, int(c * sh)) for c in base)
            quads.append((sum(p[2] for p in ps) * 0.25, ps, col, gl))
    quads.sort(key=lambda q: q[0], reverse=True)
    for _, ps, col, gl in quads:
        pts = [(w * 0.5 + p[0] * scale_px, h * 0.5 + cy_off - p[1] * scale_px) for p in ps]
        edge = (255, 248, 200, 220) if gl else tuple(max(0, int(c * 0.55)) for c in col) + (255,)
        d.polygon(pts, fill=col + (255,), outline=edge)
    return im

# Sheet 1: 3D Weapon Preview
sheet = Image.new("RGBA", (1420, 560), (14, 16, 26, 255))
sd = ImageDraw.Draw(sheet)
f_t, f_l = load_font(24), load_font(17)
sd.text((28, 16), "断罪の鐘 (solarion:judgment_bell) — 3Dモデルプレビュー", font=f_t, fill=(255, 240, 190, 255))
views = [
    (render_bell((310, 440), 0, 8, 0, 17.5, 16), (26, 68), "正面 (Front)"),
    (render_bell((310, 440), 90, 8, 0, 17.5, 16), (358, 68), "側面 (Side)"),
    (render_bell((310, 440), 180, 8, 0, 17.5, 16), (690, 68), "背面 (Back)"),
    (render_bell((360, 210), -32, 16, 0, 10.5, 6), (1022, 68), "GUI / インベントリ"),
    (render_bell((360, 210), -18, -6, 4, 10.0, 10), (1022, 298), "一人称 (1st Person)"),
]
for im, (px, py), lbl in views:
    sheet.paste(im, (px, py))
    sd.rectangle([px, py, px + im.width, py + im.height], outline=(216, 182, 86, 220), width=2)
    sd.text((px + 10, py + 8), lbl, font=f_l, fill=(255, 244, 204, 255))

sheet.save(ART_OUT / "law_temple_judgment_bell_preview.png")
sheet.save(BUILD_OUT / "law_temple_judgment_bell_preview.png")

# Sheet 2: Multi-Ability HUD Frames & Icons Preview
ui_sheet = Image.new("RGBA", (1120, 420), (16, 19, 30, 255))
ud = ImageDraw.Draw(ui_sheet)
ud.text((28, 16), "断罪の鐘 — 複数能力UIフレーム・アイコンプレビュー", font=f_t, fill=(255, 240, 190, 255))
for img, px, py, lbl, sc in [
    (frame_idle, 32, 78, "未選択枠 (40×40)", 3),
    (frame_active, 208, 78, "選択枠 (40×40)", 3),
    (orb_ic, 404, 100, "聖光の斉射 (24×24)", 4),
    (pil_ic, 608, 100, "聖裁の光柱 (24×24)", 4),
]:
    up = img.resize((img.width * sc, img.height * sc), Image.NEAREST)
    ui_sheet.paste(up, (px, py), up)
    ud.text((px, py + up.height + 14), lbl, font=f_l, fill=(236, 232, 218, 255))

# Assembled HUD mockup on right
mx, my = 840, 82
ud.text((mx, my - 24), "HUD組込イメージ (×2)", font=f_l, fill=(255, 236, 178, 255))
mock = Image.new("RGBA", (110, 64), (10, 12, 20, 180))
mock.paste(frame_active, (12, 4), frame_active)
mock.paste(orb_ic.resize((24, 24), Image.NEAREST), (20, 12), orb_ic.resize((24, 24), Image.NEAREST))
mock.paste(frame_idle.resize((32, 32), Image.NEAREST), (56, 8), frame_idle.resize((32, 32), Image.NEAREST))
mock.paste(pil_ic.resize((19, 19), Image.NEAREST), (62, 14), pil_ic.resize((19, 19), Image.NEAREST))
md = ImageDraw.Draw(mock)
md.rectangle([0, 48, 109, 62], fill=(24, 27, 41, 235), outline=(230, 189, 90, 255))
mock_up = mock.resize((220, 128), Image.NEAREST)
ui_sheet.paste(mock_up, (mx, my), mock_up)
ud.text((mx + 56, my + 100), "聖光の斉射", font=f_l, fill=(255, 247, 214, 255))

ui_sheet.save(ART_OUT / "law_temple_judgment_bell_ui_preview.png")
ui_sheet.save(BUILD_OUT / "law_temple_judgment_bell_ui_preview.png")
print("Generated Judgment Bell 3D model, HUD frames, icons, and preview sheets!")
