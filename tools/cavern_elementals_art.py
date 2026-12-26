"""Generate bespoke 256x256 textures + emissive glow maps for all 4 redesigned
Magic Stone Cave elementals (Nature, Space, Order, Chaos) AND a 3D turntable preview
sheet (Front / Side / Back) matching CavernClient.ElementalModel exact box geometry.
Run from Solarion root: python tools/cavern_elementals_art.py
"""
from __future__ import annotations

import math
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
ENT_TEX = ROOT / "src/main/resources/assets/solarion/textures/entity"
PREVIEW_DIRS = [
    ROOT / "build/previews",
    Path(r"C:/Users/hosshi/.gemini/antigravity/brain/9d24963a-da7b-4077-93d2-353cf25f61cc/previews"),
]

for p in (ENT_TEX, *PREVIEW_DIRS):
    p.mkdir(parents=True, exist_ok=True)


def clamp(v, lo=0, hi=255):
    return max(lo, min(hi, int(round(v))))


def paint_box(img: Image.Image, u: int, v: int, w: int, h: int, d: int, painter):
    px = img.load()
    faces = [
        ("top", u + d, v, w, d),
        ("bottom", u + d + w, v, w, d),
        ("right", u, v + d, d, h),
        ("front", u + d, v + d, w, h),
        ("left", u + d + w, v + d, d, h),
        ("back", u + d + w + d, v + d, w, h),
    ]
    for name, fx, fy, fw, fh in faces:
        for ly in range(fh):
            for lx in range(fw):
                c = painter(name, lx, ly, fw, fh)
                if c is not None:
                    px[fx + lx, fy + ly] = c


def make_material(base, hi, dark, trim=None, veined=False):
    def fn(face, x, y, w, h):
        grain = ((x * 17 + y * 31) % 9) - 4
        lit = 1.0 - (y / max(1, h - 1)) * 0.24
        if face == "top":
            r, g, b = hi
        elif face == "bottom":
            r, g, b = dark
        else:
            r = base[0] * lit + grain * 1.4
            g = base[1] * lit + grain * 1.3
            b = base[2] * lit + grain * 1.5
        if veined and face in ("front", "back", "left", "right") and ((x + y) % 5 == 0):
            r = r * 0.65 + hi[0] * 0.35
            g = g * 0.65 + hi[1] * 0.35
            b = b * 0.65 + hi[2] * 0.35
        if trim and face in ("front", "back", "left", "right") and (y == 0 or y == h - 1):
            return (*trim, 255)
        return (clamp(r), clamp(g), clamp(b), 255)
    return fn


def make_glow_solid(rgb, alpha=235):
    return lambda f, x, y, w, h: (*rgb, alpha)


