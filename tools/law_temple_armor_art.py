import json
import math
import os
from PIL import Image, ImageDraw, ImageFont

ROOT = r"c:\Users\hosshi\Desktop\sub_project\solarion\src\main\resources\assets\solarion"
T_ARM = os.path.join(ROOT, "textures", "models", "armor")
M_ARM = os.path.join(ROOT, "models", "armor")
T_ITM = os.path.join(ROOT, "textures", "item")
M_ITM = os.path.join(ROOT, "models", "item")
ART_DIR = r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc\law_temple_previews"
BLD_DIR = r"c:\Users\hosshi\Desktop\sub_project\solarion\build\law_temple_previews"

for d in (T_ARM, M_ARM, T_ITM, M_ITM, ART_DIR, BLD_DIR):
    os.makedirs(d, exist_ok=True)

IVORY_HI = (252, 250, 244)
IVORY = (234, 229, 218)
MARBLE_SH = (146, 154, 180)
MARBLE_DK = (96, 106, 134)
GOLD_HI = (255, 238, 158)
GOLD = (218, 168, 56)
GOLD_DK = (138, 92, 20)
AZURE_HI = (176, 230, 255)
AZURE = (58, 134, 218)
AZURE_DK = (28, 62, 128)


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


def add_halo_ring(target, cy, cz, radius, segs=10, thick=0.9):
    for i in range(segs):
        a0 = (i / segs) * 2.0 * math.pi
        a1 = ((i + 1) / segs) * 2.0 * math.pi
        am = (a0 + a1) * 0.5
        seg_len = max(1.5, 2.0 * radius * math.sin(math.pi / segs) + 0.45)
        mx = math.cos(am) * radius
        my = cy + math.sin(am) * radius
        target.append({
            "origin": [round(mx - seg_len * 0.5, 3), round(my - thick * 0.5, 3), round(cz - thick * 0.5, 3)],
            "size": [round(seg_len, 3), round(thick, 3), round(thick, 3)],
            "uv": [40, 0], "tone": "halo", "glow": True,
            "rotation": ([round(mx, 3), round(my, 3), round(cz, 3)], "z", round(math.degrees(am) + 90, 2))
        })


