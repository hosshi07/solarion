"""Render visual preview sheets directly from sigils.json and pixel.json:
  1. sigil_magic_circles_preview.png (additive glow, day/night, lifecycle rotation, world-fixed diagram, 3/4/5-layer scales)
  2. vfx_pixel_assets_sheet.png      (all pixel sprites, color swatches, weapon slash/hellfire presets, 3D cuboid meshes)
  3. vfx_scenes_preview.png          (Day / Night / Indoor / 1st-Person / 3rd-Person / Other Player scenes)

Run from solarion root: python tools/render_vfx_and_sigil_previews.py
"""
from pathlib import Path
import json
import math
import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
VFX_DIR = ROOT / "src/main/resources/assets/solarion/vfx"
OUT_DIRS = [
    ROOT / "build/vfx_previews",
    Path(r"C:/Users/hosshi/.gemini/antigravity/brain/9d24963a-da7b-4077-93d2-353cf25f61cc/vfx_previews"),
]
for d in OUT_DIRS:
    d.mkdir(parents=True, exist_ok=True)


def get_fonts():
    for path in ("C:/Windows/Fonts/meiryo.ttc", "C:/Windows/Fonts/YuGothM.ttc", "C:/Windows/Fonts/msgothic.ttc", "C:/Windows/Fonts/segoeui.ttf"):
        if Path(path).exists():
            try:
                return (ImageFont.truetype(path, 22),
                        ImageFont.truetype(path, 15),
                        ImageFont.truetype(path, 13))
            except Exception:
                continue
    f = ImageFont.load_default()
    return (f, f, f)


def hex_rgb(h: str):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16))


def rot_z(p, a):
    c, s = math.cos(a), math.sin(a)
    return (p[0] * c - p[1] * s, p[0] * s + p[1] * c, p[2])


def rot_x(p, a):
    c, s = math.cos(a), math.sin(a)
    return (p[0], p[1] * c - p[2] * s, p[1] * s + p[2] * c)


def rot_axis(p, axis, a):
    ax, ay, az = axis
    ln = math.sqrt(ax * ax + ay * ay + az * az) or 1.0
    ax, ay, az = ax / ln, ay / ln, az / ln
    c, s = math.cos(a), math.sin(a)
    dot = ax * p[0] + ay * p[1] + az * p[2]
    cx = ay * p[2] - az * p[1]
    cy = az * p[0] - ax * p[2]
    cz = ax * p[1] - ay * p[0]
    return (
        p[0] * c + cx * s + ax * dot * (1 - c),
        p[1] * c + cy * s + ay * dot * (1 - c),
        p[2] * c + cz * s + az * dot * (1 - c),
    )


def build_part_strokes(part, glyphs, segs=96):
    t = part["type"]
    r = part["radius"]
    tau = math.tau
    out = []

    def polar(rad, ang):
        return (rad * math.sin(ang), rad * math.cos(ang), 0.0)

    if t == "point":
        for i in range(4):
            a = i * tau / 4
            out.append(((0, 0, 0), polar(r, a), 0, 1, True))
            out.append((polar(r * 0.76, a), polar(r * 0.76, a + tau / 4), 0, 1, True))
    elif t in ("ring", "polygon", "star"):
        cnt = segs if t == "ring" else part["count"]
        skip = part.get("skip", 1) if t == "star" else 1
        for i in range(cnt):
            a0 = tau * i * skip / cnt
            a1 = tau * (i + 1) * skip / cnt
            out.append((polar(r, a0), polar(r, a1), i / cnt, (i + 1) / cnt, False))
    elif t in ("ticks", "rays"):
        cnt = part["count"]
        is_tick = (t == "ticks")
        for i in range(cnt):
            ang = tau * i / cnt
            length = (0.082 if i % 3 == 0 else 0.037) if is_tick else r * (1.0 if i % 2 == 0 else 0.7)
            s0 = (i * 0.7 / cnt) if is_tick else 0
            out.append((polar(r if is_tick else 0.04, ang), polar(r + length if is_tick else length, ang), s0, s0 + 0.3 if is_tick else 1.0, i % 4 == 0))
    elif t in ("runes", "symbols"):
        cnt = part["count"]
        sz = part["size"]
        floating = (t == "symbols")
        for i in range(cnt):
            a = tau * i / cnt
            zz = 0.09 * math.sin(3 * a) if floating else 0.0
            glyph = glyphs[i % len(glyphs)]
            for path in glyph.split(" "):
                prev = None
                for j in range(0, len(path), 2):
                    x = (int(path[j]) - 2) * sz / 6.0
                    y = (3 - int(path[j + 1])) * sz / 6.0
                    pos = rot_z((x, r + y, zz), -a)
                    if prev is not None:
                        out.append((prev, pos, 0.78 * i / cnt, 0.78 * i / cnt + 0.22, i % 3 == 0))
                    prev = pos
    elif t == "bloom":
        cnt = part["count"]
        for i in range(cnt):
            a = i * tau / cnt
            for sgn in (-1, 1):
                mid = rot_z((sgn * r * 0.125, r * 0.265, 0), a)
                out.append(((0, 0, 0), mid, 0, 0.38, True))
                out.append((mid, rot_z((0, r, 0), a), 0.38, 1.0, True))
    return out


