"""Generate high-craft 2D Animated Boss Relic 'Furnace Heart Core' (炉の心核) & studio previews:
  1) Standard 2D item model JSON:
       src/main/resources/assets/solarion/models/item/furnace_heart_core.json
       (minecraft:item/generated -> solarion:item/furnace_heart_core)
  2) 32x256 8-frame double-heartbeat pulsing pixel-art texture + .mcmeta:
       src/main/resources/assets/solarion/textures/item/furnace_heart_core.png
       src/main/resources/assets/solarion/textures/item/furnace_heart_core.png.mcmeta
     - Distinct silhouette from furnace_return (octagonal cage + crossed blades):
       craggy volcanic black-basalt heart-stone shell, recessed glowing crimson faceted
       core pulsing in a 2-beat heartbeat (with rim bounce onto the inner rock walls!),
       4 curved antique-gold corner claw clasps gripping the shell, top/bottom gilded
       crown clasps with dark-iron rivets & ruby accents, hue-shifted colored outlines.
     - frametime=3, interpolate=false (crisp pixel-art frame stepping per docs/13-vfx-style.md).
  3) Studio preview sheet:
       build/volcano_core_previews/furnace_heart_core_preview.png
       (8x/4x zoom, 1x GUI slot F0 vs F4, extruded 1st-person / 3rd-person / ground / far,
        and all 8 pulsing frames F0..F7 side by side)

Run from anywhere: python tools/furnace_heart_core_art.py
"""
from __future__ import annotations

import json
import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/solarion"
MODEL_OUT = ASSETS / "models/item/furnace_heart_core.json"
CORE_OUT = ASSETS / "textures/item/furnace_heart_core.png"
MCMETA_OUT = ASSETS / "textures/item/furnace_heart_core.png.mcmeta"
PREVIEW_DIR = ROOT / "build/volcano_core_previews"

PREVIEW_DIR.mkdir(parents=True, exist_ok=True)
MODEL_OUT.parent.mkdir(parents=True, exist_ok=True)
CORE_OUT.parent.mkdir(parents=True, exist_ok=True)


