import json
import math
import os
from PIL import Image, ImageDraw, ImageFont

ROOT = r"c:\Users\hosshi\Desktop\sub_project\solarion\src\main\resources\assets\solarion"
T_ITM = os.path.join(ROOT, "textures", "item")
M_ITM = os.path.join(ROOT, "models", "item")
ART_DIR = r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc\law_temple_previews"
BLD_DIR = r"c:\Users\hosshi\Desktop\sub_project\solarion\build\law_temple_previews"

for d in (T_ITM, M_ITM, ART_DIR, BLD_DIR):
    os.makedirs(d, exist_ok=True)


def lerp(a, b, t):
    return a + (b - a) * t


def lrgb(c1, c2, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(lerp(c1[i], c2[i], t))) for i in range(3))


def tile(px, x0, y0, size, lo, mid, hi, edge):
    for y in range(size):
        for x in range(size):
            u, v = x / (size - 1), y / (size - 1)
            c = lrgb(lo, mid, 0.52 * u + 0.48 * (1.0 - v))
            ed = min(x, y, size - 1 - x, size - 1 - y)
            if ed <= 1:
                c = lrgb(c, edge, 0.62)
            elif ed <= 3:
                c = lrgb(c, hi if (x < 4 or y < 4) else lo, 0.38)
            px[x0 + x, y0 + y] = c + (255,)


def build_textures():
    # 128x128 smooth beveled materials (NO corner dots)
    mat = Image.new("RGBA", (128, 128), (255, 255, 255, 255))
    px = mat.load()
    tile(px, 0, 0, 32, (168, 178, 206), (236, 240, 248), (255, 255, 255), (108, 122, 156))   # sacred silver-white blade
    tile(px, 32, 0, 32, (186, 178, 162), (240, 236, 224), (255, 253, 244), (132, 126, 118))  # chalk ivory wing plate
    tile(px, 64, 0, 32, (142, 96, 24), (224, 176, 68), (255, 242, 168), (94, 62, 16))        # fine burnished gold
    tile(px, 96, 0, 32, (28, 56, 118), (62, 118, 202), (146, 202, 248), (18, 36, 82))        # celestial azure grip
    for ty in (32, 64, 96):
        for tx in range(0, 128, 32):
            mat.paste(mat.crop((tx, 0, tx + 32, 32)), (tx, ty))
    mat.save(os.path.join(T_ITM, "sword_of_light.png"))

    # 64x512 animated radiant sacred light energy
    fx = Image.new("RGBA", (64, 512), (255, 255, 255, 255))
    for f in range(8):
        phase = (f / 8.0) * 2.0 * math.pi
        pulse = 0.5 + 0.5 * math.sin(phase)
        fr = Image.new("RGBA", (64, 64), (0, 0, 0, 255))
        fpx = fr.load()
        for y in range(64):
            for x in range(64):
                if x < 32:
                    d = math.hypot((x - 15.5) / 15.5, (y % 32 - 15.5) / 15.5)
                    t = min(1.0, max(0.0, (1.0 - d * 0.72) * 0.70 + pulse * 0.30))
                    c = lrgb((244, 198, 78), (255, 254, 232), t)
                else:
                    v = y / 63.0
                    wave = 0.5 + 0.5 * math.sin(v * 10.0 - phase * 2.0)
                    c = lrgb((128, 218, 255), (255, 250, 216), wave * 0.70 + pulse * 0.25)
                fpx[x, y] = c + (255,)
        fx.paste(fr, (0, f * 64))
    fx.save(os.path.join(T_ITM, "sword_of_light_anim.png"))
    with open(os.path.join(T_ITM, "sword_of_light_anim.png.mcmeta"), "w", encoding="utf-8") as fh:
        json.dump({"animation": {"frametime": 2, "interpolate": True}}, fh, indent=2)


def uv(col):
    return [col * 4.0 + 0.25, 0.25, (col + 1) * 4.0 - 0.25, 3.75]


def el(frm, to, tex, uvr, rot=None, glow=0):
    obj = {"from": frm, "to": to, "faces": {k: {"uv": uvr, "texture": tex} for k in ("north", "south", "east", "west", "up", "down")}}
    if rot:
        obj["rotation"] = {"origin": rot[0], "axis": rot[1], "angle": rot[2]}
    if glow:
        obj["forge_data"] = {"block_light": glow, "sky_light": glow}
    return obj