def draw_additive_line(arr, x0, y0, x1, y1, width, rgb, alpha):
    """Additively blend a crisp anti-aliased glowing line directly onto float32 RGB buffer."""
    h, w, _ = arr.shape
    pad = int(math.ceil(width)) + 2
    minx = max(0, int(min(x0, x1)) - pad)
    maxx = min(w - 1, int(max(x0, x1)) + pad)
    miny = max(0, int(min(y0, y1)) - pad)
    maxy = min(h - 1, int(max(y0, y1)) + pad)
    if minx > maxx or miny > maxy:
        return
    xs = np.arange(minx, maxx + 1, dtype=np.float32)[None, :]
    ys = np.arange(miny, maxy + 1, dtype=np.float32)[:, None]
    dx, dy = x1 - x0, y1 - y0
    l2 = dx * dx + dy * dy
    if l2 < 1e-6:
        return
    t = np.clip(((xs - x0) * dx + (ys - y0) * dy) / l2, 0.0, 1.0)
    dist = np.sqrt((xs - (x0 + t * dx)) ** 2 + (ys - (y0 + t * dy)) ** 2)
    cov = np.clip(1.0 - (dist - width * 0.5) / 1.0, 0.0, 1.0) * alpha
    for c in range(3):
        arr[miny:maxy + 1, minx:maxx + 1, c] += cov * rgb[c]


def render_sigil_to_buf(arr, sigils, style_name, cx, cy, rad_px, color_idx=0, age=12.0, pulse=0.0, view_yaw=0.0, view_pitch=0.0):
    st = sigils["styles"][style_name]
    color = hex_rgb(st["palette"][color_idx % len(st["palette"])])
    white = (255, 253, 246)
    lock = st["assemble"]
    t = max(0.0, min(1.0, age / lock))
    active_age = max(0.0, age - lock)
    scale = rad_px * (1.0 - st["recoil"] * pulse)

    for plane in st["planes"]:
        pz = plane["z"]
        for part in plane["parts"]:
            prog = max(0.0, min(1.0, (t - part["at"]) / part["span"]))
            if prog <= 0:
                continue
            op = prog * (3 - 2 * prog)
            rem = 1.0 - op
            tl = (1.0 - t) * lock
            spin = -math.radians(part.get("spin", 0)) * tl * (1.0 - t) * 0.5 + math.radians(part.get("idleSpin", 0)) * active_age
            growth = 0.56 + 0.44 * op
            depth = (pz + part.get("z", 0)) * st["depth"] * (0.72 + rem)
            w_px = max(1.3, scale * part["width"])
            alpha = part.get("alpha", 1.0) * min(1.0, prog * 6.0)
            axis = part.get("axis", [0, 0, 1])

            for a, b, b0, b1, hi in build_part_strokes(part, sigils["glyphs"]):
                if prog <= b0:
                    continue
                if prog < b1:
                    f = (prog - b0) / max(1e-6, b1 - b0)
                    b = (a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f)
                pts = []
                for pt in (a, b):
                    q = rot_axis(pt, axis, spin)
                    q = rot_x(q, math.radians(part.get("tilt", 0) * rem))
                    q = rot_z(q, math.radians(part.get("phase", 0)))
                    q = (q[0] * growth, q[1] * growth, depth + q[2] * growth)
                    # Optional slight 3D tilt view for depth showcase
                    if view_yaw or view_pitch:
                        q = rot_z(rot_x(q, math.radians(view_pitch)), math.radians(view_yaw))
                        persp = 3.2 / max(1.2, 3.2 - q[2] * 0.55)
                        pts.append((cx + q[0] * scale * persp, cy - q[1] * scale * persp))
                    else:
                        pts.append((cx + q[0] * scale, cy - q[1] * scale))
                # 1) Same-color soft bloom halo (NO black outline!)
                draw_additive_line(arr, pts[0][0], pts[0][1], pts[1][0], pts[1][1], w_px * st["outline"] * 1.35, color, alpha * (0.30 + 0.16 * pulse))
                # 2) Vivid main luminous stroke
                draw_additive_line(arr, pts[0][0], pts[0][1], pts[1][0], pts[1][1], w_px * 1.05, color, alpha * 0.96)
                # 3) Near-white bright core
                core_a = alpha * (0.88 if hi else (0.42 + 0.52 * pulse))
                draw_additive_line(arr, pts[0][0], pts[0][1], pts[1][0], pts[1][1], w_px * (0.56 if (hi or pulse > 0.05) else 0.35), white, core_a)

            if part["type"] == "point":
                rr = scale * (0.036 + 0.068 * pulse) * op
                draw_additive_line(arr, cx - rr, cy, cx + rr, cy, rr * 1.5, color, alpha * 0.45)
                draw_additive_line(arr, cx, cy - rr * 0.5, cx, cy + rr * 0.5, rr * 0.85, white, alpha)


