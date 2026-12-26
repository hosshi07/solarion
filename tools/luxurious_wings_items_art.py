"""Generate high-quality assets and visual previews for the two Luxurious Wings items:
  1. 夜闇の翼外套 (nightwing_mantle): 32x256 8-frame animated 2D cloak icon + item model
  2. 紅翼の扇 (crimson_wing_fan): 128x128 smooth brushed Damascus-obsidian/gold/crimson
     texture, 64x512 animated edge-glow FX strip, bespoke multi-part 3D Gothic war-fan
     model JSON (7 fanned ribs, layered crimson feather membranes, ruby pivot medallions,
     hanging gold chain & crimson silk tassel), and 3D + 4-context preview sheets.
Run from Solarion root: python tools/luxurious_wings_items_art.py
"""
from __future__ import annotations

import json
import math
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/solarion"
ITEM_TEX = ASSETS / "textures/item"
ITEM_MOD = ASSETS / "models/item"
PREVIEW_DIRS = [
    ROOT / "build/weapon_previews",
    Path(r"C:/Users/hosshi/.gemini/antigravity/brain/9d24963a-da7b-4077-93d2-353cf25f61cc/weapon_previews"),
]

for p in (ITEM_TEX, ITEM_MOD, *PREVIEW_DIRS):
    p.mkdir(parents=True, exist_ok=True)


def clamp(v, lo=0, hi=255):
    return max(lo, min(hi, int(round(v))))


def load_font(size):
    for p in (r"C:\Windows\Fonts\meiryob.ttc", r"C:\Windows\Fonts\msgothic.ttc", r"C:\Windows\Fonts\arialbd.ttf"):
        if Path(p).exists():
            return ImageFont.truetype(p, size)
    return ImageFont.load_default()


# -------------------------------------------------------------------------
# 1. 夜闇の翼外套 (nightwing_mantle) — 32x256 animated 2D winged cloak icon
# -------------------------------------------------------------------------
def draw_mantle_frame(frame_idx: int) -> Image.Image:
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    px = im.load()
    d = ImageDraw.Draw(im)
    phase = frame_idx * (math.tau / 8.0)

    # Subtle drifting crimson-black wind gust aura behind cloak
    for i in range(6):
        t = ((frame_idx + i * 1.4) % 8) / 8.0
        ex = clamp(round(4 + (i % 2) * 23 + math.sin(phase + i * 1.7) * 2.2), 1, 30)
        ey = clamp(round(24 - t * 18), 1, 30)
        px[ex, ey] = (232, 42, 74, clamp(220 * (1 - t * 0.4))) if i % 2 == 0 else (48, 12, 32, 180)

    flutter = math.sin(phase) * 1.6
    # Spread scalloped bat-wing shoulders
    lw = [(13, 8), (5, 4 + round(flutter * 0.5)), (2, 12 + round(flutter)), (5, 22), (8, 18), (11, 25)]
    rw = [(18, 8), (26, 4 - round(flutter * 0.5)), (29, 12 - round(flutter)), (26, 22), (23, 18), (20, 25)]
    d.polygon(lw, fill=(108, 12, 34, 245), outline=(22, 10, 24, 255))
    d.polygon(rw, fill=(108, 12, 34, 245), outline=(22, 10, 24, 255))
    # Wing rib highlights in obsidian & gold
    d.line([(13, 8), (5, 5 + round(flutter * 0.5)), (2, 12 + round(flutter))], fill=(226, 182, 92, 255))
    d.line([(18, 8), (26, 5 - round(flutter * 0.5)), (29, 12 - round(flutter))], fill=(226, 182, 92, 255))
    d.line([(12, 12), (5, 19)], fill=(182, 26, 56, 225))
    d.line([(19, 12), (26, 19)], fill=(182, 26, 56, 225))

    # Central flowing obsidian velvet mantle body
    hem_off = round(math.sin(phase * 1.0) * 1.1)
    body = [(11, 7), (20, 7), (23, 21), (19, 28 + hem_off), (16, 24), (12, 28 - hem_off), (8, 21)]
    d.polygon(body, fill=(24, 14, 30, 255), outline=(10, 6, 14, 255))
    # Inner crimson silk shading & gold vertical hems
    d.polygon([(13, 10), (18, 10), (19, 24), (16, 22), (12, 24)], fill=(68, 12, 30, 240))
    d.line([(11, 9), (9, 21)], fill=(218, 174, 86, 255))
    d.line([(20, 9), (22, 21)], fill=(218, 174, 86, 255))

    # High crimson-lined collar + glowing ruby clasp
    d.polygon([(10, 4), (16, 7), (21, 4), (21, 9), (10, 9)], fill=(154, 18, 44, 255), outline=(232, 188, 94, 255))
    d.rectangle([14, 6, 17, 9], fill=(246, 204, 108, 255))
    d.rectangle([15, 7, 16, 8], fill=(255, 42, 86, 255))
    # Traveling gold glint on collar clasp
    if frame_idx in (0, 1, 4, 5):
        d.point((15, 6), fill=(255, 250, 228, 255))
    return im