def build_armor_textures_and_geo():
    S = 256
    base = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    glow = Image.new("RGBA", (S, S), (0, 0, 0, 0))

    def chalk_plate(x, y, rw, rh, fn):
        e = min(x, y, rw - 1 - x, rh - 1 - y)
        if e == 0 and (x + y) % 3 == 0:
            return GOLD + (255,)
        t = (x + y) / max(1.0, rw + rh - 2)
        c = lrgb(IVORY_HI, MARBLE_SH, t * 0.42)
        if fn == "front" and abs(x - rw * 0.5) < 0.7:
            c = GOLD_HI
        return c + (255,)

    def cape_fn(x, y, rw, rh, fn):
        if fn == "back":
            if x in (0, rw - 1) or y >= rh - 2:
                return GOLD + (255,)
            if abs(x - rw * 0.5) < 1.1 and 4 <= y <= 12:
                return AZURE_HI + (255,)
            return lrgb(IVORY_HI, MARBLE_SH, y / max(1.0, rh - 1) * 0.45) + (255,)
        return lrgb(AZURE, AZURE_DK, y / max(1.0, rh - 1)) + (255,)

    def gold_fn(x, y, rw, rh, fn):
        return lrgb(GOLD_HI, GOLD_DK, (x + y) / max(1.0, rw + rh - 2) * 0.70) + (255,)

    paint_box(base, 0, 0, 9, 2, 9, gold_fn)
    paint_box(glow, 0, 0, 9, 2, 9, lambda *a: GOLD_HI + (210,))
    paint_box(base, 40, 0, 4, 1, 1, gold_fn)
    paint_box(glow, 40, 0, 4, 1, 1, lambda *a: GOLD_HI + (245,))
    # Dedicated UV slots for crown spires (3x5x1) and waist tassets (4x6x1) so zero transparent UVs occur in-game!
    paint_box(base, 64, 0, 3, 5, 1, gold_fn)
    paint_box(glow, 64, 0, 3, 5, 1, lambda *a: GOLD_HI + (235,))
    paint_box(base, 88, 0, 4, 6, 1, chalk_plate)
    paint_box(base, 0, 32, 9, 12, 5, chalk_plate)
    paint_box(base, 40, 32, 8, 7, 1, chalk_plate)
    paint_box(glow, 40, 32, 8, 7, 1, lambda x, y, rw, rh, fn: (AZURE_HI + (255,)) if (abs(x - 3.5) + abs(y - 3) < 2.2) else (0, 0, 0, 0))
    paint_box(base, 0, 64, 9, 18, 1, cape_fn)
    paint_box(glow, 0, 64, 9, 18, 1, lambda x, y, rw, rh, fn: (AZURE_HI + (190,)) if (fn == "back" and abs(x - rw * 0.5) < 1.1 and 4 <= y <= 12) else (0, 0, 0, 0))
    paint_box(base, 40, 64, 6, 4, 6, chalk_plate)
    paint_box(base, 72, 64, 5, 9, 5, chalk_plate)
    paint_box(base, 108, 64, 5, 5, 6, chalk_plate)
    paint_box(base, 140, 64, 1, 4, 3, lambda x, y, rw, rh, fn: lrgb(AZURE_HI, IVORY_HI, y / max(1.0, rh - 1)) + (255,))
    paint_box(glow, 140, 64, 1, 4, 3, lambda *a: AZURE_HI + (220,))

    base.save(os.path.join(T_ARM, "chalk_armor_3d.png"))
    glow.save(os.path.join(T_ARM, "chalk_armor_3d_glow.png"))

    l1 = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    paint_box(l1, 0, 0, 8, 8, 8, chalk_plate)
    paint_box(l1, 16, 16, 8, 12, 4, chalk_plate)
    paint_box(l1, 40, 16, 4, 12, 4, chalk_plate)
    paint_box(l1, 0, 16, 4, 12, 4, chalk_plate)
    l1.save(os.path.join(T_ARM, "chalk_armor_layer_1.png"))

    l2 = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    paint_box(l2, 16, 16, 8, 12, 4, chalk_plate)
    paint_box(l2, 0, 16, 4, 12, 4, chalk_plate)
    l2.save(os.path.join(T_ARM, "chalk_armor_layer_2.png"))

    def bx(org, sz, uv, tone, gl=False, rot=None):
        return {"origin": org, "size": sz, "uv": uv, "tone": tone, "glow": gl, "rotation": rot}

    head_boxes = [
        bx([-4.5, -8.8, -4.5], [9, 1.8, 9], [0, 0], "gold", True),             # open golden diadem
        bx([-1.1, -13.0, -4.8], [2.2, 4.8, 1], [64, 0], "gold", True),         # central crown spire
        bx([-3.6, -11.4, -4.6], [1.4, 3.0, 1], [64, 0], "gold", True),         # left spire
        bx([2.2, -11.4, -4.6], [1.4, 3.0, 1], [64, 0], "gold", True),          # right spire
        # Swept miniature winged temple accents
        bx([-5.4, -10.8, -1.5], [1, 2.2, 4.5], [140, 64], "wing", True, rot=([-4.9, -9.8, -1.0], "x", 22)),
        bx([-5.4, -9.2, -0.8], [1, 1.8, 3.4], [140, 64], "wing", True, rot=([-4.9, -8.5, -0.5], "x", 12)),
        bx([4.4, -10.8, -1.5], [1, 2.2, 4.5], [140, 64], "wing", True, rot=([4.9, -9.8, -1.0], "x", 22)),
        bx([4.4, -9.2, -0.8], [1, 1.8, 3.4], [140, 64], "wing", True, rot=([4.9, -8.5, -0.5], "x", 12)),
    ]
    # Slender OPEN hollow floating halo ring behind head (never a solid square slab!)
    add_halo_ring(head_boxes, -7.8, 3.2, 5.6, segs=10, thick=0.85)

    geo = {
        "texture_size": [256, 256],
        "parts": [
            {"name": "head", "pivot": [0, 0, 0], "boxes": head_boxes},
            {"name": "body", "pivot": [0, 0, 0], "boxes": [
                bx([-4.5, -0.3, -2.5], [9, 12, 5], [0, 32], "chalk"),
                bx([-4.0, 0.4, -3.2], [8, 7, 1], [40, 32], "gold_plate", True),
                bx([-4.5, 0.5, 2.7], [9, 18, 1], [0, 64], "cape", True),
                bx([-5.0, 8.2, -3.0], [10, 2.2, 6], [0, 0], "gold"),
                # Sculpted ceremonial waist tassets
                bx([-4.8, 10.2, -3.1], [3.6, 5.2, 1], [88, 0], "chalk"),
                bx([1.2, 10.2, -3.1], [3.6, 5.2, 1], [88, 0], "chalk"),
            ]},
            {"name": "right_arm", "pivot": [-5, 2, 0], "boxes": [
                bx([-4.0, -2.8, -3.0], [6, 4.5, 6], [40, 64], "chalk"),
                bx([-5.0, -5.0, -1.2], [1, 3.6, 3.2], [140, 64], "wing", True, rot=([-4.5, -3.0, 0], "z", -22)),
                bx([-3.3, 1.5, -2.3], [4.5, 8.5, 4.6], [72, 64], "chalk"),
            ]},
            {"name": "left_arm", "pivot": [5, 2, 0], "boxes": [
                bx([-2.0, -2.8, -3.0], [6, 4.5, 6], [40, 64], "chalk"),
                bx([4.0, -5.0, -1.2], [1, 3.6, 3.2], [140, 64], "wing", True, rot=([4.5, -3.0, 0], "z", 22)),
                bx([-1.2, 1.5, -2.3], [4.5, 8.5, 4.6], [72, 64], "chalk"),
            ]},
            {"name": "right_leg", "pivot": [-1.9, 12, 0], "boxes": [
                bx([-2.5, -0.2, -2.5], [5, 9, 5], [72, 64], "chalk"),
                bx([-2.7, 7.2, -3.4], [5.4, 4.8, 6.6], [108, 64], "chalk"),
                bx([-3.4, 6.0, 0.2], [1, 2.2, 4.0], [140, 64], "wing", True, rot=([-2.9, 7.0, 0.5], "x", 22)),
            ]},
            {"name": "left_leg", "pivot": [1.9, 12, 0], "boxes": [
                bx([-2.5, -0.2, -2.5], [5, 9, 5], [72, 64], "chalk"),
                bx([-2.7, 7.2, -3.4], [5.4, 4.8, 6.6], [108, 64], "chalk"),
                bx([2.4, 6.0, 0.2], [1, 2.2, 4.0], [140, 64], "wing", True, rot=([2.9, 7.0, 0.5], "x", 22)),
            ]},
        ]
    }
    with open(os.path.join(M_ARM, "chalk_armor_3d.geo.json"), "w", encoding="utf-8") as fh:
        json.dump(geo, fh, indent=2)
    return geo