def hash2(x: int, y: int, seed: int) -> float:
    n = (x * 374761393 + y * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def color_tinted_outline(img: Image.Image, bias=(12, 8, 22)) -> Image.Image:
    out = img.copy()
    src = img.load()
    dst = out.load()
    w, h = img.size
    for y in range(h):
        for x in range(w):
            if src[x, y][3] > 20:
                continue
            r_sum = g_sum = b_sum = n = 0
            for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < w and 0 <= ny < h and src[nx, ny][3] > 180:
                    c = src[nx, ny]
                    r_sum += c[0]
                    g_sum += c[1]
                    b_sum += c[2]
                    n += 1
            if n > 0:
                r = max(10, min(64, int((r_sum / n) * 0.28 + bias[0] * 0.45)))
                g = max(8, min(52, int((g_sum / n) * 0.24 + bias[1] * 0.45)))
                b = max(14, min(70, int((b_sum / n) * 0.28 + bias[2] * 0.55)))
                dst[x, y] = (r, g, b, 255)
    return out


# ===========================================================================
# 1. Volumetric 32x32 8-Frame Double-Heartbeat Relic Icon (32x256 strip)
# ===========================================================================
def render_core_frame(beat: float) -> Image.Image:
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    px = im.load()

    # Discrete multi-material palettes
    rock_dark = (22, 17, 28)
    rock_mid  = (42, 34, 52)
    rock_hi   = (70, 58, 82)
    rock_rim  = (102, 86, 114)
    socket_dk = (12, 8, 18)

    iron_dk   = (28, 30, 40)
    iron_mid  = (60, 66, 82)
    iron_hi   = (108, 116, 138)

    gold_dk   = (104, 62, 18)
    gold_mid  = (178, 118, 30)
    gold_hi   = (236, 184, 66)
    gold_spec = (255, 244, 176)

    # Pulsing molten crimson heart ramp (6 crisp tones)
    core_pal = [
        (68, 8, 22),     # 0 clotted ember
        (132, 14, 32),   # 1 deep arterial red
        (206, 26, 46),   # 2 vivid furnace crimson
        (250, 66, 48),   # 3 blazing red-orange
        (255, 174, 58),  # 4 incandescent amber
        (255, 250, 206), # 5 white-gold spark heart
    ]

    # --- A. Craggy sculpted black volcanic heart-stone shell ---
    # Slightly taller faceted shield/heart-crystal silhouette (distinct from furnace_return!)
    for y in range(4, 29):
        for x in range(4, 28):
            nx = (x - 15.5) / 10.6
            ny = (y - 16.0) / 11.4
            ang = math.atan2(ny, nx)
            # Craggy beveled volcanic rock contour (wider across upper shoulders, tapered base)
            shoulder = 0.08 * math.exp(-((ny + 0.35) / 0.45) ** 2)
            taper = 0.22 * max(0.0, ny) ** 1.35
            jag = 0.07 * math.sin(ang * 6.0 + 0.4) + 0.04 * math.cos(ang * 9.0)
            r = math.hypot(nx, ny) + taper - shoulder + jag
            if r <= 1.0:
                # Top-left key light + stepped crag strata
                lit = 0.52 - nx * 0.38 - ny * 0.42 + (hash2(x // 2, y, 71) - 0.5) * 0.28
                # Hard dark fracture grooves running inward toward the heart
                crack = (
                    (abs((x - 15.5) + (y - 16.0) * 0.78) < 0.75 and r > 0.52 and y < 14)
                    or (abs((x - 15.5) - (y - 16.0) * 0.85) < 0.72 and r > 0.54 and y > 17)
                    or (abs(y - 16.0 + math.sin(x * 0.7) * 0.8) < 0.65 and r > 0.60 and (x < 10 or x > 21))
                )
                if crack:
                    if beat >= 0.45 and r < 0.80:
                        c = core_pal[3 if beat >= 0.85 else (2 if beat >= 0.6 else 1)]
                    else:
                        c = socket_dk
                elif r >= 0.88:
                    c = rock_rim if (nx + ny < -0.2) else (rock_hi if nx + ny < 0.25 else rock_dark)
                elif lit >= 0.78:
                    c = rock_rim
                elif lit >= 0.56:
                    c = rock_hi
                elif lit >= 0.34:
                    c = rock_mid
                else:
                    c = rock_dark
                px[x, y] = c + (255,)

    # --- B. Recessed dark-iron octagonal collar & obsidian inner socket ---
    for y in range(8, 25):
        for x in range(8, 24):
            dx = abs(x - 15.5) / 6.8
            dy = abs(y - 16.2) / 7.2
            oct_d = max(dx, dy, (dx + dy) * 0.72)
            if oct_d <= 1.0:
                if oct_d >= 0.80:
                    # Stepped dark-iron inner bezel with crimson bounce on peaks
                    if oct_d < 0.89 and beat >= 0.55 and (x + y) % 2 == 0:
                        c = (156, 26, 40) if beat >= 0.85 else (98, 22, 34)
                    elif x - 15.5 + y - 16.2 < -1.5:
                        c = iron_hi
                    elif x - 15.5 + y - 16.2 < 2.0:
                        c = iron_mid
                    else:
                        c = iron_dk
                    px[x, y] = c + (255,)
                else:
                    # Obsidian cavity wall catching red core light
                    px[x, y] = ((52, 10, 24) if (beat >= 0.7 and oct_d > 0.68) else socket_dk) + (255,)

    # --- C. Red Pulsing Multi-Faceted Crystal Core inside window ---
    for y in range(10, 23):
        for x in range(10, 22):
            dx = (x - 15.5) / 4.8
            dy = (y - 16.2) / 5.4
            dia = abs(dx) + abs(dy)
            if dia <= 1.08:
                # Faceted gem shading: upper-left facet runs hotter
                facet_bias = -0.14 if (dx < 0 and dy < 0) else (0.10 if (dx > 0 and dy > 0) else 0.0)
                bayer = ((0, 2), (3, 1))[y & 1][x & 1] * 0.045 - 0.06
                energy = (1.0 - dia * 0.82) * (0.58 + 0.74 * beat) - facet_bias + bayer
                if energy >= 0.90 and beat >= 0.65:
                    c = core_pal[5]
                elif energy >= 0.74:
                    c = core_pal[4]
                elif energy >= 0.54:
                    c = core_pal[3]
                elif energy >= 0.34:
                    c = core_pal[2]
                elif energy >= 0.16:
                    c = core_pal[1]
                else:
                    c = core_pal[0]
                # Crisp white-gold central diamond facet spark on bright beats
                if beat >= 0.82 and abs(x - 15.5) <= 1.1 and abs(y - 16.0) <= 1.1:
                    c = core_pal[5]
                # Upper-left sharp crystal specular pip
                if x in (13, 14) and y == 13 and beat >= 0.25:
                    c = core_pal[5 if beat >= 0.5 else 4]
                px[x, y] = c + (255,)

    # Tiny vertical dark-iron cross-notch tips top/bottom (subtle relic lock)
    for x, y, c in (
        (15, 10, iron_hi), (16, 10, iron_mid), (15, 22, iron_mid), (16, 22, iron_dk),
        (10, 16, iron_hi), (21, 16, iron_dk),
    ):
        px[x, y] = c + (255,)

    # --- D. Forged Antique-Gold Corner Claw Clasps (4 bold diagonal brackets) ---
    # Each claw hooks cleanly OVER the volcanic rock edge so 3D depth pops immediately!
    def draw_claw(sx: int, sy: int):
        # Outer elbow knuckle, gripping arm hugging the shell, hooked tip pointing inward
        pts = [
            (sx * 9.0,  sy * 8.2,  "hi" if (sx < 0 or sy < 0) else "dk"),
            (sx * 8.2,  sy * 8.8,  "spec" if (sx < 0 and sy < 0) else "hi"),
            (sx * 9.4,  sy * 7.2,  "mid"),
            (sx * 7.4,  sy * 9.4,  "mid"),
            (sx * 8.6,  sy * 8.0,  "hi" if sy < 0 else "mid"),
            (sx * 8.0,  sy * 8.6,  "hi" if sx < 0 else "mid"),
            (sx * 7.0,  sy * 7.4,  "spec" if (sx < 0 and sy < 0) else "hi"),
            (sx * 6.2,  sy * 6.6,  "hi"),
            (sx * 5.4,  sy * 5.8,  "mid"),
            (sx * 5.0,  sy * 5.0,  "dk"),
            (sx * 8.0,  sy * 6.0,  "mid"),
            (sx * 6.0,  sy * 8.0,  "mid"),
            (sx * 8.8,  sy * 5.2,  "hi" if sy < 0 else "dk"),
            (sx * 5.2,  sy * 8.8,  "hi" if sx < 0 else "dk"),
        ]
        # Thicker 2px sculpted bevel around each claw
        for ox, oy, tone in pts:
            gx = int(round(15.5 + ox))
            gy = int(round(16.0 + oy))
            col = {"spec": gold_spec, "hi": gold_hi, "mid": gold_mid, "dk": gold_dk}[tone]
            if 0 <= gx < 32 and 0 <= gy < 32:
                px[gx, gy] = col + (255,)
                # subtle dark gold shadow pixel beneath/right of claw for cast shadow onto rock!
                if gx + 1 < 32 and gy + 1 < 32 and px[gx + 1, gy + 1][3] > 200 and sy > 0 and sx > 0:
                    pass
        # Small ruby rivet seated right in the elbow of each gold claw
        rx = int(round(15.5 + sx * 7.4))
        ry = int(round(16.0 + sy * 7.6))
        if 0 <= rx < 32 and 0 <= ry < 32:
            px[rx, ry] = (core_pal[3 if beat >= 0.7 else 2]) + (255,)

    for sx in (-1, 1):
        for sy in (-1, 1):
            draw_claw(sx, sy)

    # --- E. Top Crown Clasp & Bottom Finial Point ---
    crown = [
        (14, 3, gold_hi), (15, 3, gold_spec), (16, 3, gold_hi), (17, 3, gold_mid),
        (15, 2, gold_spec), (16, 2, gold_hi),
        (13, 4, gold_hi), (14, 4, gold_mid), (15, 4, gold_dk), (16, 4, gold_dk), (17, 4, gold_mid), (18, 4, gold_dk),
        (15, 4, core_pal[3 if beat >= 0.7 else 2]), (16, 4, core_pal[2]),
        (14, 5, gold_hi), (15, 5, gold_hi), (16, 5, gold_mid), (17, 5, gold_dk),
        (14, 6, gold_mid), (15, 6, gold_dk), (16, 6, gold_dk), (17, 6, gold_dk),
        # Bottom gold keystone tip
        (14, 26, gold_hi), (15, 26, gold_mid), (16, 26, gold_mid), (17, 26, gold_dk),
        (14, 27, gold_mid), (15, 27, gold_dk), (16, 27, gold_dk), (17, 27, gold_dk),
        (15, 28, gold_hi), (16, 28, gold_dk),
        (15, 29, gold_mid),
    ]
    for x, y, c in crown:
        px[x, y] = c + (255,)

    # Cast tiny crisp shadow directly underneath inner upper gold bevel onto rock
    for x in (13, 14, 17, 18):
        if px[x, 7][3] > 200:
            px[x, 7] = socket_dk + (255,)

    # Corner ember glints around peak heartbeat frames (detached crisp pixel sparks!)
    if beat >= 0.75:
        spark_col = (255, 246, 194, 255)
        ray_col = (255, 96, 56, 255)
        for cx, cy in ((27, 5), (4, 26)):
            px[cx, cy] = spark_col
            if cx + 1 < 32: px[cx + 1, cy] = ray_col
            if cx - 1 >= 0: px[cx - 1, cy] = ray_col
            if cy + 1 < 32: px[cx, cy + 1] = ray_col
            if cy - 1 >= 0: px[cx, cy - 1] = ray_col
    elif beat >= 0.45:
        px[27, 5] = (255, 168, 72, 255)
        px[4, 26] = (255, 118, 52, 255)

    return color_tinted_outline(im, (14, 8, 18))


def build_assets() -> tuple[list[Image.Image], Image.Image]:
    # 2-beat heartbeat: rest -> rise -> BEAT1 -> dip -> PEAK BEAT2 -> decay -> rest
    beats = [0.16, 0.48, 0.88, 0.34, 1.00, 0.66, 0.36, 0.20]
    frames = [render_core_frame(b) for b in beats]
    strip = Image.new("RGBA", (32, 256), (0, 0, 0, 0))
    for i, f in enumerate(frames):
        strip.paste(f, (0, i * 32))
    strip.save(CORE_OUT)
    MCMETA_OUT.write_text(json.dumps({
        "animation": {
            "frametime": 3,
            "interpolate": False,
        }
    }, indent=2) + "\n", encoding="utf-8")
    MODEL_OUT.write_text(json.dumps({
        "parent": "minecraft:item/generated",
        "textures": {
            "layer0": "solarion:item/furnace_heart_core",
        },
    }, indent=2) + "\n", encoding="utf-8")

    # Sanity stats
    arr = np.array(frames[4])
    uniq = len({(int(r), int(g), int(b)) for r, g, b in arr[arr[:, :, 3] > 200][:, :3]})
    print(f"Wrote {MODEL_OUT.name} (minecraft:item/generated 2D)")
    print(f"Wrote {CORE_OUT.name} (32x256, 8 frames, peak colors={uniq}) & {MCMETA_OUT.name}")
    return frames, strip


# ===========================================================================
# 2. Studio Preview Sheet (8x/4x, 1x GUI F0 vs F4, Held/Ground/Far, 8 Frames)
# ===========================================================================
def rx_m(rad: float) -> np.ndarray:
    c, s = math.cos(rad), math.sin(rad)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]], dtype=np.float64)