def make_nightwing_mantle():
    sheet = Image.new("RGBA", (32, 32 * 8), (0, 0, 0, 0))
    frames = []
    for i in range(8):
        fr = draw_mantle_frame(i)
        frames.append(fr)
        sheet.paste(fr, (0, i * 32))
    sheet.save(ITEM_TEX / "nightwing_mantle.png")
    (ITEM_TEX / "nightwing_mantle.png.mcmeta").write_text(
        json.dumps({"animation": {"frametime": 3, "interpolate": True}}, indent=2) + "\n",
        encoding="utf-8",
    )
    (ITEM_MOD / "nightwing_mantle.json").write_text(
        json.dumps({
            "parent": "minecraft:item/generated",
            "textures": {"layer0": "solarion:item/nightwing_mantle"},
        }, indent=2) + "\n",
        encoding="utf-8",
    )
    return frames


# -------------------------------------------------------------------------
# 2. 紅翼の扇 (crimson_wing_fan) — 128x128 Atlas + 64x512 FX + 3D Model JSON
# -------------------------------------------------------------------------
def build_fan_textures():
    tex = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    d = ImageDraw.Draw(tex)

    # Quadrant (0,0)-(64,64): Smooth brushed Damascus-obsidian rib texture (ZERO corner dots!)
    for y in range(64):
        for x in range(64):
            wave = math.sin(x * 0.28 + math.sin(y * 0.14) * 2.1) * 0.5 + 0.5
            sheen = 1.0 - abs(y - 31.5) / 36.0
            r = 22 + 24 * wave * sheen
            g = 15 + 16 * wave * sheen
            b = 30 + 26 * wave * sheen
            tex.putpixel((x, y), (clamp(r), clamp(g), clamp(b), 255))
    # Subtle antique gold trim band near edges
    d.rectangle([0, 0, 63, 2], fill=(224, 178, 84, 255))
    d.rectangle([0, 61, 63, 63], fill=(168, 122, 46, 255))

    # Quadrant (64,0)-(128,64): Antique royal brushed gold filigree (hub, rings, tassel cap)
    for y in range(64):
        for x in range(64):
            grain = math.sin(x * 0.35 + y * 0.12) * 14
            hi = math.cos((y - 24) * 0.08) * 18
            tex.putpixel((64 + x, y), (clamp(218 + grain + hi), clamp(172 + grain * 0.8 + hi * 0.8), clamp(72 + hi * 0.5), 255))

    # Quadrant (0,64)-(64,128): Deep crimson-velvet feathered blade with glowing veins & ruby edge
    for y in range(64):
        v = y / 63.0  # 0=outer blade tip, 1=inner rib mount
        for x in range(64):
            u = x / 63.0
            vein = math.exp(-((x - 31.5) ** 2) / 14.0) * 0.55
            barb = 0.5 + 0.5 * math.sin((y + abs(x - 31.5) * 0.9) * 0.95)
            # Outer edge glows crimson-ruby, deepening into velvet burgundy near base
            r = 104 + 132 * (1.0 - v) + 28 * vein + 14 * barb
            g = 8 + 42 * ((1.0 - v) ** 2.2) + 18 * vein
            b = 26 + 44 * ((1.0 - v) ** 1.8) + 12 * vein
            if v < 0.08:
                # Razor crimson-gold outer feather rim
                r, g, b = 252, 198, 122 if u < 0.18 or u > 0.82 else 92
            elif 0.62 < v < 0.68:
                # Gold filigree arc band across the fan membrane
                r, g, b = 232, 186, 86
            tex.putpixel((x, 64 + y), (clamp(r), clamp(g), clamp(b), 255))

    # Quadrant (64,64)-(128,128): Faceted glowing crimson ruby pivot jewel + velvet silk tassel
    for y in range(64):
        for x in range(64):
            dx, dy = (x - 31.5) / 28.0, (y - 31.5) / 28.0
            dist = math.hypot(dx, dy)
            facet = abs(math.sin(math.atan2(dy, dx) * 4.0))
            r = 255 - dist * 95 + facet * 25
            g = 22 + (1.0 - min(1.0, dist)) * 88 + (28 if dx < 0 and dy < 0 else 0)
            b = 58 + (1.0 - min(1.0, dist)) * 54
            tex.putpixel((64 + x, 64 + y), (clamp(r), clamp(g), clamp(b), 255))

    tex.save(ITEM_TEX / "crimson_wing_fan.png")

    # 64x512 animated glowing edge-aura FX strip (8 frames)
    fx = Image.new("RGBA", (64, 64 * 8), (0, 0, 0, 0))
    for f in range(8):
        phase = f * (math.tau / 8.0)
        for y in range(64):
            for x in range(64):
                shimmer = 0.5 + 0.5 * math.sin(phase + y * 0.18 - x * 0.14)
                alpha = clamp((1.0 - y / 63.0) * 165 * (0.45 + 0.55 * shimmer))
                if alpha > 20:
                    fx.putpixel((x, f * 64 + y), (255, clamp(42 + 88 * shimmer), clamp(72 + 54 * shimmer), alpha))
    fx.save(ITEM_TEX / "crimson_wing_fan_fx.png")
    (ITEM_TEX / "crimson_wing_fan_fx.png.mcmeta").write_text(
        json.dumps({"animation": {"frametime": 2, "interpolate": True}}, indent=2) + "\n",
        encoding="utf-8",
    )


