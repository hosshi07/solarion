#!/usr/bin/env python3
"""Generate animated Hymetius item, Starman, Outer Fish, and Gitogremitok textures + 3D preview sheet."""
from __future__ import annotations

import json
import math
import random
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
TEX_ITEM = ROOT / "src/main/resources/assets/solarion/textures/item"
TEX_ENT = ROOT / "src/main/resources/assets/solarion/textures/entity"
PREV_BUILD = ROOT / "build/astral_cavern_previews"
PREV_ART = Path(r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc\astral_cavern_previews")

for d in (TEX_ITEM, TEX_ENT, PREV_BUILD, PREV_ART):
    d.mkdir(parents=True, exist_ok=True)


def clamp(v: float, lo: float = 0.0, hi: float = 255.0) -> int:
    return int(max(lo, min(hi, round(v))))


def make_hymetius():
    """32x32 x 16-frame swirling black-and-blue nebula cluster."""
    frames = 16
    sheet = Image.new("RGBA", (32, 32 * frames), (0, 0, 0, 0))
    rng = random.Random(2027)
    stars = [(rng.uniform(0, 6.28), rng.uniform(3.5, 11.5), rng.uniform(0.0, 6.28), rng.random()) for _ in range(18)]

    for fi in range(frames):
        phase = (fi / frames) * math.tau
        img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        px = img.load()
        for y in range(32):
            for x in range(32):
                dx = x - 15.5
                dy = y - 15.5
                r = math.hypot(dx, dy)
                ang = math.atan2(dy, dx)
                # Irregular organic nebula silhouette
                edge = 11.4 + 1.8 * math.sin(ang * 3 + phase) + 1.1 * math.cos(ang * 5 - phase)
                if r > edge:
                    # Subtle wispy blue aura
                    if r < edge + 2.2:
                        a = clamp((1.0 - (r - edge) / 2.2) * 110)
                        px[x, y] = (38, 96, 215, a)
                    continue
                swirl = math.sin(r * 0.65 - ang * 2.0 + phase) * 0.5 + 0.5
                core = max(0.0, 1.0 - r / edge)
                rib = math.pow(swirl, 2.2) * (0.45 + 0.55 * core)
                # Deep obsidian-black void blended with royal indigo & luminous cyan-blue nebula wisps
                red = clamp(6 + rib * 28 + (1.0 - core) * 8)
                green = clamp(10 + rib * 98 + core * 28)
                blue = clamp(24 + rib * 195 + core * 72)
                if r > edge - 1.2:
                    red, green, blue = clamp(red * 0.45), clamp(green * 0.55), clamp(blue * 0.85)
                px[x, y] = (red, green, blue, 255)

        # Twinkling embedded stars drifting gently around core
        for base_a, rad, sp, kind in stars:
            a = base_a + phase * (0.5 if kind > 0.5 else -0.5)
            tw = 0.45 + 0.55 * (math.sin(phase + sp) * 0.5 + 0.5)
            sx = int(round(15.5 + math.cos(a) * rad))
            sy = int(round(15.5 + math.sin(a) * rad))
            if 0 <= sx < 32 and 0 <= sy < 32 and px[sx, sy][3] > 200:
                if kind > 0.72:
                    c = (clamp(210 * tw), clamp(240 * tw), 255, 255)
                else:
                    c = (clamp(90 * tw), clamp(175 * tw), 255, 255)
                px[sx, sy] = c
        sheet.alpha_composite(img, (0, fi * 32))

    sheet.save(TEX_ITEM / "hymetius.png")
    (TEX_ITEM / "hymetius.png.mcmeta").write_text(
        json.dumps({"animation": {"frametime": 3, "interpolate": True}}, indent=2) + "\n",
        encoding="utf-8",
    )


def paint_box(base: Image.Image, glow: Image.Image | None, u: int, v: int, w: int, h: int, d_len: int, fn):
    w_i, h_i, d_i = max(1, int(round(w))), max(1, int(round(h))), max(1, int(round(d_len)))
    rects = [
        (u + d_i, v, u + d_i + w_i, v + d_i),
        (u + d_i + w_i, v, u + d_i + 2 * w_i, v + d_i),
        (u, v + d_i, u + d_i, v + d_i + h_i),
        (u + d_i, v + d_i, u + d_i + w_i, v + d_i + h_i),
        (u + d_i + w_i, v + d_i, u + 2 * d_i + w_i, v + d_i + h_i),
        (u + 2 * d_i + w_i, v + d_i, u + 2 * d_i + 2 * w_i, v + d_i + h_i),
    ]
    for x0, y0, x1, y1 in rects:
        for y in range(max(0, y0), min(base.height, y1)):
            for x in range(max(0, x0), min(base.width, x1)):
                c, gc = fn(x, y, x - x0, y - y0, x1 - x0, y1 - y0)
                base.putpixel((x, y), c)
                if glow is not None and gc is not None:
                    glow.putpixel((x, y), gc)


def make_starman():
    """128x128 seamless cosmic nebula silhouette + 4-frame twinkling starfield glow layers."""
    base = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    rng = random.Random(5101)
    boxes = [
        (0, 0, 8, 8, 8),      # head
        (0, 32, 8, 12, 4),    # body
        (32, 32, 4, 13, 4),   # right_arm
        (48, 32, 4, 13, 4),   # left_arm
        (0, 64, 4, 12, 4),    # right_leg
        (20, 64, 4, 12, 4),   # left_leg
    ]
    for u, v, w, h, d_len in boxes:
        def nebula(x, y, lx, ly, bw, bh):
            neb = math.sin(x * 0.28 + y * 0.22) * math.cos(y * 0.31 - x * 0.17)
            neb2 = math.sin((x + y) * 0.15)
            val = neb * 0.6 + neb2 * 0.4
            r = clamp(12 + max(0, val) * 44)
            g = clamp(14 + max(0, val) * 58 + (1 if val < -0.3 else 0) * 14)
            b = clamp(32 + (val * 0.5 + 0.5) * 86)
            return ((r, g, b, 255), None)
        paint_box(base, None, u, v, w, h, d_len, nebula)
    base.save(TEX_ENT / "starman.png")

    # 4 animated twinkling starfield overlay frames
    star_points = []
    for _ in range(95):
        bx, by, bw, bh, bd = rng.choice(boxes)
        rx = rng.randint(bx, bx + 2 * bd + 2 * bw - 1)
        ry = rng.randint(by, by + bd + bh - 1)
        phase = rng.uniform(0, math.tau)
        kind = rng.choice([(255, 252, 232), (125, 228, 255), (195, 150, 255), (255, 220, 140)])
        star_points.append((rx, ry, phase, kind))

    for fi in range(4):
        glow = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
        t = (fi / 4.0) * math.tau
        for sx, sy, ph, col in star_points:
            if 0 <= sx < 128 and 0 <= sy < 128 and base.getpixel((sx, sy))[3] > 200:
                bright = 0.28 + 0.72 * (math.sin(t + ph) * 0.5 + 0.5)
                if bright > 0.38:
                    glow.putpixel((sx, sy), (col[0], col[1], col[2], clamp(bright * 255)))
        glow.save(TEX_ENT / f"starman_glow_{fi}.png")


def make_outer_fish():
    """128x128 bioluminescent cosmic fish w/ constellation scales & glowing fins."""
    base = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    glow = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    rng = random.Random(6202)

    def body_fn(x, y, lx, ly, bw, bh):
        t = ly / max(1, bh - 1)
        # Deep midnight-sapphire back -> luminous teal-cyan belly
        r = clamp(18 + t * 48)
        g = clamp(62 + t * 145)
        b = clamp(138 + t * 105)
        scale_pat = ((lx + ly) % 3 == 0)
        if scale_pat:
            r, g, b = clamp(r * 1.15), clamp(g * 1.18), clamp(b * 1.1)
        gc = None
        if rng.random() < 0.08 or (lx in (2, bw - 3) and ly == bh // 2):
            gc = (165, 245, 255, 235)
        return ((r, g, b, 255), gc)

    def fin_fn(x, y, lx, ly, bw, bh):
        t = lx / max(1, bw - 1)
        r = clamp(42 + t * 92)
        g = clamp(165 + t * 75)
        b = clamp(238 + t * 17)
        a = 245 if (lx + ly) % 4 != 0 else 210
        gc = (128, 236, 255, 200) if (ly % 2 == 0 or t > 0.65) else None
        return ((r, g, b, a), gc)

    paint_box(base, glow, 0, 0, 6, 7, 11, body_fn)
    paint_box(base, glow, 36, 0, 4, 5, 3, body_fn)
    paint_box(base, glow, 54, 0, 3, 3, 2, body_fn)
    paint_box(base, glow, 0, 26, 1, 6, 9, fin_fn)
    paint_box(base, glow, 24, 26, 7, 1, 5, fin_fn)
    paint_box(base, glow, 24, 36, 7, 1, 5, fin_fn)
    paint_box(base, glow, 0, 44, 4, 4, 6, body_fn)
    paint_box(base, glow, 24, 44, 1, 6, 8, fin_fn)
    paint_box(base, glow, 44, 44, 1, 6, 8, fin_fn)
    # Bright glowing eyes on snout sides
    glow.putpixel((37, 4), (255, 248, 190, 255))
    glow.putpixel((44, 4), (255, 248, 190, 255))
    base.save(TEX_ENT / "outer_fish.png")
    glow.save(TEX_ENT / "outer_fish_glow.png")


def make_gitogremitok():
    """256x256 towering navy knight armor + pale-blue soul flames + cosmic galaxy greatsword."""
    base = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    glow = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    rng = random.Random(7303)

    def armor_fn(x, y, lx, ly, bw, bh):
        e = min(lx, ly, bw - 1 - lx, bh - 1 - ly)
        # Deep indigo-navy plate armor with pale silver-blue bevels
        if e == 0:
            c = (12, 16, 36, 255)
        elif e == 1 and (lx == 1 or ly == 1):
            c = (56, 82, 138, 255)
        else:
            n = (rng.random() - 0.5) * 14
            c = (clamp(22 + n), clamp(34 + n), clamp(72 + n * 1.4), 255)
        gc = None
        if e == 1 and (lx == bw // 2 or ly == bh // 2):
            gc = (118, 212, 255, 160)
        return (c, gc)

    def flame_fn(x, y, lx, ly, bw, bh):
        t = 1.0 - (ly / max(1, bh - 1))
        r = clamp(92 + t * 145)
        g = clamp(188 + t * 65)
        b = 255
        return ((r, g, b, 255), (r, g, b, 240))

    def cape_fn(x, y, lx, ly, bw, bh):
        t = ly / max(1, bh - 1)
        r = clamp(14 + t * 12)
        g = clamp(22 + t * 24)
        b = clamp(56 + t * 38)
        gc = (110, 205, 255, 150) if (lx in (0, bw - 1) and ly % 3 == 0) else None
        return ((r, g, b, 255), gc)

    def cosmic_blade_fn(x, y, lx, ly, bw, bh):
        # Deep-space galaxy blade filled with vibrant blue/indigo nebulae and twinkling white stars
        swirl = math.sin(x * 0.35 + y * 0.25) * math.cos(y * 0.28 - x * 0.18)
        r = clamp(18 + max(0, swirl) * 85)
        g = clamp(26 + (swirl * 0.5 + 0.5) * 135)
        b = clamp(72 + (swirl * 0.5 + 0.5) * 175)
        gc = None
        if rng.random() < 0.13:
            star = rng.choice([(255, 255, 245, 255), (150, 232, 255, 255), (215, 168, 255, 240)])
            r, g, b = star[0], star[1], star[2]
            gc = star
        elif lx == 0 or lx == bw - 1:
            r, g, b = 128, 218, 255
            gc = (128, 218, 255, 220)
        return ((r, g, b, 255), gc)

    # Helm + crests/horns
    paint_box(base, glow, 0, 0, 10, 10, 10, armor_fn)
    paint_box(base, glow, 44, 0, 2, 5, 11, flame_fn)
    paint_box(base, glow, 74, 0, 3, 5, 3, flame_fn)
    # Torso, tassets, glowing core vent
    paint_box(base, glow, 0, 32, 15, 15, 9, armor_fn)
    paint_box(base, glow, 48, 32, 16, 6, 10, armor_fn)
    paint_box(base, glow, 0, 62, 9, 7, 1, flame_fn)
    # Cape
    paint_box(base, glow, 0, 96, 16, 22, 2, cape_fn)
    # Arms, pauldrons, flame plumes
    for vy in (96, 128):
        paint_box(base, glow, 40, vy, 7, 17, 7, armor_fn)
        paint_box(base, glow, 70, vy, 9, 7, 9, armor_fn)
        paint_box(base, glow, 108, vy, 5, 6, 5, flame_fn)
    # Legs & greaves
    paint_box(base, glow, 0, 160, 7, 16, 7, armor_fn)
    paint_box(base, glow, 30, 160, 7, 6, 8, armor_fn)
    # Colossal cosmic greatsword
    paint_box(base, glow, 128, 0, 3, 3, 3, flame_fn)
    paint_box(base, glow, 128, 10, 2, 2, 9, armor_fn)
    paint_box(base, glow, 128, 24, 10, 6, 3, armor_fn)
    paint_box(base, glow, 160, 0, 6, 3, 28, cosmic_blade_fn)
    paint_box(base, glow, 160, 36, 4, 2, 8, cosmic_blade_fn)

    # Helm visor glowing pale-blue slit
    for vx in range(12, 18):
        glow.putpixel((vx, 14), (165, 242, 255, 255))
        glow.putpixel((vx, 15), (96, 196, 255, 255))

    base.save(TEX_ENT / "gitogremitok.png")
    glow.save(TEX_ENT / "gitogremitok_glow.png")


def iso_boxes(img: Image.Image, boxes, cx: int, cy: int, scale: float, yaw_deg: float, pitch_deg: float = 16.0):
    draw = ImageDraw.Draw(img)
    yaw, pitch = math.radians(yaw_deg), math.radians(pitch_deg)
    cyw, syw = math.cos(yaw), math.sin(yaw)
    cp, sp = math.cos(pitch), math.sin(pitch)

    def proj(x, y, z):
        x1 = x * cyw - z * syw
        z1 = x * syw + z * cyw
        y2 = y * cp - z1 * sp
        z2 = y * sp + z1 * cp
        return (cx + x1 * scale, cy - y2 * scale, z2)

    faces = []
    for (x0, y0, z0, dx, dy, dz, color, stars) in boxes:
        x1, y1, z1 = x0 + dx, y0 + dy, z0 + dz
        quads = [
            ([(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], 1.15),
            ([(x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)], 1.0),
            ([(x1, y0, z0), (x0, y0, z0), (x0, y1, z0), (x1, y1, z0)], 0.72),
            ([(x1, y0, z1), (x1, y0, z0), (x1, y1, z0), (x1, y1, z1)], 0.84),
            ([(x0, y0, z0), (x0, y0, z1), (x0, y1, z1), (x0, y1, z0)], 0.68),
        ]
        for pts3, shade in quads:
            pts2 = [proj(*p) for p in pts3]
            depth = sum(p[2] for p in pts2) / 4.0
            c = (clamp(color[0] * shade), clamp(color[1] * shade), clamp(color[2] * shade), 255)
            out = (clamp(c[0] * 0.45), clamp(c[1] * 0.45), clamp(c[2] * 0.45), 255)
            faces.append((depth, [(p[0], p[1]) for p in pts2], c, out, stars, pts3))
    faces.sort(key=lambda f: f[0])
    rng = random.Random(909)
    for _, pts, c, out, stars, _ in faces:
        draw.polygon(pts, fill=c, outline=out)
        if stars:
            xs = [p[0] for p in pts]
            ys = [p[1] for p in pts]
            mnx, mxx, mny, mxy = int(min(xs)), int(max(xs)), int(min(ys)), int(max(ys))
            for _ in range(stars):
                px = rng.randint(mnx, max(mnx, mxx))
                py = rng.randint(mny, max(mny, mxy))
                draw.point((px, py), fill=rng.choice([(255, 255, 240, 255), (125, 232, 255, 255)]))


def render_preview():
    canvas = Image.new("RGBA", (1260, 620), (10, 12, 24, 255))
    d = ImageDraw.Draw(canvas)
    for gx in range(0, 1260, 40):
        d.line((gx, 0, gx, 620), fill=(18, 22, 42, 255))
    for gy in range(0, 620, 40):
        d.line((0, gy, 1260, gy), fill=(18, 22, 42, 255))

    def card(x0, y0, x1, y1, title):
        d.rounded_rectangle((x0, y0, x1, y1), radius=10, fill=(18, 22, 40, 240), outline=(72, 102, 168, 255), width=2)
        d.text((x0 + 14, y0 + 10), title, fill=(224, 238, 255, 255))

    card(20, 20, 390, 340, "Starman (Front / Side / Back)")
    card(410, 20, 780, 340, "Outer Fish (Front / Side / Back)")
    card(800, 20, 1240, 340, "Gitogremitok (Front / Side / Back)")
    card(20, 360, 1240, 600, "Hymetius (Animated Nebula Material) & Texture Atlases")

    NEB = (24, 28, 72)
    starman = [
        (-4, 12, -4, 8, 8, 8, NEB, 14),
        (-4, 0, -2.2, 8, 12, 4.4, NEB, 16),
        (-7.5, -1, -1.8, 3.5, 13, 3.6, NEB, 8),
        (4, -1, -1.8, 3.5, 13, 3.6, NEB, 8),
        (-4, -12, -1.9, 3.8, 12, 3.8, NEB, 8),
        (0.2, -12, -1.9, 3.8, 12, 3.8, NEB, 8),
    ]
    for i, yaw in enumerate((15, -75, 165)):
        iso_boxes(canvas, starman, 95 + i * 110, 195, 5.2, yaw)

    FISH_B = (38, 124, 205)
    FISH_F = (98, 212, 255)
    fish = [
        (-3, -3.5, -5.5, 6, 7, 11, FISH_B, 8),
        (-2.2, -2.5, -8.5, 4.4, 5, 3, FISH_B, 4),
        (-1.4, -1.6, -10.2, 2.8, 3.2, 1.8, FISH_B, 2),
        (-0.5, 3.2, -2.0, 1, 3.8, 7.5, FISH_F, 4),
        (-0.4, 7.0, 0.5, 0.8, 2.6, 5.5, FISH_F, 3),
        (2.8, -1.0, -3.9, 5, 1, 4.8, FISH_F, 4),
        (7.8, -0.9, -3.0, 3.2, 0.8, 3.2, FISH_F, 2),
        (-7.8, -1.0, -3.9, 5, 1, 4.8, FISH_F, 4),
        (-11.0, -0.9, -3.0, 3.2, 0.8, 3.2, FISH_F, 2),
        (-1.8, -2.2, 5.5, 3.6, 4.4, 5.5, FISH_B, 4),
        (-0.55, 0.3, 10.7, 1.1, 4.2, 5.0, FISH_F, 3),
        (-0.45, 4.5, 13.9, 0.9, 3.2, 4.6, FISH_F, 2),
        (-0.55, -4.5, 10.7, 1.1, 4.2, 5.0, FISH_F, 3),
        (-0.45, -7.7, 13.9, 0.9, 3.2, 4.6, FISH_F, 2),
    ]
    for i, yaw in enumerate((-18, -88, 155)):
        iso_boxes(canvas, fish, 485 + i * 110, 195, 5.0, yaw)

    NAVY = (28, 42, 88)
    FLAME = (138, 224, 255)
    COSMIC = (38, 56, 138)
    gito = [
        (-5, 15, -5, 10, 10, 10, NAVY, 2),
        # Tapered 3-tier flame helm crest
        (-1.2, 25, -4.4, 2.4, 3.0, 9.5, FLAME, 2),
        (-0.8, 28, -2.2, 1.6, 2.8, 8.2, FLAME, 1),
        (-0.5, 30.8, 0.5, 1.0, 2.4, 6.0, FLAME, 1),
        # Swept knight horns
        (-7.2, 22.5, -1.0, 2.4, 4.0, 2.4, FLAME, 1),
        (-8.4, 25.0, 0.0, 1.8, 3.2, 1.8, FLAME, 1),
        (4.8, 22.5, -1.0, 2.4, 4.0, 2.4, FLAME, 1),
        (6.6, 25.0, 0.0, 1.8, 3.2, 1.8, FLAME, 1),
        # Cuirass + chest core vent (+Z front)
        (-7.5, 0, -4.5, 15, 15, 9, NAVY, 3),
        (-4.5, 4, 4.5, 9, 7, 1, FLAME, 4),
        (-8.2, -5, -5, 16.4, 6, 10, NAVY, 2),
        # Cape (-Z back)
        (-8, -7, -6.2, 16, 22, 1.5, (18, 26, 62), 3),
        (-14, -2, -3.5, 6.5, 16.5, 7, NAVY, 1),
        (-15.5, 10, -4.5, 8.5, 6.5, 9, NAVY, 1),
        (-13.9, 16.5, -2.8, 5.2, 2.8, 5.2, FLAME, 2),
        (-13.3, 19.3, -1.6, 3.6, 3.2, 3.8, FLAME, 1),
        (-12.6, 22.5, -0.4, 2.0, 2.8, 2.2, FLAME, 1),
        (7.5, -2, -3.5, 6.5, 16.5, 7, NAVY, 1),
        (7.0, 10, -4.5, 8.5, 6.5, 9, NAVY, 1),
        (8.7, 16.5, -2.8, 5.2, 2.8, 5.2, FLAME, 2),
        (9.7, 19.3, -1.6, 3.6, 3.2, 3.8, FLAME, 1),
        (10.6, 22.5, -0.4, 2.0, 2.8, 2.2, FLAME, 1),
        (-7.2, -21, -3.3, 6.6, 16, 6.6, NAVY, 1),
        (0.6, -21, -3.3, 6.6, 16, 6.6, NAVY, 1),
        # Broad colossal cosmic greatsword extending forward (+Z)
        (-16.0, -4, 6, 6.0, 2.8, 28, COSMIC, 28),
        (-14.8, -3.7, 34, 3.6, 2.2, 8, COSMIC, 8),
        (-18.2, -5.5, 3.5, 10.4, 6.0, 2.8, NAVY, 2),
    ]
    for i, yaw in enumerate((18, -82, 162)):
        iso_boxes(canvas, gito, 895 + i * 130, 198, 3.0, yaw, 14.0)

    # Hymetius frames strip
    h_sheet = Image.open(TEX_ITEM / "hymetius.png").convert("RGBA")
    for fi in range(4):
        crop = h_sheet.crop((0, fi * 96, 32, fi * 96 + 32)).resize((96, 96), Image.Resampling.NEAREST)
        canvas.alpha_composite(crop, (50 + fi * 110, 422))
        d.rectangle((49 + fi * 110, 421, 146 + fi * 110, 518), outline=(72, 128, 225, 255))
        d.text((50 + fi * 110, 526), f"Hymetius f{fi*3}", fill=(195, 224, 255, 255))

    # Entity atlases
    for i, (label, path) in enumerate([
        ("starman.png", TEX_ENT / "starman.png"),
        ("starman_glow_0", TEX_ENT / "starman_glow_0.png"),
        ("outer_fish.png", TEX_ENT / "outer_fish.png"),
        ("gitogremitok.png", TEX_ENT / "gitogremitok.png"),
    ]):
        sx = 525 + i * 175
        img = Image.open(path).convert("RGBA").resize((136, 136), Image.Resampling.NEAREST)
        canvas.alpha_composite(img, (sx, 405))
        d.rectangle((sx - 1, 404, sx + 136, 541), outline=(72, 102, 168, 255))
        d.text((sx, 549), label, fill=(195, 224, 255, 255))

    for out in (PREV_BUILD, PREV_ART):
        canvas.save(out / "astral_entities_preview.png")
    print("Saved astral_entities_preview.png to build and artifacts directories.")


def main():
    make_hymetius()
    make_starman()
    make_outer_fish()
    make_gitogremitok()
    render_preview()
    print("Generated all Astral Cavern entity & Hymetius textures successfully.")


if __name__ == "__main__":
    main()