def build_model():
    SV = uv(0); CH = uv(1); GD = uv(2); AZ = uv(3)
    FX_GOLD = [0.3, 0.3, 7.7, 7.7]
    FX_LIGHT = [8.3, 0.3, 15.7, 15.7]

    elements = [
        # Ornate sun-gem pommel
        el([6.5, -13.2, 6.5], [9.5, -10.2, 9.5], "#mat", GD),
        el([7.1, -12.6, 5.9], [8.9, -10.8, 10.1], "#fx", FX_GOLD, glow=13),
        el([5.9, -12.6, 7.1], [10.1, -10.8, 8.9], "#fx", FX_GOLD, glow=13),
        el([7.3, -14.2, 7.3], [8.7, -13.1, 8.7], "#mat", CH),
        # Azure & gold wrapped grip
        el([7.0, -10.2, 7.0], [9.0, 0.2, 9.0], "#mat", AZ),
        el([6.6, -9.8, 6.6], [9.4, -9.0, 9.4], "#mat", GD),
        el([6.75, -6.8, 6.75], [9.25, -6.2, 9.25], "#mat", GD),
        el([6.75, -3.6, 6.75], [9.25, -3.0, 9.25], "#mat", GD),
        el([6.55, -0.5, 6.55], [9.45, 0.3, 9.45], "#mat", GD),
        # Winged alabaster & fine-gold crossguard cradling central Law Crystal
        el([5.6, 0.2, 6.3], [10.4, 3.0, 9.7], "#mat", GD),
        el([6.2, 2.8, 6.5], [9.8, 4.4, 9.5], "#mat", CH),
        el([6.8, 0.4, 5.8], [9.2, 2.8, 10.2], "#fx", FX_LIGHT, rot=([8.0, 1.6, 8.0], "z", 45.0), glow=14),
        # Swept twin chalk-and-gold angel wing arms
        el([1.8, 0.8, 6.9], [6.0, 2.7, 9.1], "#mat", CH, rot=([6.0, 1.7, 8.0], "z", -22.5)),
        el([10.0, 0.8, 6.9], [14.2, 2.7, 9.1], "#mat", CH, rot=([10.0, 1.7, 8.0], "z", 22.5)),
        el([0.2, 2.4, 7.2], [3.6, 4.1, 8.8], "#mat", GD, rot=([3.6, 3.2, 8.0], "z", -22.5)),
        el([12.4, 2.4, 7.2], [15.8, 4.1, 8.8], "#mat", GD, rot=([12.4, 3.2, 8.0], "z", 22.5)),
        # Flanking feather flare tips
        el([-0.4, 3.4, 7.5], [2.2, 5.4, 8.5], "#fx", FX_GOLD, glow=12),
        el([13.8, 3.4, 7.5], [16.4, 5.4, 8.5], "#fx", FX_GOLD, glow=12),
        # Central tall sacred steel blade with blazing animated light channel
        el([6.4, 3.8, 7.15], [9.6, 25.0, 8.85], "#mat", SV),
        el([7.25, 4.4, 6.92], [8.75, 24.4, 9.08], "#fx", FX_LIGHT, glow=14),
        el([5.4, 4.6, 7.45], [6.45, 23.6, 8.55], "#mat", CH),
        el([9.55, 4.6, 7.45], [10.6, 23.6, 8.55], "#mat", CH),
        el([4.95, 5.2, 7.68], [5.48, 22.6, 8.32], "#fx", FX_GOLD, glow=13),
        el([10.52, 5.2, 7.68], [11.05, 22.6, 8.32], "#fx", FX_GOLD, glow=13),
        # Fine gold fuller collar bands
        el([5.7, 3.8, 6.85], [10.3, 4.6, 9.15], "#mat", GD),
        el([6.1, 11.2, 6.9], [9.9, 11.8, 9.1], "#mat", GD),
        el([6.3, 18.0, 6.95], [9.7, 18.5, 9.05], "#mat", GD),
        # Multi-stepped sharp sacred spear-point tip
        el([6.1, 24.4, 7.3], [9.9, 26.8, 8.7], "#mat", SV),
        el([6.75, 26.6, 7.42], [9.25, 29.0, 8.58], "#mat", SV),
        el([7.3, 28.8, 7.56], [8.7, 31.2, 8.44], "#fx", FX_LIGHT, glow=15),
        el([7.65, 30.8, 7.68], [8.35, 32.0, 8.32], "#fx", FX_LIGHT, glow=15),
    ]

    # Exact upright orientation proven by dark_knight_sword.json / demon_heart_greatsword.json
    model = {
        "parent": "minecraft:block/block",
        "textures": {
            "mat": "solarion:item/sword_of_light",
            "fx": "solarion:item/sword_of_light_anim",
            "particle": "#mat"
        },
        "display": {
            "gui": {"rotation": [10, -18, -42], "translation": [-0.4, -0.4, 0], "scale": [0.34, 0.34, 0.34]},
            "ground": {"rotation": [0, 0, 10], "translation": [0, 6.8, 0], "scale": [0.40, 0.40, 0.40]},
            "fixed": {"rotation": [0, 180, 0], "translation": [0, -1.4, 0], "scale": [0.42, 0.42, 0.42]},
            "firstperson_righthand": {"rotation": [-4, -98, 3], "translation": [2.0, 3.0, -4.4], "scale": [0.56, 0.56, 0.56]},
            "firstperson_lefthand": {"rotation": [-4, -98, 3], "translation": [2.0, 3.0, -4.4], "scale": [0.56, 0.56, 0.56]},
            "thirdperson_righthand": {"rotation": [0, -90, 0], "translation": [0, 10.0, 1.0], "scale": [0.88, 0.88, 0.88]},
            "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 10.0, 1.0], "scale": [0.88, 0.88, 0.88]}
        },
        "elements": elements
    }
    with open(os.path.join(M_ITM, "sword_of_light.json"), "w", encoding="utf-8") as fh:
        json.dump(model, fh, indent=2)
    return model