def make_sky_bg(w, h, mode):
    arr = np.zeros((h, w, 3), dtype=np.float32)
    ys = np.linspace(0.0, 1.0, h, dtype=np.float32)[:, None]
    if mode == "day":
        arr[:, :, 0] = 108 + 78 * ys
        arr[:, :, 1] = 166 + 52 * ys
        arr[:, :, 2] = 238 - 10 * ys
    elif mode == "night":
        arr[:, :, 0] = 10 + 18 * ys
        arr[:, :, 1] = 12 + 18 * ys
        arr[:, :, 2] = 28 + 30 * ys
    else:  # indoor castle
        arr[:, :, 0] = 24 + 16 * ys
        arr[:, :, 1] = 16 + 10 * ys
        arr[:, :, 2] = 30 + 18 * ys
    return arr


def sheet_sigils(sigils):
    f_lg, f_md, f_sm = get_fonts()
    W, H = 1440, 820
    canvas = Image.new("RGB", (W, H), (14, 11, 22))
    draw = ImageDraw.Draw(canvas)
    draw.text((24, 16), "魔法陣修正プレビュー（加算発光・黒縁なし・動作中連続回転・3層簡素化・空中固定）", fill=(244, 236, 252), font=f_lg)

    # Row 1: filigree 3-layer lifecycle on Day AND Night skies
    stages = [
        ("展開中 age=3", 3.0, 0.0, "day"),
        ("完成直後 age=6", 6.0, 0.25, "day"),
        ("発射中 age=18 (回転継続)", 18.0, 0.85, "night"),
        ("後半 age=38 (別位相回転)", 38.0, 0.15, "night"),
    ]
    for i, (lbl, age, pulse, sky) in enumerate(stages):
        x0 = 24 + i * 352
        buf = make_sky_bg(332, 280, sky)
        render_sigil_to_buf(buf, sigils, "filigree", 166, 148, 102, color_idx=i, age=age, pulse=pulse, view_pitch=14)
        panel = Image.fromarray(np.clip(buf, 0, 255).astype(np.uint8))
        canvas.paste(panel, (x0, 62))
        draw.rectangle([x0, 62, x0 + 332, 342], outline=(90, 72, 120), width=2)
        draw.text((x0 + 10, 68), f"filigree (3層) — {lbl} [{sky}]", fill=(255, 250, 240) if sky == "night" else (25, 32, 56), font=f_sm)

    # Row 2 Left: Scale comparison (3-layer filigree vs 4-layer crimson_pillar vs 5-layer grand_sanctum)
    scales = [
        ("filigree (小規模・3層)", "filigree", 0, 20.0),
        ("crimson_pillar (中規模・4層)", "crimson_pillar", 0, 24.0),
        ("grand_sanctum (大規模・5層)", "grand_sanctum", 0, 28.0),
    ]
    for i, (lbl, sname, cidx, age) in enumerate(scales):
        x0 = 24 + i * 320
        buf = make_sky_bg(304, 380, "night")
        render_sigil_to_buf(buf, sigils, sname, 152, 205, 118 if i == 2 else (106 if i == 1 else 90), color_idx=cidx, age=age, pulse=0.2, view_pitch=18)
        canvas.paste(Image.fromarray(np.clip(buf, 0, 255).astype(np.uint8)), (x0, 392))
        draw.rectangle([x0, 392, x0 + 304, 772], outline=(90, 72, 120), width=2)
        draw.text((x0 + 10, 400), lbl, fill=(238, 226, 250), font=f_sm)

    # Row 2 Right: World-fixed + smooth aim-tracking schematic diagram
    dx, dy, dw, dh = 992, 392, 424, 380
    draw.rectangle([dx, dy, dx + dw, dy + dh], fill=(18, 16, 30), outline=(90, 72, 120), width=2)
    draw.text((dx + 12, dy + 10), "空中固定 + 照準方向追従（上面図）", fill=(238, 226, 250), font=f_md)
    # Cast position & 4 fixed sigils
    cpos = (dx + 90, dy + 230)
    mpos = (dx + 225, dy + 285)
    aim = (dx + 355, dy + 115)
    draw.ellipse([cpos[0] - 12, cpos[1] - 12, cpos[0] + 12, cpos[1] + 12], outline=(130, 150, 190), width=2)
    draw.text((cpos[0] - 34, cpos[1] + 18), "発動位置", fill=(160, 175, 210), font=f_sm)
    draw.line([cpos, mpos], fill=(120, 130, 165), width=2)
    draw.ellipse([mpos[0] - 14, mpos[1] - 14, mpos[0] + 14, mpos[1] + 14], fill=(64, 150, 220), outline=(220, 245, 255), width=2)
    draw.text((mpos[0] - 28, mpos[1] + 18), "移動後の術者", fill=(195, 230, 255), font=f_sm)
    draw.polygon([(aim[0], aim[1] - 12), (aim[0] + 12, aim[1]), (aim[0], aim[1] + 12), (aim[0] - 12, aim[1])], outline=(255, 110, 120), width=2)
    draw.text((aim[0] - 24, aim[1] - 32), "現在の照準", fill=(255, 165, 170), font=f_sm)
    draw.line([mpos, aim], fill=(255, 110, 120), width=1)
    # 4 world-fixed sigils ahead of cast position
    cols = [(68, 240, 255), (255, 108, 196), (170, 124, 255), (255, 208, 78)]
    offsets = [(-26, -78), (20, -68), (-12, -108), (38, -96)]
    for (ox, oy), col in zip(offsets, cols):
        sx, sy = cpos[0] + 55 + ox, cpos[1] + oy
        draw.line([(sx, sy), aim], fill=col, width=2)
        draw.ellipse([sx - 10, sy - 10, sx + 10, sy + 10], fill=(24, 20, 38), outline=col, width=3)
    draw.text((dx + 14, dy + 332), "・中心座標はワールド空間で固定（移動に非追従）", fill=(208, 225, 245), font=f_sm)
    draw.text((dx + 14, dy + 352), "・面の向きと弾の発射先だけが現在照準へ追従", fill=(208, 225, 245), font=f_sm)

    draw.text((24, 358), "規模別の層比較（細部を増やさず層数と重なりで格差を表現）", fill=(214, 200, 238), font=f_md)
    for d in OUT_DIRS:
        canvas.save(d / "sigil_magic_circles_preview.png")