def build_elemental_texture(name: str, cfg: dict):
    tex = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    glow = Image.new("RGBA", (256, 256), (0, 0, 0, 0))

    mat_primary = make_material(cfg["p_base"], cfg["p_hi"], cfg["p_dark"], cfg["trim"], veined=True)
    mat_sec = make_material(cfg["s_base"], cfg["s_hi"], cfg["s_dark"], cfg["trim"])
    mat_accent = make_material(cfg["a_base"], cfg["a_hi"], cfg["a_dark"])
    mat_core = make_glow_solid(cfg["core"], 255)
    mat_eye = make_glow_solid(cfg["eye"], 255)

    # Row 0 (y=0..48): Torso(8,10,6)@(0,0), Mantle/Shoulders(11,5,7)@(36,0), Tail(5,7,4)@(80,0), Core(4,4,4)@(112,0)
    paint_box(tex, 0, 0, 8, 10, 6, mat_primary)
    paint_box(tex, 36, 0, 11, 5, 7, mat_sec)
    paint_box(tex, 80, 0, 5, 7, 4, mat_sec)
    paint_box(tex, 112, 0, 4, 4, 4, mat_core)
    paint_box(glow, 112, 0, 4, 4, 4, mat_core)

    # Row 1 (y=48..96): Head(8,7,7)@(0,48), Mask/Visor(7,3,1)@(36,48), Crown/Horns(2,7,2)@(64,48), Frill(10,3,2)@(84,48)
    def head_paint(face, x, y, w, h):
        c = mat_primary(face, x, y, w, h)
        if face == "front" and y == 3 and x in (1, 2, 5, 6):
            return (*cfg["eye"], 255)
        return c
    paint_box(tex, 0, 48, 8, 7, 7, head_paint)
    paint_box(glow, 0, 48, 8, 7, 7, lambda f, x, y, w, h: (*cfg["eye"], 255) if (f == "front" and y == 3 and x in (1, 2, 5, 6)) else None)
    paint_box(tex, 36, 48, 7, 3, 1, mat_accent)
    paint_box(tex, 64, 48, 2, 7, 2, mat_accent)
    paint_box(glow, 64, 48, 2, 7, 2, lambda f, x, y, w, h: (*cfg["core"], 175) if y <= 1 else None)
    paint_box(tex, 84, 48, 10, 3, 2, mat_sec)

    # Row 2 (y=96..144): Arms: Upper(4,6,4)@(0,96), Forearm(4,6,4)@(24,96), Blade/Claw(2,5,3)@(48,96)
    paint_box(tex, 0, 96, 4, 6, 4, mat_sec)
    paint_box(tex, 24, 96, 4, 6, 4, mat_primary)
    paint_box(tex, 48, 96, 2, 5, 3, mat_accent)
    paint_box(glow, 48, 96, 2, 5, 3, lambda f, x, y, w, h: (*cfg["core"], 195) if y >= 3 else None)

    # Row 3 (y=144..208): Orbiting Archetype Parts (Wings/Rings/Petals/Shards)
    # Wing/Petal A (1, 9, 6)@(0,144), Wing/Petal B (1, 7, 4)@(24,144), Ring bar (10, 1, 1)@(48,144), Shard (2, 8, 2)@(80,144)
    paint_box(tex, 0, 144, 1, 9, 6, mat_accent)
    paint_box(glow, 0, 144, 1, 9, 6, lambda f, x, y, w, h: (*cfg["core"], 165) if (y == 0 or y == h - 1 or x == 0) else None)
    paint_box(tex, 24, 144, 1, 7, 4, mat_sec)
    paint_box(glow, 24, 144, 1, 7, 4, lambda f, x, y, w, h: (*cfg["eye"], 180) if y >= h - 2 else None)
    paint_box(tex, 48, 144, 10, 1, 1, make_glow_solid(cfg["trim"], 255))
    paint_box(glow, 48, 144, 10, 1, 1, make_glow_solid(cfg["core"], 210))
    paint_box(tex, 80, 144, 2, 8, 2, mat_accent)
    paint_box(glow, 80, 144, 2, 8, 2, lambda f, x, y, w, h: (*cfg["core"], 200) if y <= 2 else None)

    tex.save(ENT_TEX / f"{name}.png")
    glow.save(ENT_TEX / f"{name}_glow.png")


CONFIGS = {
    "nature_elemental": {
        "label": "自然のエレメンタル\n樹皮・枝角・浮遊花弁",
        "p_base": (68, 52, 36), "p_hi": (108, 86, 56), "p_dark": (42, 30, 20),
        "s_base": (42, 118, 56), "s_hi": (88, 188, 86), "s_dark": (24, 68, 34),
        "a_base": (88, 212, 104), "a_hi": (196, 255, 148), "a_dark": (42, 128, 58),
        "trim": (162, 224, 96), "core": (146, 255, 128), "eye": (246, 255, 148),
    },
    "space_elemental": {
        "label": "空間のエレメンタル\n天球儀リング・星裂コア",
        "p_base": (28, 34, 86), "p_hi": (58, 78, 168), "p_dark": (16, 18, 48),
        "s_base": (68, 48, 138), "s_hi": (118, 92, 216), "s_dark": (38, 26, 86),
        "a_base": (68, 188, 242), "a_hi": (176, 244, 255), "a_dark": (38, 104, 178),
        "trim": (228, 188, 108), "core": (102, 232, 255), "eye": (220, 248, 255),
    },
    "order_elemental": {
        "label": "秩序のエレメンタル\n光輪・4枚光翼・白金法衣",
        "p_base": (226, 218, 202), "p_hi": (252, 248, 236), "p_dark": (168, 158, 140),
        "s_base": (208, 162, 62), "s_hi": (255, 228, 124), "s_dark": (138, 96, 28),
        "a_base": (255, 236, 156), "a_hi": (255, 254, 232), "a_dark": (212, 168, 68),
        "trim": (244, 204, 96), "core": (255, 236, 132), "eye": (255, 252, 224),
    },
    "chaos_elemental": {
        "label": "混沌のエレメンタル\n大角・黒鉄肋骨・浮遊破片",
        "p_base": (34, 18, 36), "p_hi": (66, 30, 62), "p_dark": (16, 8, 18),
        "s_base": (88, 16, 36), "s_hi": (152, 24, 54), "s_dark": (46, 8, 20),
        "a_base": (196, 28, 72), "a_hi": (255, 92, 136), "a_dark": (98, 12, 34),
        "trim": (218, 48, 96), "core": (255, 42, 92), "eye": (255, 118, 152),
    },
}