def r3(p, rx, ry, rz):
    x, y, z = p
    c, s = math.cos(ry), math.sin(ry); x, z = x * c + z * s, -x * s + z * c
    c, s = math.cos(rx), math.sin(rx); y, z = y * c - z * s, y * s + z * c
    c, s = math.cos(rz), math.sin(rz); x, y = x * c - y * s, x * s + y * c
    return (x, y, z)


def render(model, size, rot, scale=5.2, off=(0, 0)):
    w, h = size
    panel = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(panel, "RGBA")
    rx, ry, rz = [math.radians(a) for a in rot]
    quads = []
    for m_el in model["elements"]:
        x0, y0, z0 = m_el["from"]; x1, y1, z1 = m_el["to"]
        vs = {
            "000": (x0, y0, z0), "100": (x1, y0, z0), "110": (x1, y1, z0), "010": (x0, y1, z0),
            "001": (x0, y0, z1), "101": (x1, y0, z1), "111": (x1, y1, z1), "011": (x0, y1, z1),
        }
        ri = m_el.get("rotation")
        for k in list(vs.keys()):
            vx, vy, vz = vs[k]
            if ri:
                ox, oy, oz = ri["origin"]
                rv = r3((vx - ox, vy - oy, vz - oz),
                        math.radians(ri["angle"]) if ri["axis"] == "x" else 0,
                        math.radians(ri["angle"]) if ri["axis"] == "y" else 0,
                        math.radians(ri["angle"]) if ri["axis"] == "z" else 0)
                vx, vy, vz = rv[0] + ox, rv[1] + oy, rv[2] + oz
            vs[k] = r3((vx - 8.0, vy - 9.0, vz - 8.0), rx, ry, rz)
        uv0 = m_el["faces"]["north"]["uv"][0]
        glow = m_el.get("forge_data", {}).get("block_light", 0)
        if m_el["faces"]["north"]["texture"] == "#fx":
            base = (255, 240, 172) if uv0 < 4 else (218, 246, 255)
        elif uv0 < 4:
            base = (224, 232, 244)
        elif uv0 < 8:
            base = (242, 238, 226)
        elif uv0 < 12:
            base = (224, 178, 72)
        else:
            base = (58, 114, 198)
        for ks in [("000","010","110","100"),("101","111","011","001"),
                   ("001","011","010","000"),("100","110","111","101"),
                   ("010","011","111","110"),("001","000","100","101")]:
            ps = [vs[k] for k in ks]
            ax, ay, az = ps[1][0]-ps[0][0], ps[1][1]-ps[0][1], ps[1][2]-ps[0][2]
            bx, by, bz = ps[2][0]-ps[0][0], ps[2][1]-ps[0][1], ps[2][2]-ps[0][2]
            nx, ny, nz = ay*bz-az*by, az*bx-ax*bz, ax*by-ay*bx
            nl = max(1e-6, math.sqrt(nx*nx+ny*ny+nz*nz))
            ld = max(0.0, (nx/nl)*(-0.42)+(ny/nl)*0.72+(nz/nl)*(-0.55))
            sh = 1.0 if glow else (0.50 + 0.54 * ld)
            col = tuple(min(255, int(c * sh)) for c in base)
            quads.append((sum(p[2] for p in ps)*0.25, ps, col, glow))
    quads.sort(key=lambda q: q[0], reverse=True)
    for _, ps, col, gl in quads:
        pts = [(w*0.5 + off[0] + p[0]*scale/(1+p[2]*0.01), h*0.5 + off[1] - p[1]*scale/(1+p[2]*0.01)) for p in ps]
        d.polygon(pts, fill=col + (255,), outline=((255, 252, 224, 255) if gl else tuple(max(0, int(c*0.62)) for c in col) + (255,)))
    return panel