def box_all_faces(uv_rect, shade=True):
    u0, v0, u1, v1 = uv_rect
    return {
        f: {"uv": [u0, v0, u1, v1], "texture": "#tex", "shade": shade}
        for f in ("north", "south", "east", "west", "up", "down")
    }


def build_fan_model_json():
    UV_OBS = [0.5, 0.5, 7.5, 7.5]     # Damascus obsidian rib
    UV_GOLD = [8.5, 0.5, 15.5, 7.5]   # Royal brushed gold
    UV_BLADE = [0.5, 8.5, 7.5, 15.5]  # Crimson velvet feathered blade
    UV_RUBY = [8.5, 8.5, 15.5, 15.5]  # Faceted glowing ruby

    elems = []
    # Central pivot hub & ornate gold collar (centered at [8, 4.5, 8])
    elems.append({"from": [7.1, 3.6, 7.2], "to": [8.9, 5.4, 8.8], "faces": box_all_faces(UV_GOLD)})
    # Twin protruding ruby medallions (visible front & back!)
    elems.append({"from": [7.4, 3.9, 6.95], "to": [8.6, 5.1, 9.05], "faces": box_all_faces(UV_RUBY, shade=False)})
    # Lower ornate obsidian grip handle & gold pommel ring
    elems.append({"from": [7.55, 1.4, 7.55], "to": [8.45, 3.7, 8.45], "faces": box_all_faces(UV_OBS)})
    elems.append({"from": [7.35, 1.0, 7.35], "to": [8.65, 1.6, 8.65], "faces": box_all_faces(UV_GOLD)})
    # Hanging gold chain + lush crimson velvet tassel dangling below grip
    elems.append({"from": [7.82, -0.4, 7.82], "to": [8.18, 1.05, 8.18], "faces": box_all_faces(UV_GOLD)})
    elems.append({"from": [7.45, -1.8, 7.45], "to": [8.55, -0.35, 8.55], "faces": box_all_faces(UV_BLADE, shade=False)})
    elems.append({"from": [7.62, -2.5, 7.62], "to": [8.38, -1.7, 8.38], "faces": box_all_faces(UV_RUBY, shade=False)})

    # 7 radiating sculpted fan ribs + stepped crimson velvet feather blades!
    # Fan angles sweep from -54° to +54° around pivot [8, 4.5, 8] along Z-axis
    # Minecraft 1.20.1 allows rotation angles {-45, -22.5, 0, 22.5, 45} per element!
    # We'll craft a crisp 5-rib symmetrical arc at exact legal angles (-45, -22.5, 0, +22.5, +45)
    # PLUS sculpted stepped outer/inner feather tips so the open Gothic wing silhouette is WIDE & unmistakable!
    angles = [-45, -22.5, 0, 22.5, 45]
    for idx, ang in enumerate(angles):
        # Taper rib slightly on outer ends like real avian/bat wings
        length = 10.6 if ang == 0 else (10.1 if abs(ang) == 22.5 else 9.0)
        z_off = (idx - 2) * 0.06  # tiny depth stagger prevents any Z-fighting!
        # Obsidian-gold structural rib spine
        elems.append({
            "from": [7.72, 4.5, 7.72 + z_off],
            "to": [8.28, 4.5 + length, 8.28 + z_off],
            "rotation": {"origin": [8, 4.5, 8], "axis": "z", "angle": ang},
            "faces": box_all_faces(UV_OBS),
        })
        # Gold ferrule band near mid-rib
        elems.append({
            "from": [7.62, 4.5 + length * 0.36, 7.64 + z_off],
            "to": [8.38, 4.5 + length * 0.43, 8.36 + z_off],
            "rotation": {"origin": [8, 4.5, 8], "axis": "z", "angle": ang},
            "faces": box_all_faces(UV_GOLD),
        })
        # Wide sculpted crimson velvet feather membrane blade extending from each rib
        blade_w = 2.65 if ang == 0 else (2.45 if abs(ang) == 22.5 else 2.25)
        elems.append({
            "from": [8.0 - blade_w * 0.5, 4.5 + length * 0.24, 7.86 + z_off],
            "to": [8.0 + blade_w * 0.5, 4.5 + length * 0.96, 8.14 + z_off],
            "rotation": {"origin": [8, 4.5, 8], "axis": "z", "angle": ang},
            "faces": box_all_faces(UV_BLADE, shade=False),
        })
        # Glowing pointed feather-blade tip beyond the spine
        elems.append({
            "from": [7.42, 4.5 + length * 0.92, 7.90 + z_off],
            "to": [8.58, 4.5 + length + 1.35, 8.10 + z_off],
            "rotation": {"origin": [8, 4.5, 8], "axis": "z", "angle": ang},
            "faces": box_all_faces(UV_RUBY, shade=False),
        })
        # Twin upper wing-gold feather edge caps
        elems.append({
            "from": [8.0 - blade_w * 0.52, 4.5 + length * 0.24, 7.80 + z_off],
            "to": [8.0 - blade_w * 0.40, 4.5 + length * 0.88, 8.20 + z_off],
            "rotation": {"origin": [8, 4.5, 8], "axis": "z", "angle": ang},
            "faces": box_all_faces(UV_GOLD),
        })
        elems.append({
            "from": [8.0 + blade_w * 0.40, 4.5 + length * 0.24, 7.80 + z_off],
            "to": [8.0 + blade_w * 0.52, 4.5 + length * 0.88, 8.20 + z_off],
            "rotation": {"origin": [8, 4.5, 8], "axis": "z", "angle": ang},
            "faces": box_all_faces(UV_GOLD),
        })

    model = {
        "textures": {
            "tex": "solarion:item/crimson_wing_fan",
            "particle": "solarion:item/crimson_wing_fan",
        },
        "elements": elems,
        "display": {
            "thirdperson_righthand": {"rotation": [12, 0, -6], "translation": [0, 4.0, 1.0], "scale": [0.92, 0.92, 0.92]},
            "thirdperson_lefthand": {"rotation": [12, 0, 6], "translation": [0, 4.0, 1.0], "scale": [0.92, 0.92, 0.92]},
            "firstperson_righthand": {"rotation": [12, -28, -8], "translation": [1.8, 3.2, -0.8], "scale": [0.76, 0.76, 0.76]},
            "firstperson_lefthand": {"rotation": [12, 28, 8], "translation": [-1.8, 3.2, -0.8], "scale": [0.76, 0.76, 0.76]},
            "gui": {"rotation": [0, 0, -18], "translation": [-1.2, -1.6, 0], "scale": [0.78, 0.78, 0.78]},
            "ground": {"rotation": [90, 0, 0], "translation": [0, 1.5, 0], "scale": [0.68, 0.68, 0.68]},
            "fixed": {"rotation": [0, 0, 0], "translation": [0, -1.5, 0], "scale": [0.85, 0.85, 0.85]},
        },
    }
    (ITEM_MOD / "crimson_wing_fan.json").write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8")
    return model