def r3(p, ry, rx=0.08):
    x, y, z = p
    c, s = math.cos(ry), math.sin(ry); x, z = x * c + z * s, -x * s + z * c
    c, s = math.cos(rx), math.sin(rx); y, z = y * c - z * s, y * s + z * c
    return (x, y, z)


def r_axis(p, ax, ang):
    x, y, z = p; c, s = math.cos(ang), math.sin(ang)
    if ax == "x": return (x, y * c - z * s, y * s + z * c)
    if ax == "y": return (x * c + z * s, y, -x * s + z * c)
    return (x * c - y * s, x * s + y * c, z)


def sample_face(img, glow_img, uv, w, h, d, fname):
    u, v = int(uv[0]), int(uv[1])
    w, h, d = max(1, int(round(w))), max(1, int(round(h))), max(1, int(round(d)))
    rx, ry, rw, rh = {
        "top": (u + d, v, w, d), "bot": (u + d + w, v, w, d),
        "right": (u, v + d, d, h), "front": (u + d, v + d, w, h),
        "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h),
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
    if n == 0: return (234, 229, 218), False
    base = (rs // n, gs // n, bs // n)
    if ga > 80 * n:
        base = lrgb(base, (gr // max(1, ga), gg // max(1, ga), gb // max(1, ga)), min(0.75, ga / (255.0 * n)))
        return base, True
    return base, False


def render_armor(geo, tex_img, glow_img, size, yaw_deg, scale_px=7.8):
    w, h = size
    panel = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(panel, "RGBA")
    ry = math.radians(yaw_deg)
    quads = []

    def push_raw(mn, mx, base, gl=False):
        x0, y0, z0 = mn; x1, y1, z1 = mx
        vs = {
            "000": r3((x0,y0,z0),ry), "100": r3((x1,y0,z0),ry), "110": r3((x1,y1,z0),ry), "010": r3((x0,y1,z0),ry),
            "001": r3((x0,y0,z1),ry), "101": r3((x1,y0,z1),ry), "111": r3((x1,y1,z1),ry), "011": r3((x0,y1,z1),ry),
        }
        for ks in [("000","010","110","100"),("101","111","011","001"),
                   ("001","011","010","000"),("100","110","111","101"),
                   ("010","011","111","110"),("001","000","100","101")]:
            ps = [vs[k] for k in ks]
            quads.append((sum(p[2] for p in ps)*0.25, ps, base, gl))

    push_raw((-4, -8, -4), (4, 0, 4), (92, 102, 126))   # dark mannequin head
    push_raw((-4, 0, -2), (4, 12, 2), (76, 84, 106))    # dark mannequin torso

    for part in geo["parts"]:
        px, py, pz = part["pivot"]
        for bx in part["boxes"]:
            ox, oy, oz = bx["origin"]; sx, sy, sz = bx["size"]
            x0, y0, z0 = ox + px, oy + py, oz + pz
            x1, y1, z1 = x0 + sx, y0 + sy, z0 + sz
            vs = {
                "000": (x0,y0,z0), "100": (x1,y0,z0), "110": (x1,y1,z0), "010": (x0,y1,z0),
                "001": (x0,y0,z1), "101": (x1,y0,z1), "111": (x1,y1,z1), "011": (x0,y1,z1),
            }
            ri = bx.get("rotation")
            for k in list(vs.keys()):
                vx, vy, vz = vs[k]
                if ri:
                    rx0, ry0, rz0 = ri[0][0] + px, ri[0][1] + py, ri[0][2] + pz
                    rv = r_axis((vx - rx0, vy - ry0, vz - rz0), ri[1], math.radians(ri[2]))
                    vx, vy, vz = rv[0] + rx0, rv[1] + ry0, rv[2] + rz0
                vs[k] = r3((vx, vy, vz), ry)
            for fname, ks in [
                ("front", ("000","010","110","100")), ("back", ("101","111","011","001")),
                ("right", ("001","011","010","000")), ("left", ("100","110","111","101")),
                ("bot", ("010","011","111","110")), ("top", ("001","000","100","101")),
            ]:
                ps = [vs[k] for k in ks]
                ax, ay, az = ps[1][0]-ps[0][0], ps[1][1]-ps[0][1], ps[1][2]-ps[0][2]
                cx_, cy_, cz_ = ps[2][0]-ps[0][0], ps[2][1]-ps[0][1], ps[2][2]-ps[0][2]
                nx, ny, nz = ay*cz_-az*cy_, az*cx_-ax*cz_, ax*cy_-ay*cx_
                nl = max(1e-6, math.sqrt(nx*nx+ny*ny+nz*nz))
                ld = max(0.0, (nx/nl)*(-0.35)+(ny/nl)*(-0.55)+(nz/nl)*(-0.55))
                col, is_gl = sample_face(tex_img, glow_img, bx["uv"], sx, sy, sz, fname)
                sh = 1.0 if (is_gl or bx["glow"]) else (0.76 + 0.26 * ld)
                col = tuple(min(255, int(c * sh)) for c in col)
                quads.append((sum(p[2] for p in ps)*0.25, ps, col, is_gl or bx["glow"]))
    quads.sort(key=lambda q: q[0], reverse=True)
    for _, ps, col, gl in quads:
        pts = [(w*0.5 + p[0]*scale_px/(1+p[2]*0.008), h*0.30 + p[1]*scale_px/(1+p[2]*0.008)) for p in ps]
        d.polygon(pts, fill=col + (255,), outline=((255, 240, 182, 200) if gl else tuple(max(0, int(c*0.62)) for c in col) + (255,)))
    return panel


def main():
    geo = build_armor_textures_and_geo()
    t_im = Image.open(os.path.join(T_ARM, "chalk_armor_3d.png")).convert("RGBA")
    g_im = Image.open(os.path.join(T_ARM, "chalk_armor_3d_glow.png")).convert("RGBA")

    W, H = 1220, 620
    canvas = Image.new("RGBA", (W, H), (20, 24, 38, 255))
    d = ImageDraw.Draw(canvas, "RGBA")
    try:
        fl = ImageFont.truetype(r"C:\Windows\Fonts\meiryo.ttc", 22)
        fm = ImageFont.truetype(r"C:\Windows\Fonts\meiryo.ttc", 15)
    except OSError:
        fl = fm = ImageFont.load_default()

    d.rectangle([0, 0, W, 56], fill=(32, 38, 60, 255))
    d.line([(0, 56), (W, 56)], fill=GOLD_HI + (220,), width=2)
    d.text((20, 14), "白亜の防具 (Chalk Armor) — 開放冠＆中空背面光輪・翼肩鎧・白亜胸甲・UV参照プレビュー", fill=IVORY_HI + (255,), font=fl)

    def card(x, y, cw, ch, title):
        d.rounded_rectangle([x, y, x + cw, y + ch], radius=8, fill=(26, 32, 50, 255), outline=GOLD + (200,), width=2)
        d.text((x + 14, y + 10), title, fill=GOLD_HI + (255,), font=fm)

    card(20, 76, 860, 520, "装備時 3Dモデル（正面 / 側面 / 背面）")
    for i, (lbl, yaw) in enumerate([("正面 (Front)", 0), ("側面 (Side)", 90), ("背面 (Back)", 180)]):
        vx = 40 + i * 276
        r = render_armor(geo, t_im, g_im, (268, 430), yaw, scale_px=8.0)
        canvas.alpha_composite(r, (vx, 120))
        d.text((vx + 98, 558), lbl, fill=IVORY + (255,), font=fm)

    card(898, 76, 302, 520, "各部位 2Dアイコン（32×32）")
    for i, (name, lbl) in enumerate([
        ("chalk_helmet", "白亜の冠"),
        ("chalk_chestplate", "白亜の胸甲"),
        ("chalk_leggings", "白亜の脚甲"),
        ("chalk_boots", "白亜の具足"),
    ]):
        iy = 128 + i * 112
        d.rectangle([922, iy, 1006, iy + 84], fill=(42, 48, 72, 255), outline=GOLD + (200,), width=2)
        im = Image.open(os.path.join(T_ITM, f"{name}.png")).convert("RGBA")
        canvas.alpha_composite(im.resize((72, 72), Image.NEAREST), (928, iy + 6))
        d.text((1026, iy + 28), lbl, fill=IVORY_HI + (255,), font=fm)

    for out_d in (ART_DIR, BLD_DIR):
        canvas.save(os.path.join(out_d, "law_temple_chalk_armor_preview.png"))
    print("Saved refined law_temple_chalk_armor_preview.png")


if __name__ == "__main__":
    main()