def ry_m(rad: float) -> np.ndarray:
    c, s = math.cos(rad), math.sin(rad)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]], dtype=np.float64)


def solid_box(ox, oy, oz, sx, sy, sz, col):
    x0, x1 = ox, ox + sx
    y0, y1 = oy, oy + sy
    z0, z1 = oz, oz + sz
    rgb = np.array(col, dtype=np.float64)
    out = []
    for verts, nrm in [
        ([(x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0)], (0, 1, 0)),
        ([(x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1)], (0, -1, 0)),
        ([(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)], (1, 0, 0)),
        ([(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)], (0, 0, -1)),
        ([(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)], (-1, 0, 0)),
        ([(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)], (0, 0, 1)),
    ]:
        out.append((np.array(verts), rgb, np.array(nrm)))
    return out


def extrude_item_2d(im: Image.Image, center, scale: float, yaw_deg: float, pitch_deg: float):
    arr = np.array(im)
    R = ry_m(math.radians(yaw_deg)) @ rx_m(math.radians(pitch_deg))
    c = np.array(center, dtype=np.float64)
    ps = scale / 32.0
    th = max(ps * 1.6, 0.028)
    quads = []
    for y in range(32):
        for x in range(32):
            if arr[y, x, 3] < 180:
                continue
            rgb = arr[y, x, :3].astype(np.float64)
            lx = (x - 15.5) * ps
            ly = (15.5 - y) * ps
            pf = np.array([
                [lx - ps * 0.5, ly + ps * 0.5, -th * 0.5],
                [lx + ps * 0.5, ly + ps * 0.5, -th * 0.5],
                [lx + ps * 0.5, ly - ps * 0.5, -th * 0.5],
                [lx - ps * 0.5, ly - ps * 0.5, -th * 0.5],
            ])
            pb = pf.copy()
            pb[:, 2] = th * 0.5
            quads.append(((R @ pf.T).T + c, rgb, R @ np.array([0, 0, -1.0])))
            quads.append(((R @ pb.T).T + c, rgb * 0.88, R @ np.array([0, 0, 1.0])))
    return quads