def rot_z(pt, origin, deg):
    rad = math.radians(deg)
    c, s = math.cos(rad), math.sin(rad)
    dx, dy, dz = pt[0] - origin[0], pt[1] - origin[1], pt[2] - origin[2]
    return (origin[0] + dx * c - dy * s, origin[1] + dx * s + dy * c, origin[2] + dz)


def render_model_view(draw, model, cx, cy, scale, yaw_deg, pitch_deg, roll_deg=0.0):
    yaw, pitch, roll = math.radians(yaw_deg), math.radians(pitch_deg), math.radians(roll_deg)
    cyw, syw = math.cos(yaw), math.sin(yaw)
    cp, sp = math.cos(pitch), math.sin(pitch)
    cr, sr = math.cos(roll), math.sin(roll)
    light = np.array([-0.35, 0.55, 0.75])
    light /= np.linalg.norm(light)
    quads = []

    def proj(v):
        x, y, z = v[0] - 8.0, v[1] - 7.8, v[2] - 8.0
        # Roll -> Yaw -> Pitch
        xr = x * cr - y * sr
        yr = x * sr + y * cr
        x1 = xr * cyw + z * syw
        z1 = -xr * syw + z * cyw
        y2 = yr * cp - z1 * sp
        z2 = yr * sp + z1 * cp
        return (cx + x1 * scale, cy - y2 * scale, z2)

    for el in model["elements"]:
        x0, y0, z0 = el["from"]
        x1, y1, z1 = el["to"]
        verts = [
            (x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0),
            (x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1),
        ]
        if "rotation" in el:
            rot = el["rotation"]
            verts = [rot_z(v, rot["origin"], rot["angle"]) for v in verts]
        # Approximate palette color from UV quadrant
        uv = el["faces"]["north"]["uv"]
        if uv[0] < 8 and uv[1] < 8:
            col, em = (36, 26, 44), False
        elif uv[0] >= 8 and uv[1] < 8:
            col, em = (224, 178, 86), False
        elif uv[0] < 8 and uv[1] >= 8:
            col, em = (168, 20, 48), False
        else:
            col, em = (255, 58, 92), True

        faces = [
            ((0, 1, 2, 3), np.array([0, 0, -1])),
            ((5, 4, 7, 6), np.array([0, 0, 1])),
            ((4, 0, 3, 7), np.array([-1, 0, 0])),
            ((1, 5, 6, 2), np.array([1, 0, 0])),
            ((4, 5, 1, 0), np.array([0, -1, 0])),
            ((3, 2, 6, 7), np.array([0, 1, 0])),
        ]
        for idxs, n in faces:
            if "rotation" in el:
                ang = math.radians(el["rotation"]["angle"])
                nx = n[0] * math.cos(ang) - n[1] * math.sin(ang)
                ny = n[0] * math.sin(ang) + n[1] * math.cos(ang)
                n = np.array([nx, ny, n[2]])
            p = [proj(verts[i]) for i in idxs]
            avg_z = sum(q[2] for q in p) / 4.0
            nx = n[0] * cr - n[1] * sr
            ny = n[0] * sr + n[1] * cr
            x1n = nx * cyw + n[2] * syw
            z1n = -nx * syw + n[2] * cyw
            y2n = ny * cp - z1n * sp
            z2n = ny * sp + z1n * cp
            shade = 1.0 if em else (0.50 + 0.58 * max(0.0, float(np.dot(np.array([x1n, y2n, z2n]), light))))
            c = (clamp(col[0] * shade), clamp(col[1] * shade), clamp(col[2] * shade), 255)
            quads.append((avg_z, [(q[0], q[1]) for q in p], c))

    quads.sort(key=lambda t: t[0])
    for _, pts, c in quads:
        draw.polygon(pts, fill=c, outline=(18, 8, 16, 120))