def draw_pixel_sprite(draw, x, y, rows, colors, scale):
    for j, row in enumerate(rows):
        for i, ch in enumerate(row):
            if ch == ".":
                continue
            c = colors[int(ch)]
            draw.rectangle([x + i * scale, y + j * scale, x + (i + 1) * scale - 1, y + (j + 1) * scale - 1], fill=c)


def render_cuboid_mesh(parts, colors, size=140):
    arr = np.full((size, size, 3), (22, 18, 34), dtype=np.uint8)
    zbuf = np.full((size, size), -1e9, dtype=np.float32)
    cx, cy = size * 0.5, size * 0.78
    sc = 4.6
    # Simple isometric box rasterizer
    yaw, pitch = math.radians(-30), math.radians(18)
    cyw, syw = math.cos(yaw), math.sin(yaw)
    cpt, spt = math.cos(pitch), math.sin(pitch)

    def proj(pt):
        x, y, z = pt
        rx = x * cyw - z * syw
        rz = x * syw + z * cyw
        ry = y * cpt - rz * spt
        zz = y * spt + rz * cpt
        return (cx + rx * sc, cy - ry * sc, zz)

    for part in parts:
        px0, py0, pz0 = part["x"], part["y"], part["z"]
        hw, hh, hd = part["w"] * 0.5, part["h"] * 0.5, part["d"] * 0.5
        col = colors[part["color"]]
        corners = [
            (px0 - hw, py0 - hh, pz0 - hd), (px0 + hw, py0 - hh, pz0 - hd),
            (px0 + hw, py0 + hh, pz0 - hd), (px0 - hw, py0 + hh, pz0 - hd),
            (px0 - hw, py0 - hh, pz0 + hd), (px0 + hw, py0 - hh, pz0 + hd),
            (px0 + hw, py0 + hh, pz0 + hd), (px0 - hw, py0 + hh, pz0 + hd),
        ]
        faces = [
            ((0, 1, 2, 3), 0.90), ((4, 5, 6, 7), 0.78),
            ((0, 4, 7, 3), 0.68), ((1, 5, 6, 2), 0.85),
            ((3, 2, 6, 7), 1.10), ((0, 1, 5, 4), 0.55),
        ]
        p2 = [proj(c) for c in corners]
        for (i0, i1, i2, i3), shade in faces:
            shade_c = tuple(max(0, min(255, int(v * shade))) for v in col)
            xs = [p2[i][0] for i in (i0, i1, i2, i3)]
            ys = [p2[i][1] for i in (i0, i1, i2, i3)]
            zz = sum(p2[i][2] for i in (i0, i1, i2, i3)) * 0.25
            minx, maxx = max(0, int(min(xs))), min(size - 1, int(max(xs)))
            miny, maxy = max(0, int(min(ys))), min(size - 1, int(max(ys)))
            if zz > zbuf[max(0, min(size - 1, (miny + maxy) // 2)), max(0, min(size - 1, (minx + maxx) // 2))]:
                poly = [(p2[i][0], p2[i][1]) for i in (i0, i1, i2, i3)]
                mask_img = Image.new("L", (size, size), 0)
                ImageDraw.Draw(mask_img).polygon(poly, fill=255)
                m = np.array(mask_img) > 0
                upd = m & (zz > zbuf)
                arr[upd] = shade_c
                zbuf[upd] = zz
    return Image.fromarray(arr)


def sheet_assets(pixel):
    f_lg, f_md, f_sm = get_fonts()
    W, H = 1440, 880
    canvas = Image.new("RGB", (W, H), (14, 11, 22))
    draw = ImageDraw.Draw(canvas)
    draw.text((24, 16), "ドット調VFX素材カタログ（pixel.json — 3〜5色段階明暗・ニアレストネイバー・3Dキューボイド）", fill=(244, 236, 252), font=f_lg)

    # 1. Attribute & Weapon Color Swatches
    draw.text((24, 58), "属性・武器色見本（main / shadow / light / accent）", fill=(214, 200, 238), font=f_md)
    x = 24
    for mname, m in pixel["materials"].items():
        cols = [hex_rgb(m[k]) for k in ("main", "shadow", "light", "accent")]
        draw.rectangle([x, 86, x + 132, 134], fill=(24, 20, 34), outline=(74, 58, 96), width=1)
        for k, col in enumerate(cols):
            draw.rectangle([x + 6 + k * 30, 92, x + 32 + k * 30, 112], fill=col)
        draw.text((x + 8, 116), mname, fill=(230, 222, 240), font=f_sm)
        x += 139

    # 2. All Pixel Sprites (nearest-neighbor enlarged)
    draw.text((24, 156), "粒子・形・固有ドットスプライト（23種）", fill=(214, 200, 238), font=f_md)
    mat_for_sprite = {
        "ember": "nature_flame", "droplet": "water", "leaf": "nature", "petal": "blood_moon",
        "ash": "chaos", "smoke": "reaper", "rock": "basalt", "orb": "chaos", "glass": "space",
        "flash": "order", "cross": "order", "diamond": "space", "shard": "space", "spark": "order",
        "ring_chip": "space", "rune_glyph": "reaper", "panel_crack": "space",
        "butterfly_wing": "space", "rose_bloom": "blood_moon", "blood_moon": "blood_moon",
        "fang": "order", "reaper_eye": "reaper", "square": "basalt",
    }
    cols_per_row = 8
    for idx, (sname, rows) in enumerate(pixel["sprites"].items()):
        r, c = divmod(idx, cols_per_row)
        bx, by = 24 + c * 174, 188 + r * 116
        draw.rectangle([bx, by, bx + 162, by + 106], fill=(24, 20, 36), outline=(66, 52, 92), width=1)
        m = pixel["materials"][mat_for_sprite.get(sname, "order")]
        pal = [hex_rgb(m[k]) for k in ("main", "shadow", "light", "accent")]
        maxd = max(len(rows), len(rows[0]))
        sc = max(5, min(14, 62 // maxd))
        ox = bx + (162 - len(rows[0]) * sc) // 2
        oy = by + 10 + (66 - len(rows) * sc) // 2
        draw_pixel_sprite(draw, ox, oy, rows, pal, sc)
        draw.text((bx + 8, by + 84), sname, fill=(224, 214, 236), font=f_sm)

    # 3. 3D Cuboid VFX Meshes
    draw.text((24, 548), "3DキューボイドVFXモデル（6種）", fill=(214, 200, 238), font=f_md)
    mesh_mats = {
        "tooth": "order", "thorn_rose": "blood_moon", "ward_panel": "space",
        "butterfly_crest": "space", "blood_moon_orb": "blood_moon", "crystal_spire": "space",
    }
    for idx, (mname, parts) in enumerate(pixel["meshes"].items()):
        bx, by = 24 + idx * 166, 578
        m = pixel["materials"][mesh_mats.get(mname, "order")]
        pal = [hex_rgb(m[k]) for k in ("main", "shadow", "light", "accent")]
        img_m = render_cuboid_mesh(parts, pal, 148)
        canvas.paste(img_m, (bx, by))
        draw.rectangle([bx, by, bx + 148, by + 148], outline=(82, 64, 112), width=1)
        draw.text((bx + 6, by + 154), mname, fill=(228, 218, 240), font=f_sm)

    # 4. Weapon Slash / Shockwave Summary Card
    draw.rectangle([1024, 578, 1416, 760], fill=(22, 18, 34), outline=(90, 68, 116), width=2)
    draw.text((1038, 590), "斬撃・衝撃波プリセット（pixel.json）", fill=(244, 232, 252), font=f_md)
    notes = [
        "・scythe_slash：薄い紫三日月＋残像＋煙片",
        "・sword_slash：鋭く短い弧＋鋼破片",
        "・hellfire_slam：黒赤火の粉→太斬撃→ひび割れ",
        "　＋四角土煙＋岩片＋前方衝撃波(line_wave)",
        "・hellfire_plunge：2連ピクセル輪＋8方向ひび",
        "　＋黒赤灰＋岩片＋画面揺れ",
    ]
    for i, ln in enumerate(notes):
        draw.text((1038, 622 + i * 22), ln, fill=(214, 206, 228), font=f_sm)

    # Quick iconic mini slash graphic row at bottom
    draw.text((24, 780), "武器別ドット斬撃イメージ：死神の鎌（紫残像）／剣（鋭弧）／地獄の豪剣（太斬撃＋赤ひび＋2連輪）", fill=(214, 200, 238), font=f_md)
    for i, (lbl, col_m, col_l, wide) in enumerate((
        ("死神の鎌", (157, 75, 255), (242, 219, 255), 5),
        ("通常剣", (184, 203, 224), (247, 251, 255), 3),
        ("地獄の豪剣", (231, 48, 32), (255, 219, 110), 10),
    )):
        bx = 24 + i * 468
        draw.rectangle([bx, 812, bx + 448, 864], fill=(22, 18, 34), outline=(72, 56, 98), width=1)
        for s in range(36):
            u = s / 35.0
            px = int(bx + 120 + u * 280)
            py = int(846 - math.sin(u * math.pi) * (20 if wide < 6 else 14))
            draw.rectangle([px, py, px + 8, py + wide], fill=col_m)
            draw.rectangle([px, py - 2, px + 8, py], fill=col_l)
            if i == 0 and s % 4 == 0:
                draw.rectangle([px - 10, py + 8, px - 2, py + 12], fill=(80, 32, 140))
            if i == 2 and s % 5 == 0:
                draw.rectangle([px + 2, 850, px + 10, 858], fill=(255, 90, 31))
        draw.text((bx + 12, 828), lbl, fill=(238, 228, 248), font=f_md)

    for d in OUT_DIRS:
        canvas.save(d / "vfx_pixel_assets_sheet.png")


def sheet_scenes(sigils, pixel):
    f_lg, f_md, f_sm = get_fonts()
    W, H = 1440, 820
    canvas = Image.new("RGB", (W, H), (14, 11, 22))
    draw = ImageDraw.Draw(canvas)
    draw.text((24, 16), "シーン別プレビュー（昼・夜・屋内・一人称・三人称・他プレイヤー視点）", fill=(244, 236, 252), font=f_lg)

    scenes = [
        ("昼・屋外（青空での加算発光視認性）", "day", "prism_group"),
        ("夜・屋外（赤砲＋足元4層crimson_pillar陣）", "night", "beam"),
        ("屋内・城（地獄の豪剣 ドット衝撃波＋ひび＋岩片）", "indoor", "hellfire"),
        ("一人称視点（黒枝杖＋れんぞく魔弾）", "indoor", "first_person"),
        ("三人称視点（死神の鎌 ドット三日月紫残像）", "night", "third_person"),
        ("他プレイヤー視点（多角形結界＋赤砲＋足元陣）", "day", "other_player"),
    ]
    for idx, (lbl, bg, mode) in enumerate(scenes):
        r, c = divmod(idx, 3)
        x0, y0 = 24 + c * 472, 62 + r * 372
        buf = make_sky_bg(452, 344, bg)
        # Ground block floor strip
        ground_c = (78, 126, 62) if bg == "day" else ((40, 56, 42) if bg == "night" else (48, 36, 56))
        buf[262:, :, 0] = ground_c[0]
        buf[262:, :, 1] = ground_c[1]
        buf[262:, :, 2] = ground_c[2]
        # Simple block seams
        for gx in range(0, 452, 32):
            buf[262:, gx:gx + 2, :] *= 0.80

        if mode in ("prism_group", "first_person"):
            pts = [(115, 130, 0), (335, 122, 1), (138, 210, 2), (314, 204, 3)]
            for sx, sy, ci in pts:
                render_sigil_to_buf(buf, sigils, "filigree", sx, sy, 48, color_idx=ci, age=18.0, pulse=0.55 if ci == 0 else 0.15)
            # Pixel shard bolts flying toward center
            for sx, sy, ci in pts[:2]:
                col = hex_rgb(sigils["styles"]["filigree"]["palette"][ci])
                draw_additive_line(buf, sx, sy, 226, 172, 5, col, 0.85)
                draw_additive_line(buf, sx, sy, 226, 172, 2, (255, 255, 255), 0.95)
        elif mode in ("beam", "other_player"):
            render_sigil_to_buf(buf, sigils, "crimson_pillar", 110, 266, 62, color_idx=0, age=24.0, pulse=0.45, view_pitch=64)
            # Square-section pixel crimson beam with bright core + ring dividers
            draw_additive_line(buf, 118, 176, 420, 168, 24, (231, 48, 32), 0.55)
            draw_additive_line(buf, 118, 176, 420, 168, 12, (255, 141, 56), 0.82)
            draw_additive_line(buf, 118, 176, 420, 168, 5, (255, 244, 190), 0.98)
            for rx in (170, 232, 294, 356):
                draw_additive_line(buf, rx, 152, rx, 196, 4, (255, 215, 120), 0.85)
        elif mode == "hellfire":
            # Crisp dot-style pixel shockwave rings (basalt + nature_flame), glowing red cracks, NO smooth circle
            basalt = pixel["materials"]["basalt"]
            flame = pixel["materials"]["nature_flame"]
            for rad, rx_y, col in ((136, 0.25, hex_rgb(flame["light"])), (104, 0.25, hex_rgb(basalt["main"]))):
                for s in range(44):
                    a = s * math.tau / 44
                    px = int(226 + round(math.cos(a) * rad / 8) * 8)
                    py = int(272 + round(math.sin(a) * rad * rx_y / 6) * 6)
                    buf[max(0, py):min(344, py + 6), max(0, px):min(452, px + 8)] = col
            for j in range(8):
                a = j * math.tau / 8
                for k in range(1, 14):
                    px = int(226 + round(math.cos(a) * k * 9 / 6) * 6)
                    py = int(272 + round(math.sin(a) * k * 2.4 / 4) * 4)
                    cc = hex_rgb(basalt["light"] if k % 3 == 0 else basalt["main"])
                    buf[max(0, py):min(344, py + 4), max(0, px):min(452, px + 6)] = cc
        elif mode == "third_person":
            # Crisp dot-style purple crescent slash + delayed echo for Reaper's Scythe
            reaper = pixel["materials"]["reaper"]
            for off, fade, w in ((0, 1.0, 9), (18, 0.42, 7)):
                for s in range(34):
                    u = s / 33.0
                    h = math.sqrt(max(0.0, 1.0 - (u * 2 - 1) ** 2))
                    px = int(124 + u * 230)
                    py = int(198 - round(h * 52 / 6) * 6 + off)
                    c_edge = np.array(hex_rgb(reaper["light"]), dtype=np.float32) * fade
                    c_body = np.array(hex_rgb(reaper["main"]), dtype=np.float32) * fade
                    c_shad = np.array(hex_rgb(reaper["shadow"]), dtype=np.float32) * fade
                    buf[max(0, py):min(344, py + 4), max(0, px):min(452, px + 7)] = np.clip(c_edge, 0, 255)
                    buf[max(0, py + 4):min(344, py + 4 + w), max(0, px):min(452, px + 7)] = np.clip(c_body, 0, 255)
                    buf[max(0, py + 4 + w):min(344, py + 8 + w), max(0, px):min(452, px + 7)] = np.clip(c_shad, 0, 255)

        img_s = Image.fromarray(np.clip(buf, 0, 255).astype(np.uint8))
        ds = ImageDraw.Draw(img_s)

        # Draw crisp player silhouette for scale/perspective reference
        if mode in ("beam", "hellfire", "third_person", "other_player"):
            px = 104 if mode in ("beam", "other_player") else 226
            ds.rectangle([px - 12, 196, px + 12, 262], fill=(58, 68, 96))
            ds.rectangle([px - 11, 168, px + 11, 196], fill=(180, 148, 132))
            if mode == "other_player":
                for k in range(6):
                    a0 = k * math.tau / 6
                    a1 = (k + 1) * math.tau / 6
                    ds.line([(px + math.cos(a0) * 34, 214 + math.sin(a0) * 46),
                             (px + math.cos(a1) * 34, 214 + math.sin(a1) * 46)], fill=(195, 145, 255), width=2)
        if mode == "first_person":
            ds.line([(216, 172), (236, 172)], fill=(255, 255, 255), width=2)
            ds.line([(226, 162), (226, 182)], fill=(255, 255, 255), width=2)
            # Staff silhouette on right side
            ds.rectangle([368, 176, 382, 344], fill=(32, 22, 42))
            ds.ellipse([360, 152, 390, 182], fill=(235, 36, 76))
        if mode == "hellfire":
            # Crisp square dust/smoke & rock particles flying outward
            for rx, ry, col in ((130, 232, (90, 56, 62)), (312, 226, (90, 56, 62)), (168, 214, (255, 130, 48)),
                                (282, 206, (255, 196, 86)), (198, 240, (66, 40, 52)), (256, 236, (158, 44, 36))):
                ds.rectangle([rx, ry, rx + 14, ry + 14], fill=col)

        canvas.paste(img_s, (x0, y0))
        draw.rectangle([x0, y0, x0 + 452, y0 + 344], outline=(90, 72, 120), width=2)
        draw.text((x0 + 10, y0 + 8), lbl, fill=(255, 252, 244) if bg != "day" else (24, 32, 56), font=f_sm)

    for d in OUT_DIRS:
        canvas.save(d / "vfx_scenes_preview.png")


if __name__ == "__main__":
    sigils = json.loads((VFX_DIR / "sigils.json").read_text(encoding="utf-8"))
    pixel = json.loads((VFX_DIR / "pixel.json").read_text(encoding="utf-8"))
    sheet_sigils(sigils)
    sheet_assets(pixel)
    sheet_scenes(sigils, pixel)
    print("Generated all 3 VFX & Magic Circle preview sheets.")