# -------------------------------------------------------------------------
# Software 3D Turntable Preview matching CavernClient.ElementalModel
# -------------------------------------------------------------------------
def build_preview_boxes(name: str, cfg: dict):
    p = cfg["p_base"]
    s = cfg["s_base"]
    a = cfg["a_base"]
    core = cfg["core"]
    eye = cfg["eye"]
    trim = cfg["trim"]
    boxes = []

    def add(x, y, z, w, h, d, col, em=False):
        boxes.append(((x, y, z), (x + w, y + h, z + d), col, em))

    # Shared heroic core torso + floating lower taper + glowing heart crystal
    add(-4, -5, -3, 8, 10, 6, p)
    add(-5.5, -5.5, -3.5, 11, 5, 7, s)
    add(-2.5, 5, -2, 5, 7, 4, s)
    add(-2, -2, -4.5, 4, 4, 4, core, True)
    # Head + glowing eyes
    add(-4, -13, -3.5, 8, 7, 7, p)
    add(-3.5, -10.5, -4.1, 7, 2.2, 1, a)
    add(-2.5, -10.0, -4.4, 1.5, 1.5, 0.8, eye, True)
    add(1.0, -10.0, -4.4, 1.5, 1.5, 0.8, eye, True)
    # Detached floating arms + elemental blades
    for side in (-1, 1):
        ax = side * 7.5 - 2
        add(ax, -5, -2, 4, 6, 4, s)
        add(ax, 1.5, -2, 4, 6, 4, p)
        add(ax + 1, 7.0, -1.5, 2, 5, 3, a, True)

    if name == "nature_elemental":
        # Branching emerald antlers + leafy mantle + 3 floating petals
        for side in (-1, 1):
            add(side * 4.2 - 1, -19.5, -1, 2, 7, 2, a)
            add(side * 6.0 - 1, -17.5, -1, 2, 4, 2, trim, True)
        add(-5, -6, 3.0, 10, 3, 2, s)
        for ang in (0, 2.1, 4.2):
            add(math.cos(ang) * 9 - 0.5, -2 + math.sin(ang) * 2, math.sin(ang) * 7 - 2, 1, 7, 4, a, True)
    elif name == "space_elemental":
        # Twin crossed astrolabe rings + crescent rift halo
        add(-10, -1, -6, 20, 1.2, 1.2, trim, True)
        add(-10, -1, 5, 20, 1.2, 1.2, trim, True)
        add(-1.2, -19, 1, 2.4, 6, 2, a, True)
        for side in (-1, 1):
            add(side * 5.2 - 1, -17.5, 0.5, 2, 6, 2, a, True)
    elif name == "order_elemental":
        # 6-point golden sun halo + 4 grand floating seraphic wings
        add(-5, -17, 3.6, 10, 1.2, 1.2, trim, True)
        add(-5, -10, 3.6, 10, 1.2, 1.2, trim, True)
        add(-1, -19, 3.6, 2, 9, 1.2, core, True)
        for side in (-1, 1):
            add(side * 8 - 0.5, -11, 3.8, 1.4, 11, 6, a, True)
            add(side * 12.5 - 0.5, -14, 4.4, 1.4, 9, 5, trim, True)
            add(side * 7.5 - 0.5, 0, 3.8, 1.2, 7, 4, s)
    elif name == "chaos_elemental":
        # Sweeping asymmetric demon horns + 4 jagged orbiting obsidian shards
        for side in (-1, 1):
            add(side * 4.5 - 1, -20.5, -1, 2, 8, 2, a)
            add(side * 6.5 - 1, -18.0, 0.8, 2, 5, 2, core, True)
        for ox, oy in [(-9, -11), (7, -11), (-10.5, -2), (8.5, -2)]:
            add(ox, oy, 3.8, 2, 8, 2, a, True)
        add(-5, -6, 3.0, 10, 3, 2, s)
    return boxes