def rasterize(quads, w: int, h: int, yaw_deg: float, pitch_deg: float, ppb: float, target=(0.0, 0.0, 0.0)):
    img = np.zeros((h, w, 3), dtype=np.float64)
    gy = np.linspace(0.0, 1.0, h)[:, None]
    for c, (bt, bb) in enumerate(((30, 16), (24, 14), (38, 22))):
        img[:, :, c] = bt * (1.0 - gy) + bb * gy
    zbuf = np.full((h, w), -1e18, dtype=np.float64)
    ctr = np.array(target, dtype=np.float64)
    cam_R = rx_m(-math.radians(pitch_deg)) @ ry_m(math.radians(yaw_deg))
    ld = np.array([0.4, 0.6, -0.7]); ld /= np.linalg.norm(ld)
    for wv, rgb, wn in quads:
        cv = (cam_R @ (wv - ctr).T).T
        sx = -cv[:, 0] * ppb + w * 0.5
        sy = -cv[:, 1] * ppb + h * 0.5
        sz = -cv[:, 2]
        shade = 0.72 + 0.30 * max(0.0, float(np.dot(wn, ld)))
        col = np.clip(rgb * shade, 0, 255)
        for i0, i1, i2 in ((0, 1, 2), (0, 2, 3)):
            x0, y0, z0 = sx[i0], sy[i0], sz[i0]
            x1, y1, z1 = sx[i1], sy[i1], sz[i1]
            x2, y2, z2 = sx[i2], sy[i2], sz[i2]
            denom = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
            if abs(denom) < 1e-8:
                continue
            bx0 = max(0, int(math.floor(min(x0, x1, x2))))
            bx1 = min(w - 1, int(math.ceil(max(x0, x1, x2))))
            by0 = max(0, int(math.floor(min(y0, y1, y2))))
            by1 = min(h - 1, int(math.ceil(max(y0, y1, y2))))
            if bx0 > bx1 or by0 > by1:
                continue
            yy, xx = np.mgrid[by0:by1 + 1, bx0:bx1 + 1]
            a = ((y1 - y2) * (xx + 0.5 - x2) + (x2 - x1) * (yy + 0.5 - y2)) / denom
            b = ((y2 - y0) * (xx + 0.5 - x2) + (x0 - x2) * (yy + 0.5 - y2)) / denom
            c = 1.0 - a - b
            mask = (a >= -1e-4) & (b >= -1e-4) & (c >= -1e-4)
            if not np.any(mask):
                continue
            zz = a * z0 + b * z1 + c * z2
            vis = mask & (zz > zbuf[by0:by1 + 1, bx0:bx1 + 1])
            if not np.any(vis):
                continue
            zbuf[by0:by1 + 1, bx0:bx1 + 1][vis] = zz[vis]
            img[by0:by1 + 1, bx0:bx1 + 1][vis] = col
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), "RGB")