def make_previews(mantle_frames, fan_model):
    title_f = load_font(22)
    sec_f = load_font(15)
    lbl_f = load_font(12)

    # Preview 1: Nightwing Mantle animated 2D icon
    mw, mh = 1120, 480
    mc = Image.new("RGBA", (mw, mh), (14, 9, 20, 255))
    md = ImageDraw.Draw(mc)
    md.text((28, 18), "夜闇の翼外套 (Nightwing Mantle) — Animated 2D Winged Cloak Preview",
            fill=(255, 218, 166), font=title_f)
    md.text((28, 48), "32x256 (8 frames, frametime=3, interpolate=true)  |  空間属性 / MP35 / CT3.5s / 高速飛翔＋周囲吹き飛ばし＋滑空",
            fill=(196, 178, 208), font=lbl_f)
    md.rounded_rectangle([28, 84, 440, 448], radius=10, fill=(22, 14, 30, 255), outline=(138, 36, 62, 255), width=2)
    mc.alpha_composite(mantle_frames[0].resize((168, 168), Image.Resampling.NEAREST), (48, 148))
    mc.alpha_composite(mantle_frames[4].resize((168, 168), Image.Resampling.NEAREST), (242, 148))
    md.text((132, 336), "Frame 0", fill=(226, 204, 214), font=lbl_f, anchor="mt")
    md.text((326, 336), "Frame 4 (翼揺れ)", fill=(226, 204, 214), font=lbl_f, anchor="mt")
    md.text((234, 386), "レシピ: 豪華な翼×2 + 深紅の宝石×2 + 宝珠×1 + 革×2 + 糸×2", fill=(255, 212, 148), font=lbl_f, anchor="mt")

    md.rounded_rectangle([460, 84, 1092, 448], radius=10, fill=(22, 14, 30, 255), outline=(138, 36, 62, 255), width=2)
    md.text((482, 100), "All 8 Animation Frames (x3.5 Preview)", fill=(255, 204, 216), font=sec_f)
    for i, fr in enumerate(mantle_frames):
        fx = 482 + (i % 4) * 148
        fy = 142 + (i // 4) * 146
        md.rounded_rectangle([fx, fy, fx + 128, fy + 128], radius=6, fill=(32, 22, 42, 255), outline=(88, 32, 48, 255))
        mc.alpha_composite(fr.resize((112, 112), Image.Resampling.NEAREST), (fx + 8, fy + 8))
        md.text((fx + 64, fy + 130), f"F{i}", fill=(224, 204, 216), font=lbl_f, anchor="mt")

    # Preview 2: Crimson Wing Fan 3D angles + 4 contexts
    fw, fh = 1320, 740
    fc = Image.new("RGBA", (fw, fh), (14, 9, 20, 255))
    fd = ImageDraw.Draw(fc)
    fd.text((28, 18), "紅翼の扇 (Crimson Wing Fan) — Bespoke 3D Gothic War-Fan Preview",
            fill=(255, 218, 166), font=title_f)
    fd.text((28, 48), "128x128 滑らかダマスカス黒曜＋アンティーク金＋深紅羽刃  |  混沌 / 威力16(近接) / 右クリック: 紅羽5連＋烈風出血＋後方ステップ",
            fill=(196, 178, 208), font=lbl_f)

    # Top row: Front / Side / Back
    views = [
        ("正面 (Front)", 0, 0, 0, 15.0),
        ("側面 (Side)", 78, 8, 0, 15.0),
        ("背面 (Back)", 180, 0, 0, 15.0),
    ]
    for i, (label, yaw, pitch, roll, sc) in enumerate(views):
        x0 = 28 + i * 424
        fd.rounded_rectangle([x0, 84, x0 + 408, 418], radius=10, fill=(22, 14, 30, 255), outline=(138, 36, 62, 255), width=2)
        render_model_view(fd, fan_model, x0 + 204, 240, sc, yaw, pitch, roll)
        fd.text((x0 + 204, 390), label, fill=(255, 216, 208), font=sec_f, anchor="mt")

    # Bottom row: 4 Context panels
    ctx_views = [
        ("GUI (インベントリ)", 0, 0, -18, 9.2),
        ("一人称視点 (First-Person)", -28, 12, -8, 10.6),
        ("三人称視点 (Third-Person)", 0, 12, -6, 10.2),
        ("地面ドロップ (Ground)", 15, 72, 0, 8.8),
    ]
    for i, (label, yaw, pitch, roll, sc) in enumerate(ctx_views):
        x0 = 28 + i * 318
        fd.rounded_rectangle([x0, 440, x0 + 306, 712], radius=10, fill=(22, 14, 30, 255), outline=(138, 36, 62, 255), width=2)
        render_model_view(fd, fan_model, x0 + 153, 566, sc, yaw, pitch, roll)
        fd.text((x0 + 153, 682), label, fill=(255, 216, 208), font=lbl_f, anchor="mt")

    for p in PREVIEW_DIRS:
        mc.convert("RGB").save(p / "nightwing_mantle_preview.png")
        fc.convert("RGB").save(p / "crimson_wing_fan_preview.png")
    print("Saved nightwing_mantle_preview.png & crimson_wing_fan_preview.png")


if __name__ == "__main__":
    m_frames = make_nightwing_mantle()
    build_fan_textures()
    f_model = build_fan_model_json()
    make_previews(m_frames, f_model)