def draw_turntable(draw, name, cfg, cx, cy, scale, yaw_deg):
    yaw = math.radians(yaw_deg)
    pitch = math.radians(10)
    cyw, syw = math.cos(yaw), math.sin(yaw)
    cp, sp = math.cos(pitch), math.sin(pitch)
    light = np.array([-0.35, -0.55, -0.75])
    light /= np.linalg.norm(light)
    quads = []

    def proj(v):
        x, y, z = v[0], v[1] + 4, v[2]
        x1 = x * cyw + z * syw
        z1 = -x * syw + z * cyw
        y2 = y * cp - z1 * sp
        z2 = y * sp + z1 * cp
        return (cx + x1 * scale, cy + y2 * scale, z2)

    for (x0, y0, z0), (x1, y1, z1), col, em in build_preview_boxes(name, cfg):
        verts = [
            (x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0),
            (x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1),
        ]
        faces = [
            ((0, 1, 2, 3), np.array([0, 0, -1])),
            ((5, 4, 7, 6), np.array([0, 0, 1])),
            ((4, 0, 3, 7), np.array([-1, 0, 0])),
            ((1, 5, 6, 2), np.array([1, 0, 0])),
            ((4, 5, 1, 0), np.array([0, -1, 0])),
            ((3, 2, 6, 7), np.array([0, 1, 0])),
        ]
        for idxs, n in faces:
            p = [proj(verts[i]) for i in idxs]
            avg_z = sum(q[2] for q in p) / 4.0
            nx = n[0] * cyw + n[2] * syw
            nz = -n[0] * syw + n[2] * cyw
            ny = n[1] * cp - nz * sp
            nz2 = n[1] * sp + nz * cp
            shade = 1.0 if em else (0.50 + 0.56 * max(0.0, float(np.dot(np.array([nx, ny, nz2]), light))))
            c = (clamp(col[0] * shade), clamp(col[1] * shade), clamp(col[2] * shade), 255)
            quads.append((avg_z, [(q[0], q[1]) for q in p], c))

    quads.sort(key=lambda t: t[0], reverse=True)
    for _, pts, c in quads:
        draw.polygon(pts, fill=c, outline=(12, 8, 18, 110))


def load_font(size):
    for p in (r"C:\Windows\Fonts\meiryob.ttc", r"C:\Windows\Fonts\msgothic.ttc", r"C:\Windows\Fonts\arialbd.ttf"):
        if Path(p).exists():
            return ImageFont.truetype(p, size)
    return ImageFont.load_default()


def main():
    for name, cfg in CONFIGS.items():
        build_elemental_texture(name, cfg)

    W, H = 1360, 820
    canvas = Image.new("RGBA", (W, H), (12, 10, 22, 255))
    d = ImageDraw.Draw(canvas)
    title_f = load_font(22)
    sec_f = load_font(14)
    lbl_f = load_font(12)

    d.text((28, 18), "魔石の洞窟 — 4属性エレメンタル 3Dモデル＆発光テクスチャ改修プレビュー",
           fill=(232, 214, 255), font=title_f)
    d.text((28, 48), "各256x256テクスチャ＋発光EyesLayer  |  近接＋遠距離エネルギー弾攻撃  |  常時属性モチーフ粒子",
           fill=(182, 198, 228), font=lbl_f)

    for row, (name, cfg) in enumerate(CONFIGS.items()):
        x0 = 28 + (row % 2) * 660
        y0 = 84 + (row // 2) * 362
        d.rounded_rectangle([x0, y0, x0 + 644, y0 + 346], radius=10, fill=(22, 16, 38, 255),
                            outline=(*cfg["trim"], 255), width=2)
        d.multiline_text((x0 + 18, y0 + 12), cfg["label"], fill=(242, 234, 255), font=sec_f)
        for col, (lbl, yaw) in enumerate([("正面", 0), ("側面", 74), ("背面", 180)]):
            draw_turntable(d, name, cfg, x0 + 114 + col * 208, y0 + 196, 6.2, yaw)
            d.text((x0 + 114 + col * 208, y0 + 314), lbl, fill=(208, 202, 232), font=lbl_f, anchor="mt")

    out = canvas.convert("RGB")
    for p in PREVIEW_DIRS:
        out.save(p / "cavern_elementals_preview.png")
    print("Saved 4 elemental textures + cavern_elementals_preview.png")


if __name__ == "__main__":
    main()