def build_preview(model):
    W, H = 1280, 740
    canvas = Image.new("RGBA", (W, H), (22, 26, 40, 255))
    d = ImageDraw.Draw(canvas, "RGBA")
    try:
        fl = ImageFont.truetype(r"C:\Windows\Fonts\meiryo.ttc", 22)
        fm = ImageFont.truetype(r"C:\Windows\Fonts\meiryo.ttc", 14)
        fs = ImageFont.truetype(r"C:\Windows\Fonts\meiryo.ttc", 12)
    except OSError:
        fl = fm = fs = ImageFont.load_default()

    d.rectangle([0, 0, W, 56], fill=(32, 38, 58, 255))
    d.line([(0, 56), (W, 56)], fill=(255, 232, 146, 220), width=2)
    d.text((20, 14), "光の剣 (Sword of Light) — 3Dモデル 多角度 & 表示コンテキスト プレビュー", fill=(250, 248, 240, 255), font=fl)

    def card(x, y, cw, ch, label, bg=(28, 34, 52, 255)):
        d.rounded_rectangle([x, y, x + cw, y + ch], radius=8, fill=bg, outline=(218, 184, 102, 200), width=2)
        d.text((x + 12, y + 8), label, fill=(255, 238, 178, 255), font=fm)

    # Top row: Front / Side / Back / Hero 3/4
    for i, (lbl, rot) in enumerate([
        ("正面 (Front)", (0, 0, 0)),
        ("側面 (Side)", (0, 90, 0)),
        ("背面 (Back)", (0, 180, 0)),
        ("3/4視点 (Hero)", (10, -28, -14)),
    ]):
        cx = 20 + i * 314
        card(cx, 76, 300, 326, lbl)
        canvas.alpha_composite(render(model, (292, 290), rot, scale=5.7, off=(0, 6)), (cx + 4, 106))

    # Bottom row: GUI / First-Person (vertical blade!) / Third-Person / Ground
    for i, (lbl, rot, sc, off, bg) in enumerate([
        ("インベントリ (GUI)", (10, -18, -42), 1.65, (0, 0), (42, 46, 62, 255)),
        ("一人称視点 (縦長刀身)", (-4, -84, 6), 4.6, (28, 18), (34, 48, 72, 255)),
        ("三人称視点", (0, -78, 0), 4.4, (0, 8), (30, 40, 60, 255)),
        ("地面ドロップ", (0, 24, 12), 4.1, (0, 10), (36, 38, 56, 255)),
    ]):
        cx = 20 + i * 314
        card(cx, 422, 300, 298, lbl, bg=bg)
        if lbl.startswith("インベントリ"):
            d.rectangle([cx + 102, 514, cx + 198, 610], fill=(139, 139, 139, 255), outline=(55, 55, 55, 255), width=2)
            canvas.alpha_composite(render(model, (96, 96), rot, scale=sc, off=off), (cx + 102, 514))
        else:
            canvas.alpha_composite(render(model, (292, 260), rot, scale=sc, off=off), (cx + 4, 452))
        if "一人称" in lbl:
            d.text((cx + 14, 694), "※ 既存の黒騎士の剣・地獄の豪剣と同じ縦基準", fill=(182, 228, 255, 255), font=fs)

    for out_d in (ART_DIR, BLD_DIR):
        canvas.save(os.path.join(out_d, "law_temple_sword_of_light_preview.png"))
    print("Saved law_temple_sword_of_light_preview.png")


if __name__ == "__main__":
    build_textures()
    m = build_model()
    build_preview(m)