def get_font(size: int):
    for fp in ("C:/Windows/Fonts/meiryo.ttc", "C:/Windows/Fonts/YuGothM.ttc", "C:/Windows/Fonts/arial.ttf"):
        if Path(fp).exists():
            return ImageFont.truetype(fp, size)
    return ImageFont.load_default()


def render_preview(frames: list[Image.Image]) -> None:
    peak = frames[4]
    rest = frames[0]
    sheet = Image.new("RGB", (1280, 620), (14, 11, 20))
    draw = ImageDraw.Draw(sheet)
    tf, hf, lf = get_font(20), get_font(13), get_font(11)
    draw.text((16, 12), "炉の心核 (furnace_heart_core) — 2Dモデル (minecraft:item/generated, 32x256・8フレーム脈動)",
              font=tf, fill=(248, 224, 174))

    # Left: 8x zoomed Peak Frame (256x256)
    draw.rectangle([16, 52, 292, 328], fill=(26, 22, 34), outline=(88, 72, 108))
    z8 = peak.resize((256, 256), Image.Resampling.NEAREST)
    sheet.paste(z8, (26, 62), z8)
    draw.text((18, 334), "ピーク (F4) 8倍拡大", font=hf, fill=(238, 214, 164))

    # Middle-left: 4x zoom + 1x GUI slots (F0 rest vs F4 peak)
    draw.rectangle([308, 52, 506, 328], fill=(26, 22, 34), outline=(88, 72, 108))
    z4 = peak.resize((128, 128), Image.Resampling.NEAREST)
    sheet.paste(z4, (343, 66), z4)
    for label, frm, sx in (("F0 休止", rest, 338), ("F4 ピーク", peak, 424)):
        draw.rectangle([sx - 4, 224, sx + 36, 264], fill=(139, 139, 139), outline=(42, 42, 48))
        draw.rectangle([sx - 2, 226, sx + 34, 262], fill=(56, 56, 62))
        sheet.paste(frm, (sx, 228), frm)
        draw.text((sx - 6, 272), label, font=lf, fill=(230, 216, 192))
    draw.text((310, 334), "4倍拡大・インベントリ1倍比較", font=hf, fill=(238, 214, 164))

    # Right: Extruded 2D item previews (1st-person / 3rd-person / Ground / Far)
    human_q = (
        solid_box(-0.24, 1.40, -0.24, 0.48, 0.48, 0.48, (226, 186, 158))
        + solid_box(-0.24, 0.68, -0.12, 0.48, 0.72, 0.24, (74, 114, 152))
        + solid_box(-0.48, 0.68, -0.12, 0.24, 0.72, 0.24, (92, 134, 170))
        + solid_box(0.24, 0.68, -0.12, 0.24, 0.72, 0.24, (92, 134, 170))
        + solid_box(-0.24, 0.0, -0.12, 0.24, 0.68, 0.24, (56, 62, 98))
        + solid_box(0.0, 0.0, -0.12, 0.24, 0.68, 0.24, (56, 62, 98))
        + solid_box(-0.25, 1.72, -0.25, 0.50, 0.16, 0.50, (62, 48, 42))
    )
    tp_q = human_q + extrude_item_2d(peak, (-0.38, 0.78, -0.32), 0.52, -24.0, -14.0)
    fp_q = solid_box(0.32, -0.78, -0.04, 0.28, 0.62, 0.28, (92, 134, 170)) + extrude_item_2d(peak, (0.24, -0.14, -0.52), 0.56, 22.0, 8.0)
    gr_q = solid_box(-0.5, 0.0, -0.5, 1.0, 0.52, 1.0, (54, 48, 58)) + solid_box(-0.5, 0.52, -0.5, 1.0, 0.06, 1.0, (78, 66, 82)) + extrude_item_2d(peak, (0.0, 0.90, 0.0), 0.54, 28.0, 0.0)

    panels = [
        ("一人称 (1ST)", rasterize(fp_q, 176, 134, 0.0, 4.0, 150.0, (0.20, -0.24, -0.35)), 524, 52),
        ("三人称 (3RD)", rasterize(tp_q, 176, 134, -30.0, 10.0, 56.0, (-0.06, 0.92, 0.0)), 712, 52),
        ("地面 (GROUND)", rasterize(gr_q, 176, 134, 18.0, 22.0, 96.0, (0.0, 0.70, 0.0)), 900, 52),
        ("遠距離 (FAR)", rasterize(gr_q, 176, 134, 22.0, 18.0, 42.0, (0.0, 0.68, 0.0)), 1088, 52),
    ]
    for label, img, x, y in panels:
        sheet.paste(img, (x, y))
        draw.text((x + 4, y + 140), label, font=hf, fill=(238, 214, 164))

    # Notes box
    draw.rectangle([524, 226, 1264, 328], fill=(22, 18, 30), outline=(74, 62, 98))
    notes = [
        "・登録ID・言語キー・テストの 32×256 サイズ要件を維持（minecraft:item/generated）。",
        "・黒い玄武岩の岩殻＋脈動亀裂＋赤く脈打つ多面炉心＋四隅のアンティーク金鉤爪留め具＋ルビー鋲。",
        "・炉心の残り火（furnace_return：八角溶鉱炉檻＋交差刃）とは別シルエットで一目で識別可能。",
        "・frametime: 3 / interpolate: false の2段心拍アニメーション（F0〜F7）。3D化はやること2以降の装備で実施。",
    ]
    for idx, line in enumerate(notes):
        draw.text((540, 238 + idx * 21), line, font=lf, fill=(228, 220, 206))

    # Bottom: all 8 frames (4x zoom = 128x128) side by side
    draw.text((16, 376), "脈動アニメーション 全8フレーム一覧（4倍拡大 — ドクン・ドクンの2段心拍）",
              font=hf, fill=(252, 198, 152))
    beats_lbl = ["F0 休止", "F1 上昇", "F2 第1拍", "F3 沈み", "F4 第2拍", "F5 余韻", "F6 減衰", "F7 休息"]
    for i, (f, lbl) in enumerate(zip(frames, beats_lbl)):
        fx = 16 + i * 156
        fy = 406
        draw.rectangle([fx, fy, fx + 144, fy + 178], fill=(24, 20, 34), outline=(72, 60, 92))
        zf = f.resize((128, 128), Image.Resampling.NEAREST)
        sheet.paste(zf, (fx + 8, fy + 8), zf)
        draw.text((fx + 10, fy + 146), lbl, font=lf, fill=(242, 206, 162))

    out = PREVIEW_DIR / "furnace_heart_core_preview.png"
    sheet.save(out)
    print(f"Saved {out}")


def main() -> None:
    frames, _ = build_assets()
    render_preview(frames)


if __name__ == "__main__":
    main()
