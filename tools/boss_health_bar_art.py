"""Generate Cataclysm-grade ornate decorative Boss Health Bar textures (100% original)
for Flower Guardian ('bloom') and Queen Elisabeth ('queen'), plus mandatory studio
preview sheets for both boss bars and Elisabeth's Stage 3 skills.
"""
from __future__ import annotations

import math
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
GUI_BOSS = ROOT / "src/main/resources/assets/solarion/textures/gui/boss"
ARTIFACT_PREVIEWS = Path(r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc\previews")
BUILD_BAR_PREVIEWS = ROOT / "build/boss_bar_previews"
BUILD_MODEL_PREVIEWS = ROOT / "build/castle_model_previews"

for d in (GUI_BOSS / "bloom", GUI_BOSS / "queen", ARTIFACT_PREVIEWS, BUILD_BAR_PREVIEWS, BUILD_MODEL_PREVIEWS):
    d.mkdir(parents=True, exist_ok=True)


def clamp(v: float, lo: float = 0.0, hi: float = 1.0) -> float:
    return lo if v < lo else (hi if v > hi else v)


def lerp(a: float, b: float, t: float) -> float:
    return a + (b - a) * t


def lerp_rgb(c1, c2, t: float):
    t = clamp(t)
    return tuple(int(round(lerp(c1[i], c2[i], t))) for i in range(3))


def rgba(rgb, a: int = 255):
    return (rgb[0], rgb[1], rgb[2], int(clamp(a, 0, 255)))


def px(img: Image.Image, x: int, y: int, col):
    if 0 <= x < img.width and 0 <= y < img.height:
        img.putpixel((x, y), col)


def bevel_rect(draw: ImageDraw.ImageDraw, x0: int, y0: int, x1: int, y1: int,
               hi, mid, sh, outline):
    draw.rectangle([x0, y0, x1, y1], fill=mid, outline=outline)
    draw.line([x0 + 1, y0 + 1, x1 - 1, y0 + 1], fill=hi)
    draw.line([x0 + 1, y0 + 1, x0 + 1, y1 - 1], fill=hi)
    draw.line([x0 + 1, y1 - 1, x1 - 1, y1 - 1], fill=sh)
    draw.line([x1 - 1, y0 + 1, x1 - 1, y1 - 1], fill=sh)


def draw_gem_diamond(draw: ImageDraw.ImageDraw, cx: int, cy: int, rx: int, ry: int,
                     dark, mid, bright, spec, outline):
    pts = [(cx, cy - ry), (cx + rx, cy), (cx, cy + ry), (cx - rx, cy)]
    draw.polygon(pts, fill=mid, outline=outline)
    # Bottom-right shadow facet
    draw.polygon([(cx, cy), (cx + rx - 1, cy), (cx, cy + ry - 1)], fill=dark)
    # Top-left bright facet
    draw.polygon([(cx, cy - ry + 1), (cx - rx + 1, cy), (cx, cy)], fill=bright)
    draw.point((cx - max(0, rx // 2 - 1), cy - max(0, ry // 2 - 1)), fill=spec)


def draw_5petal_flower(img: Image.Image, cx: float, cy: float, r_outer: float,
                       c_edge, c_mid, c_hi, c_core, c_core_hi, c_outline):
    """Crisp pixel-art layered 5-petal blossom with dark outline and golden stamen."""
    w, h = img.size
    rad = int(math.ceil(r_outer + 2))
    mask = {}
    for dy in range(-rad, rad + 1):
        for dx in range(-rad, rad + 1):
            x, y = int(round(cx + dx)), int(round(cy + dy))
            if not (0 <= x < w and 0 <= y < h):
                continue
            d = math.hypot(dx, dy)
            ang = math.atan2(dy, dx)
            petal = 0.62 + 0.38 * max(0.0, math.cos(5.0 * ang - math.pi / 2))
            limit = r_outer * petal
            if d <= limit:
                if d <= r_outer * 0.30:
                    col = c_core_hi if (dx + dy < 0) else c_core
                else:
                    t = d / max(0.5, limit)
                    if t > 0.78:
                        col = c_edge
                    elif t < 0.55 and dy < 1:
                        col = c_hi
                    else:
                        col = c_mid
                mask[(x, y)] = rgba(col, 255)
    for (x, y) in list(mask.keys()):
        for ox, oy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            nb = (x + ox, y + oy)
            if nb not in mask and 0 <= nb[0] < w and 0 <= nb[1] < h:
                px(img, nb[0], nb[1], rgba(c_outline, 255))
    for (x, y), col in mask.items():
        px(img, x, y, col)


def draw_rose(img: Image.Image, cx: float, cy: float, r: float,
              c_out, c_dark, c_mid, c_hi, c_spec):
    w, h = img.size
    rad = int(math.ceil(r + 1.5))
    pts = {}
    for dy in range(-rad, rad + 1):
        for dx in range(-rad, rad + 1):
            x, y = int(round(cx + dx)), int(round(cy + dy))
            if not (0 <= x < w and 0 <= y < h):
                continue
            d = math.hypot(dx, dy)
            ang = math.atan2(dy, dx)
            wob = 0.86 + 0.14 * math.cos(5.0 * ang + 0.5)
            if d <= r * wob:
                swirl = math.sin(d * 1.9 + ang * 2.0)
                if d > r * wob - 0.85:
                    col = c_out
                elif swirl > 0.48 and dy <= 1:
                    col = c_spec if (d < r * 0.48 and dx < 1) else c_hi
                elif swirl < -0.35:
                    col = c_dark
                else:
                    col = c_mid
                pts[(x, y)] = rgba(col, 255)
    for (x, y) in list(pts.keys()):
        for ox, oy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            nb = (x + ox, y + oy)
            if nb not in pts and 0 <= nb[0] < w and 0 <= nb[1] < h:
                px(img, nb[0], nb[1], rgba(c_out, 255))
    for (x, y), col in pts.items():
        px(img, x, y, col)


def build_bloom_assets():
    """Flower Guardian: botanical stained-glass emerald, antique gold, pale blossom & vines."""
    GOLD_OUT = (38, 25, 11)
    GOLD_SH = (116, 79, 26)
    GOLD_MID = (198, 148, 52)
    GOLD_HI = (248, 219, 128)
    GOLD_SPEC = (255, 248, 206)

    VINE_OUT = (9, 29, 20)
    VINE_DK = (17, 66, 42)
    VINE_MID = (36, 118, 72)
    VINE_HI = (94, 202, 126)

    PETAL_OUT = (56, 28, 38)
    PETAL_DK = (205, 122, 148)
    PETAL_MID = (244, 186, 200)
    PETAL_HI = (255, 232, 236)

    JADE_BG_TOP = (8, 26, 22)
    JADE_BG_BOT = (4, 14, 13)

    # 1. frame.png (260x40)
    frame = Image.new("RGBA", (260, 40), (0, 0, 0, 0))
    d = ImageDraw.Draw(frame)

    # Upper arched nameplate banner (x=54..206, y=1..14) - dark jade velvet for crisp name contrast
    arch_pts = [(54, 14), (66, 4), (76, 1), (184, 1), (194, 4), (206, 14)]
    d.polygon(arch_pts, fill=(10, 27, 25, 238), outline=rgba(GOLD_OUT))
    # Subtle botanical inner gradient on banner
    for y in range(2, 14):
        t = (y - 2) / 11.0
        col = lerp_rgb((15, 42, 36), (7, 20, 20), t)
        ins = max(0, int((13 - y) * 1.15)) if y < 6 else 0
        x0 = 60 + max(0, 12 - y) if y < 12 else 58
        x1 = 260 - x0
        if x1 > x0:
            d.line([x0, y, x1, y], fill=rgba(col, 240))
    # Gilded arch molding along nameplate
    d.line([(66, 4), (76, 1), (184, 1), (194, 4), (205, 13)], fill=rgba(GOLD_HI))
    d.line([(67, 5), (76, 2), (184, 2), (193, 5)], fill=rgba(GOLD_MID))
    d.line([(54, 13), (66, 4)], fill=rgba(GOLD_MID))
    # Tiny gilded filigree curls beside nameplate shoulders
    for side in (-1, 1):
        bx = 130 + side * 78
        d.line([(bx, 13), (bx + side * 12, 9), (bx + side * 22, 11), (bx + side * 30, 14)], fill=rgba(GOLD_OUT), width=3)
        d.line([(bx, 13), (bx + side * 12, 9), (bx + side * 22, 11), (bx + side * 30, 14)], fill=rgba(GOLD_MID))
        d.point((bx + side * 12, 8), fill=rgba(GOLD_HI))
        # Winding vine leaf sprigs hugging shoulders
        vx = 130 + side * 86
        d.line([(vx, 13), (vx + side * 14, 7), (vx + side * 26, 10), (vx + side * 36, 13)], fill=rgba(VINE_DK), width=2)
        d.line([(vx + side * 4, 11), (vx + side * 14, 7), (vx + side * 26, 10)], fill=rgba(VINE_HI))
        # Pale blossom buds mounted along top rail
        for off in (82, 96, 110):
            gx = 130 + side * off
            draw_gem_diamond(d, gx, 11, 3, 3, VINE_DK, VINE_HI, (198, 255, 224), (255, 255, 255), GOLD_OUT)
            if off == 96:
                d.point((gx, 7), fill=rgba(PETAL_HI))
                d.point((gx - 1, 8), fill=rgba(PETAL_MID))
                d.point((gx + 1, 8), fill=rgba(PETAL_MID))

    # Main beveled outer frame housing (x=28..232, y=13..31)
    bevel_rect(d, 28, 13, 231, 30, GOLD_HI, GOLD_MID, GOLD_SH, GOLD_OUT)
    # Recessed secondary shadow groove
    d.rectangle([31, 15, 228, 28], outline=rgba(GOLD_OUT))
    # Specular gilded corner rivets & diamond clasps
    for cx in (31, 228):
        for cy in (15, 28):
            d.point((cx, cy), fill=rgba(GOLD_SPEC))
    # Ornate notch dividers across top/bottom bezel (quarters)
    for frac in (0.25, 0.50, 0.75):
        nx = int(round(34 + 192 * frac))
        d.rectangle([nx - 1, 13, nx + 1, 16], fill=rgba(GOLD_HI), outline=rgba(GOLD_OUT))
        d.point((nx, 14), fill=rgba(GOLD_SPEC))
        if frac != 0.50:
            d.rectangle([nx - 1, 27, nx + 1, 30], fill=rgba(GOLD_MID), outline=rgba(GOLD_OUT))
            d.point((nx, 28), fill=rgba(GOLD_HI))

    # Gauge inner carved trough (exact BossHud area: x=34..225, y=17..26)
    for y in range(17, 27):
        t = (y - 17) / 9.0
        bg = lerp_rgb(JADE_BG_TOP, JADE_BG_BOT, t)
        d.line([34, y, 225, y], fill=rgba(bg, 250))
    # Faint botanical diagonal etching inside empty trough
    for x in range(36, 224, 16):
        d.line([x, 26, x + 5, 17], fill=rgba((18, 48, 40), 170))
    d.line([34, 17, 225, 17], fill=rgba((3, 12, 11), 255))
    d.line([34, 18, 225, 18], fill=rgba((6, 20, 17), 220))

    # Hanging gilded vine swags & leaf pendants under lower rail (y=30..38)
    for side in (-1, 1):
        # Sweeping vine curve from edge toward center crest
        pts = []
        for i in range(0, 74, 2):
            u = i / 72.0
            sx = 130 + side * (16 + i)
            sy = 31 + 4.8 * math.sin(u * math.pi) + 1.2 * math.sin(u * math.pi * 3)
            pts.append((sx, sy))
        for i in range(len(pts) - 1):
            d.line([pts[i], pts[i + 1]], fill=rgba(VINE_OUT), width=3)
        for i in range(len(pts) - 1):
            d.line([pts[i], pts[i + 1]], fill=rgba(GOLD_MID if i % 4 < 2 else VINE_MID), width=1)
        # Pendant leaves & tiny blossom buds
        for u in (0.18, 0.42, 0.66, 0.88):
            lx = int(round(130 + side * (16 + u * 72)))
            ly = int(round(31 + 4.8 * math.sin(u * math.pi)))
            draw_gem_diamond(d, lx, ly + 1, 2, 2, VINE_DK, VINE_HI, (190, 255, 210), (255, 255, 255), GOLD_OUT)
            if abs(u - 0.42) < 0.05:
                d.point((lx, ly + 4), fill=rgba(PETAL_MID))

    frame.save(GUI_BOSS / "bloom/frame.png")

    # 2. wings.png (80x40): left butterfly wing (0..40) + mirrored right wing (40..80)
    wing_l = Image.new("RGBA", (40, 40), (0, 0, 0, 0))
    wd = ImageDraw.Draw(wing_l)
    # Upper sweeping iridescent butterfly forewing
    for y in range(2, 25):
        for x in range(1, 39):
            # Wing silhouette anchored at right edge (x=37, y=20)
            dx = 37 - x
            dy = 19 - y
            ang = math.atan2(dy, dx)
            dist = math.hypot(dx, dy * 1.35)
            # Upper primary lobe + lower secondary hindwing lobe
            upper_env = 34.0 * math.exp(-((ang - 0.56) ** 2) / 0.16)
            mid_env = 28.0 * math.exp(-((ang - 0.08) ** 2) / 0.12)
            hind_env = 22.0 * math.exp(-((ang + 0.52) ** 2) / 0.18)
            env = max(upper_env, mid_env, hind_env)
            if 2.0 <= dist <= env and x <= 38:
                u = dist / max(1.0, env)
                # Stained glass emerald -> mint -> gold rim shading
                vein = abs(math.sin(ang * 7.2)) < 0.13
                if u > 0.90:
                    col = GOLD_OUT
                elif u > 0.80:
                    col = GOLD_HI if y < 18 else GOLD_MID
                elif vein:
                    col = GOLD_MID if u > 0.45 else VINE_HI
                else:
                    if ang > 0.25:
                        col = lerp_rgb((24, 108, 76), (86, 232, 166), 1.0 - abs(u - 0.52) * 1.7)
                    elif ang > -0.2:
                        col = lerp_rgb((18, 88, 78), (92, 224, 212), 1.0 - abs(u - 0.48) * 1.8)
                    else:
                        col = lerp_rgb((22, 92, 58), (118, 218, 128), 1.0 - abs(u - 0.5) * 1.7)
                # Subtle dark outline on extreme top/outer pixel
                if u > 0.86 and (x < 6 or y < 5 or y > 31):
                    col = GOLD_OUT
                px(wing_l, x, y, rgba(col, 255))

    # Hindwing sweeping tail & hanging vine curl (y=24..37)
    for y in range(23, 37):
        for x in range(10, 38):
            dx = 37 - x
            dy = y - 20
            dist = math.hypot(dx * 0.95, dy * 1.05)
            ang = math.atan2(dy, dx)
            tail = 26.0 * math.exp(-((ang - 0.68) ** 2) / 0.11)
            if 5.0 <= dist <= tail:
                u = dist / max(1.0, tail)
                if u > 0.86:
                    col = GOLD_OUT
                elif u > 0.72:
                    col = GOLD_HI
                else:
                    col = lerp_rgb(VINE_DK, VINE_HI, 1.0 - u)
                px(wing_l, x, y, rgba(col, 255))

    # Draped delicate emerald vine tendril below wing
    tendril = [(33, 27), (28, 32), (24, 36), (19, 35), (15, 38)]
    for i in range(len(tendril) - 1):
        wd.line([tendril[i], tendril[i + 1]], fill=rgba(VINE_OUT), width=3)
    for i in range(len(tendril) - 1):
        wd.line([tendril[i], tendril[i + 1]], fill=rgba(VINE_HI if i % 2 == 0 else VINE_MID), width=1)
    # Corner gilded clasp bezel & layered blossom flower
    draw_5petal_flower(wing_l, 25, 22, 6.4, PETAL_DK, PETAL_MID, PETAL_HI, GOLD_MID, GOLD_SPEC, PETAL_OUT)
    draw_gem_diamond(wd, 35, 22, 4, 5, VINE_DK, VINE_HI, (198, 255, 224), (255, 255, 255), GOLD_OUT)
    # Connected golden wingtip finial speck (no floating orphan pixels)
    wd.line([(8, 9), (6, 7)], fill=rgba(GOLD_HI))
    px(wing_l, 6, 7, rgba(GOLD_SPEC))

    wings = Image.new("RGBA", (80, 40), (0, 0, 0, 0))
    wings.paste(wing_l, (0, 0))
    wings.paste(wing_l.transpose(Image.FLIP_LEFT_RIGHT), (40, 0))
    wings.save(GUI_BOSS / "bloom/wings.png")

    # 3. flower.png (28x13): central sculpted blossom crest with golden fern leaves
    crest = Image.new("RGBA", (28, 13), (0, 0, 0, 0))
    cd = ImageDraw.Draw(crest)
    # Swept gilded botanical leaves flanking center flower
    cd.polygon([(1, 1), (10, 1), (9, 6), (4, 5)], fill=rgba(VINE_DK), outline=rgba(GOLD_OUT))
    cd.polygon([(26, 1), (17, 1), (18, 6), (23, 5)], fill=rgba(VINE_DK), outline=rgba(GOLD_OUT))
    cd.polygon([(2, 1), (9, 1), (8, 4), (5, 4)], fill=rgba(VINE_MID))
    cd.polygon([(25, 1), (18, 1), (19, 4), (22, 4)], fill=rgba(VINE_MID))
    cd.line([(1, 1), (9, 1)], fill=rgba(GOLD_HI))
    cd.line([(26, 1), (18, 1)], fill=rgba(GOLD_HI))
    cd.line([(2, 2), (7, 4)], fill=rgba(VINE_HI))
    cd.line([(25, 2), (20, 4)], fill=rgba(VINE_HI))
    # Lower golden spear dewdrop finial
    cd.polygon([(11, 8), (16, 8), (14, 12), (13, 12)], fill=rgba(GOLD_MID), outline=rgba(GOLD_OUT))
    cd.point((13, 10), fill=rgba(GOLD_SPEC))
    draw_5petal_flower(crest, 13.5, 5.0, 5.8, PETAL_DK, PETAL_MID, PETAL_HI, GOLD_MID, GOLD_SPEC, PETAL_OUT)
    crest.save(GUI_BOSS / "bloom/flower.png")

    # 4. sap.png (192x10): radiant emerald-jade nectar gauge with organic veins & specular sheen
    sap = Image.new("RGBA", (192, 10), (0, 0, 0, 0))
    for y in range(10):
        for x in range(192):
            u = x / 191.0
            v = y / 9.0
            # Vertical glossy cylindrical bevel
            if y == 0:
                base = (20, 86, 56)
            elif y == 1:
                base = (128, 248, 186)
            elif y == 2:
                base = (92, 228, 162)
            elif y < 6:
                base = lerp_rgb((46, 188, 128), (24, 146, 98), (y - 2) / 4.0)
            elif y < 9:
                base = lerp_rgb((22, 128, 86), (16, 84, 58), (y - 6) / 3.0)
            else:
                base = (10, 48, 34)
            # Subtle flowing emerald-gold energy wave across length
            wave = 0.5 + 0.5 * math.sin(u * math.pi * 10.0 + v * 1.4)
            tint = lerp_rgb(base, (152, 255, 206), wave * (0.28 if 1 <= y <= 4 else 0.12))
            # Diagonal stylized nectar sheen bands
            if (x + y * 2) % 16 in (0, 1) and 1 <= y <= 7:
                tint = lerp_rgb(tint, (218, 255, 228), 0.36)
            # Golden sunlit shimmer near right edge (leading full-HP glow)
            if u > 0.85:
                tint = lerp_rgb(tint, (255, 238, 168), ((u - 0.85) / 0.15) * 0.45)
            # Subtle tick notch every 48px matching frame dividers
            if x in (48, 96, 144):
                tint = lerp_rgb(tint, (252, 224, 138), 0.35)
            px(sap, x, y, rgba(tint, 255))
    sap.save(GUI_BOSS / "bloom/sap.png")

    # 5. glow.png (260x40): sculpted emerald-gold pulsing aura hugging frame silhouette
    glow = Image.new("RGBA", (260, 40), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.rectangle([26, 12, 233, 31], outline=(102, 255, 174, 165), width=2)
    gd.rectangle([28, 13, 231, 30], outline=(255, 232, 136, 225), width=1)
    gd.line([(66, 4), (76, 2), (184, 2), (194, 4)], fill=(255, 236, 148, 220), width=2)
    for cx, cy, rx, ry in ((25, 21, 11, 9), (235, 21, 11, 9), (130, 31, 12, 6)):
        gd.ellipse([cx - rx, cy - ry, cx + rx, cy + ry], fill=(82, 255, 168, 95))
        gd.ellipse([cx - rx + 4, cy - ry + 2, cx + rx - 4, cy + ry - 2], fill=(208, 255, 218, 155))
    glow = glow.filter(ImageFilter.GaussianBlur(radius=0.8))
    gd2 = ImageDraw.Draw(glow)
    gd2.rectangle([28, 13, 231, 30], outline=(255, 242, 168, 235), width=1)
    for cx, cy in ((25, 21), (235, 21), (130, 31)):
        gd2.line([(cx - 4, cy), (cx + 4, cy)], fill=(255, 255, 235, 255))
        gd2.line([(cx, cy - 3), (cx, cy + 3)], fill=(255, 255, 235, 255))
    for sx, sy in ((46, 11), (214, 11), (82, 34), (178, 34)):
        gd2.point((sx, sy), fill=(255, 250, 212, 240))
    glow.save(GUI_BOSS / "bloom/glow.png")


def build_queen_assets():
    """Queen Elisabeth: Gothic obsidian, burnished gold, deep crimson, roses, bat wings, blood moon & fangs."""
    OBS_OUT = (16, 4, 12)
    OBS_DK = (28, 11, 24)
    OBS_MID = (52, 22, 42)
    OBS_HI = (94, 48, 72)

    GOLD_OUT = (38, 18, 10)
    GOLD_SH = (120, 72, 24)
    GOLD_MID = (206, 146, 52)
    GOLD_HI = (252, 218, 122)
    GOLD_SPEC = (255, 248, 212)

    CRIM_OUT = (34, 3, 12)
    CRIM_DK = (102, 8, 28)
    CRIM_MID = (192, 18, 48)
    CRIM_HI = (255, 62, 92)
    CRIM_SPEC = (255, 214, 222)

    IVORY_DK = (176, 138, 138)
    IVORY_MID = (232, 206, 204)
    IVORY_HI = (255, 246, 244)

    # 1. frame.png (260x40)
    frame = Image.new("RGBA", (260, 40), (0, 0, 0, 0))
    d = ImageDraw.Draw(frame)

    # Pointed Gothic velvet-obsidian nameplate banner (x=50..210, y=1..14)
    arch_pts = [(50, 14), (62, 4), (72, 1), (188, 1), (198, 4), (210, 14)]
    d.polygon(arch_pts, fill=(24, 6, 18, 242), outline=rgba(OBS_OUT))
    for y in range(2, 14):
        t = (y - 2) / 11.0
        col = lerp_rgb((44, 10, 26), (18, 4, 14), t)
        x0 = 58 + max(0, 11 - y) if y < 11 else 54
        x1 = 260 - x0
        if x1 > x0:
            d.line([x0, y, x1, y], fill=rgba(col, 244))
    # Burnished gold Gothic crest trim on banner
    d.line([(62, 4), (72, 1), (188, 1), (198, 4), (209, 13)], fill=rgba(GOLD_HI))
    d.line([(63, 5), (72, 2), (188, 2), (197, 5)], fill=rgba(CRIM_MID))
    d.line([(50, 13), (62, 4)], fill=rgba(GOLD_MID))

    # Thorny rose-briar filigree along upper shoulders + ruby studs
    for side in (-1, 1):
        bx = 130 + side * 80
        d.line([(bx, 13), (bx + side * 14, 8), (bx + side * 26, 10), (bx + side * 36, 13)], fill=rgba(OBS_OUT), width=3)
        d.line([(bx, 13), (bx + side * 14, 8), (bx + side * 26, 10), (bx + side * 36, 13)], fill=rgba(GOLD_MID))
        # Tiny sharp briar thorns
        for tx in (bx + side * 10, bx + side * 22):
            d.line([(tx, 9), (tx + side * 2, 6)], fill=rgba(CRIM_HI))
        for off in (84, 98, 112):
            gx = 130 + side * off
            draw_gem_diamond(d, gx, 11, 3, 3, CRIM_DK, CRIM_MID, CRIM_HI, CRIM_SPEC, GOLD_OUT)

    # Heavy riveted obsidian-and-gold outer housing (x=28..232, y=13..30)
    bevel_rect(d, 28, 13, 231, 30, GOLD_HI, GOLD_MID, GOLD_SH, OBS_OUT)
    # Dark obsidian inset band around gauge bezel
    d.rectangle([31, 15, 228, 28], outline=rgba(OBS_DK))
    d.rectangle([32, 16, 227, 27], outline=rgba(GOLD_SH))
    # Corner gilded rivets
    for cx in (30, 229):
        for cy in (14, 29):
            d.point((cx, cy), fill=rgba(GOLD_SPEC))
    # Gothic pointed divider barbs along bezel (quarter & half markers)
    for frac in (0.25, 0.50, 0.75):
        nx = int(round(34 + 192 * frac))
        d.polygon([(nx - 3, 13), (nx + 3, 13), (nx, 17)], fill=rgba(GOLD_HI), outline=rgba(OBS_OUT))
        d.point((nx, 14), fill=rgba(CRIM_HI))
        if frac != 0.50:
            d.polygon([(nx - 3, 30), (nx + 3, 30), (nx, 26)], fill=rgba(GOLD_MID), outline=rgba(OBS_OUT))

    # Carved velvet-obsidian gauge trough (exact BossHud area: x=34..225, y=17..26)
    for y in range(17, 27):
        t = (y - 17) / 9.0
        bg = lerp_rgb((24, 5, 16), (12, 2, 8), t)
        d.line([34, y, 225, y], fill=rgba(bg, 252))
    # Faint diagonal obsidian stonework hatching inside empty bar
    for x in range(36, 224, 14):
        d.line([x, 26, x + 5, 17], fill=rgba((48, 12, 28), 165))
    d.line([34, 17, 225, 17], fill=rgba((8, 1, 5), 255))

    # Lower scalloped wrought-gold chains & descending carved vampire FANGS (y=30..38)
    for side in (-1, 1):
        # Sweeping obsidian-gold chain filigree
        pts = []
        for i in range(0, 74, 2):
            u = i / 72.0
            sx = 130 + side * (16 + i)
            sy = 31 + 4.4 * math.sin(u * math.pi)
            pts.append((sx, sy))
        for i in range(len(pts) - 1):
            d.line([pts[i], pts[i + 1]], fill=rgba(OBS_OUT), width=3)
        for i in range(len(pts) - 1):
            d.line([pts[i], pts[i + 1]], fill=rgba(GOLD_MID if i % 2 == 0 else CRIM_DK), width=1)
        # Sculpted descending ivory-gold fangs along lower rail!
        for fx_off, flen in ((28, 6), (48, 5), (68, 7), (86, 5)):
            fx = 130 + side * fx_off
            d.polygon([(fx - 2, 30), (fx + 2, 30), (fx, 30 + flen)], fill=rgba(IVORY_MID), outline=rgba(OBS_OUT))
            d.line([(fx - 1, 31), (fx, 30 + flen - 1)], fill=rgba(IVORY_HI))
            d.point((fx + 1, 31), fill=rgba(IVORY_DK))
            # Subtle tiny drop of crimson at longest fangs
            if flen >= 6:
                d.point((fx, 30 + flen), fill=rgba(CRIM_HI))

    frame.save(GUI_BOSS / "queen/frame.png")

    # 2. wings.png (80x40): left sculpted Gothic bat wing (0..40) + mirrored right wing (40..80)
    wing_l = Image.new("RGBA", (40, 40), (0, 0, 0, 0))
    wd = ImageDraw.Draw(wing_l)
    # Upper sweeping obsidian-crimson bat wing membrane (scalloped bays)
    for y in range(2, 32):
        for x in range(1, 39):
            dx = 37 - x
            dy = 20 - y
            ang = math.atan2(dy, dx)
            dist = math.hypot(dx, dy * 1.18)
            # Swept claw wingtip arching sharply up-left
            main_env = 36.5 * math.exp(-((ang - 0.48) ** 2) / 0.16)
            mid_env = 26.0 * math.exp(-((ang + 0.04) ** 2) / 0.14)
            # Sharp bat-wing scallops along lower edge
            scallop = 1.0 - 0.28 * max(0.0, math.sin((ang + 0.35) * 9.5)) if ang < 0.22 else 1.0
            env = max(main_env, mid_env) * scallop
            if 2.0 <= dist <= env and x <= 38:
                u = dist / max(1.0, env)
                bone = abs(ang - 0.46) < 0.075 or abs(ang - 0.12) < 0.055 or abs(ang + 0.22) < 0.05
                if u > 0.90:
                    col = OBS_OUT
                elif bone:
                    col = GOLD_HI if (u < 0.72 and y < 18) else (OBS_HI if y > 22 else GOLD_MID)
                else:
                    # Deep velvet crimson membrane fading darker toward obsidian bones/tips
                    t_vel = clamp(1.0 - abs(u - 0.52) * 1.8)
                    col = lerp_rgb(CRIM_DK, CRIM_HI, t_vel * 0.72)
                    if ang < -0.15:
                        col = lerp_rgb(OBS_DK, col, 0.78)
                px(wing_l, x, y, rgba(col, 255))

    # Sharp upper wing thumb claw spike
    wd.polygon([(14, 10), (9, 5), (17, 7)], fill=rgba(GOLD_HI), outline=rgba(OBS_OUT))
    wd.point((10, 6), fill=rgba(GOLD_SPEC))
    # Connected wingtip crimson-gold talon (no floating orphan speck)
    wd.line([(10, 10), (7, 7)], fill=rgba(GOLD_HI))
    px(wing_l, 7, 7, rgba(CRIM_HI))

    # Twin prominent sculpted vampire fangs descending under corner boss
    for fx, flen in ((18, 10), (26, 12)):
        wd.polygon([(fx - 3, 25), (fx + 3, 25), (fx, 25 + flen)], fill=rgba(IVORY_MID), outline=rgba(OBS_OUT))
        wd.line([(fx - 2, 26), (fx, 25 + flen - 1)], fill=rgba(IVORY_HI))
        wd.line([(fx + 1, 26), (fx + 1, 25 + flen - 4)], fill=rgba(IVORY_DK))
        wd.point((fx, 25 + flen), fill=rgba(CRIM_HI))
        wd.line([(fx - 3, 25), (fx + 3, 25)], fill=rgba(GOLD_HI))

    # Layered crimson Tudor rose anchoring the wing shoulder + ruby diamond clasp
    draw_rose(wing_l, 25, 21, 6.2, CRIM_OUT, CRIM_DK, CRIM_MID, CRIM_HI, CRIM_SPEC)
    draw_gem_diamond(wd, 35, 21, 4, 5, CRIM_DK, CRIM_MID, CRIM_HI, CRIM_SPEC, GOLD_OUT)

    wings = Image.new("RGBA", (80, 40), (0, 0, 0, 0))
    wings.paste(wing_l, (0, 0))
    wings.paste(wing_l.transpose(Image.FLIP_LEFT_RIGHT), (40, 0))
    wings.save(GUI_BOSS / "queen/wings.png")

    # 3. moon.png (28x13): central Blood-Moon & Bat-Wing crest
    moon = Image.new("RGBA", (28, 13), (0, 0, 0, 0))
    md = ImageDraw.Draw(moon)
    # Mini dark-crimson obsidian bat finials flanking central moon
    md.polygon([(0, 1), (9, 1), (7, 7), (3, 5)], fill=rgba(CRIM_DK), outline=rgba(GOLD_HI))
    md.polygon([(27, 1), (18, 1), (20, 7), (24, 5)], fill=rgba(CRIM_DK), outline=rgba(GOLD_HI))
    md.line([(2, 2), (6, 5)], fill=rgba(CRIM_HI))
    md.line([(25, 2), (21, 5)], fill=rgba(CRIM_HI))
    # Lower sharp crimson-gold fang spike
    md.polygon([(11, 8), (16, 8), (14, 12), (13, 12)], fill=rgba(GOLD_MID), outline=rgba(OBS_OUT))
    md.point((13, 11), fill=rgba(CRIM_HI))
    # Gleaming crescent moon cradling a faceted glowing blood-moon ruby!
    md.ellipse([8, 0, 19, 10], fill=rgba(GOLD_HI), outline=rgba(OBS_OUT))
    md.ellipse([10, 0, 20, 9], fill=rgba(OBS_DK))
    draw_gem_diamond(md, 15, 5, 4, 4, CRIM_DK, CRIM_MID, CRIM_HI, CRIM_SPEC, OBS_OUT)
    md.point((10, 3), fill=rgba(GOLD_SPEC))
    moon.save(GUI_BOSS / "queen/moon.png")

    # 4. blood.png (192x10): rich liquid crimson gauge with specular highlight & Gothic sheen
    blood = Image.new("RGBA", (192, 10), (0, 0, 0, 0))
    for y in range(10):
        for x in range(192):
            u = x / 191.0
            v = y / 9.0
            if y == 0:
                base = (94, 8, 28)
            elif y == 1:
                base = (255, 112, 134)
            elif y == 2:
                base = (242, 48, 78)
            elif y < 6:
                base = lerp_rgb((212, 18, 48), (156, 10, 34), (y - 2) / 4.0)
            elif y < 9:
                base = lerp_rgb((132, 8, 28), (76, 4, 18), (y - 6) / 3.0)
            else:
                base = (44, 2, 12)
            # Slow arterial crimson liquid pulse
            wave = 0.5 + 0.5 * math.sin(u * math.pi * 8.0 - v * 1.6)
            tint = lerp_rgb(base, (255, 86, 116), wave * (0.30 if 1 <= y <= 4 else 0.14))
            # Diagonal glossy crimson streaks
            if (x + y * 2) % 16 in (0, 1) and 1 <= y <= 7:
                tint = lerp_rgb(tint, (255, 188, 198), 0.34)
            # Subtle molten-gold shimmer toward right leading edge
            if u > 0.86:
                tint = lerp_rgb(tint, (255, 198, 128), ((u - 0.86) / 0.14) * 0.40)
            # Subtle divider notches aligned with frame barbs
            if x in (48, 96, 144):
                tint = lerp_rgb(tint, (255, 224, 152), 0.35)
            px(blood, x, y, rgba(tint, 255))
    blood.save(GUI_BOSS / "queen/blood.png")

    # 5. glow.png (260x40): intense blood-crimson & molten-gold low-HP aura hugging Gothic contour
    glow = Image.new("RGBA", (260, 40), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.rectangle([26, 12, 233, 31], outline=(255, 32, 72, 185), width=2)
    gd.rectangle([28, 13, 231, 30], outline=(255, 196, 112, 230), width=1)
    gd.line([(62, 4), (72, 2), (188, 2), (198, 4)], fill=(255, 62, 92, 230), width=2)
    for cx, cy, rx, ry in ((25, 21, 11, 9), (235, 21, 11, 9), (130, 31, 12, 6)):
        gd.ellipse([cx - rx, cy - ry, cx + rx, cy + ry], fill=(255, 24, 62, 108))
        gd.ellipse([cx - rx + 4, cy - ry + 2, cx + rx - 4, cy + ry - 2], fill=(255, 132, 148, 165))
    glow = glow.filter(ImageFilter.GaussianBlur(radius=0.8))
    gd2 = ImageDraw.Draw(glow)
    gd2.rectangle([28, 13, 231, 30], outline=(255, 220, 148, 240), width=1)
    for cx, cy in ((25, 21), (235, 21), (130, 31)):
        gd2.line([(cx - 4, cy), (cx + 4, cy)], fill=(255, 250, 238, 255))
        gd2.line([(cx, cy - 3), (cx, cy + 3)], fill=(255, 250, 238, 255))
    for sx, sy in ((46, 11), (214, 11), (82, 34), (178, 34)):
        gd2.point((sx, sy), fill=(255, 168, 184, 245))
    glow.save(GUI_BOSS / "queen/glow.png")


def _load_font(size: int):
    for p in (
        r"C:\Windows\Fonts\meiryob.ttc",
        r"C:\Windows\Fonts\msgothic.ttc",
        r"C:\Windows\Fonts\arialbd.ttf",
    ):
        if Path(p).exists():
            return ImageFont.truetype(p, size)
    return ImageFont.load_default()


def composite_bar(theme_dir: str, fill_name: str, center_name: str,
                  hp: float, trail: float, glow_alpha: float,
                  boss_name: str, hp_text: str | None,
                  name_color, num_color, trail_color,
                  scale_x: float = 1.0, scale_y: float = 0.8) -> Image.Image:
    """Composite a boss bar using the EXACT geometry of BossHud.java."""
    base = GUI_BOSS / theme_dir
    frame = Image.open(base / "frame.png").convert("RGBA")
    wings = Image.open(base / "wings.png").convert("RGBA")
    center = Image.open(base / f"{center_name}.png").convert("RGBA")
    fill = Image.open(base / f"{fill_name}.png").convert("RGBA")
    glow = Image.open(base / "glow.png").convert("RGBA")

    canvas = Image.new("RGBA", (260, 40), (0, 0, 0, 0))
    canvas.alpha_composite(frame, (0, 0))

    end = max(0, min(192, int(round(192 * hp))))
    tail = max(end, min(192, int(round(192 * trail))))
    if tail > end:
        td = ImageDraw.Draw(canvas)
        td.rectangle([34 + end, 17, 34 + tail - 1, 26], fill=trail_color)
    if end > 0:
        canvas.alpha_composite(fill.crop((0, 0, end, 10)), (34, 17))

    canvas.alpha_composite(wings.crop((0, 0, 40, 40)), (0, 0))
    canvas.alpha_composite(wings.crop((40, 0, 80, 40)), (220, 0))
    canvas.alpha_composite(center, (116, 27))

    if glow_alpha > 0.01:
        g_copy = glow.copy()
        r, g, b, a = g_copy.split()
        a = a.point(lambda v: int(clamp(v * glow_alpha, 0, 255)))
        g_copy = Image.merge("RGBA", (r, g, b, a))
        canvas.alpha_composite(g_copy, (0, 0))

    out_w = max(1, int(round(260 * scale_x)))
    out_h = max(26, int(round(40 * scale_y)))
    scaled = canvas.resize((out_w, out_h), Image.NEAREST)

    # Render crisp native-resolution labels onto a slightly padded strip
    pad_top = 8
    out = Image.new("RGBA", (out_w + 16, out_h + pad_top + 6), (0, 0, 0, 0))
    out.alpha_composite(scaled, (8, pad_top))
    od = ImageDraw.Draw(out)
    cx = out.width // 2
    font_name = _load_font(12 if scale_x >= 1.5 else 10)
    font_num = _load_font(11 if scale_x >= 1.5 else 9)

    name_y = pad_top + max(1, int(round(3 * scale_y / 0.8)))
    # Subtle legibility backdrop on small screens
    if scale_x < 1.0:
        nb = od.textbbox((0, 0), boss_name, font=font_name)
        hw = (nb[2] - nb[0]) // 2 + 4
        od.rectangle([cx - hw, name_y - 1, cx + hw, name_y + (nb[3] - nb[1]) + 2], fill=(16, 13, 29, 195))
    od.text((cx + 1, name_y + 1), boss_name, fill=(0, 0, 0, 220), font=font_name, anchor="mt")
    od.text((cx, name_y), boss_name, fill=name_color, font=font_name, anchor="mt")

    if hp_text:
        row_y = pad_top + int(round(21.5 * (out_h / 40.0)))
        vb = od.textbbox((0, 0), hp_text, font=font_num)
        hw = (vb[2] - vb[0]) // 2 + 4
        hh = (vb[3] - vb[1]) // 2 + 2
        od.rectangle([cx - hw, row_y - hh, cx + hw, row_y + hh], fill=(11, 7, 21, 155))
        od.text((cx + 1, row_y + 1), hp_text, fill=(0, 0, 0, 230), font=font_num, anchor="mm")
        od.text((cx, row_y), hp_text, fill=num_color, font=font_num, anchor="mm")

    return out


def render_boss_bar_preview():
    W, H = 1320, 860
    sheet = Image.new("RGBA", (W, H), (14, 11, 20, 255))
    d = ImageDraw.Draw(sheet)

    # Subtle dark gothic gradient background
    for y in range(H):
        t = y / H
        d.line([0, y, W, y], fill=rgba(lerp_rgb((22, 16, 30), (10, 8, 16), t)))

    title_f = _load_font(22)
    sec_f = _load_font(16)
    lbl_f = _load_font(13)
    d.text((34, 22), "Solarion Boss Health Bar Assets — Studio Preview (Cataclysm-Grade Original Art)",
           fill=(255, 228, 174), font=title_f)
    d.text((34, 52), "Exact BossBarsTest dimensions: frame 260×40 | ends 80×40 | center 28×13 | fill 192×10 | glow 260×40",
           fill=(186, 178, 204), font=lbl_f)

    states = [
        ("1. 遭遇時 (Encounter / Pre-scan)", 1.0, 1.0, 0.0, False),
        ("2. スキャン後 (Post-scan / HP Numeric)", 0.78, 0.78, 0.0, True),
        ("3. ダメージ直後 (Damage Afterimage Trail)", 0.48, 0.72, 0.0, True),
        ("4. HP低下時発光 (Low-HP Pulse Glow)", 0.19, 0.28, 0.85, True),
    ]

    cols = [
        ("bloom", "sap", "flower", "花の守護者", 450,
         (255, 241, 186), (255, 255, 255), (255, 229, 141, 255), 34),
        ("queen", "blood", "moon", "吸血鬼の女王 エリザベート", 900,
         (255, 219, 164), (255, 247, 231), (255, 148, 125, 255), 686),
    ]

    for theme_dir, fill_name, center_name, bname, max_hp, nc, numc, tc, ox in cols:
        d.text((ox, 88), f"◆ {bname} ({theme_dir})", fill=nc, font=sec_f)
        for i, (label, hp, trail, glow_a, scanned) in enumerate(states):
            sy = 122 + i * 130
            d.rounded_rectangle([ox - 8, sy - 6, ox + 602, sy + 114], radius=8,
                                fill=(26, 20, 34, 210), outline=(72, 56, 86, 180))
            d.text((ox + 6, sy), label, fill=(224, 216, 236), font=lbl_f)
            txt = f"{int(round(max_hp * hp))} / {max_hp}" if scanned else None
            bar = composite_bar(theme_dir, fill_name, center_name, hp, trail, glow_a,
                                bname, txt, nc, numc, tc, scale_x=2.0, scale_y=1.6)
            sheet.alpha_composite(bar, (ox + 26, sy + 20))

    # Bottom row: Small-screen legibility check (scale=0.68x native) + 3x wing/crest closeups
    d.rounded_rectangle([26, 650, W - 26, 834], radius=10, fill=(20, 16, 28, 235), outline=(92, 72, 108))
    d.text((44, 662), "◆ 小画面視認性テスト (Small Screen ~176px wide) & 装飾ディテール拡大 (3× Ornament Closeup)",
           fill=(255, 224, 168), font=sec_f)

    # Small screen simulated background strips
    for idx, (theme_dir, fill_name, center_name, bname, max_hp, nc, numc, tc, _) in enumerate(cols):
        sx = 44 + idx * 320
        d.rectangle([sx, 696, sx + 280, 766], fill=(38, 42, 58) if idx == 0 else (34, 12, 22), outline=(110, 96, 124))
        small = composite_bar(theme_dir, fill_name, center_name, 0.22, 0.36, 0.75,
                              bname, f"{int(round(max_hp * 0.22))} / {max_hp}", nc, numc, tc,
                              scale_x=0.68, scale_y=0.65)
        sheet.alpha_composite(small, (sx + (280 - small.width) // 2, 706))
        d.text((sx + 10, 774), f"{bname}（小画面 0.68× 表示）", fill=(198, 190, 214), font=lbl_f)

    # 3x wing + central crest ornament closeups
    bx = 706
    for idx, (theme_dir, cname) in enumerate((("bloom", "flower"), ("queen", "moon"))):
        w_img = Image.open(GUI_BOSS / f"{theme_dir}/wings.png").convert("RGBA").crop((0, 0, 40, 40))
        c_img = Image.open(GUI_BOSS / f"{theme_dir}/{cname}.png").convert("RGBA")
        w3 = w_img.resize((120, 120), Image.NEAREST)
        c3 = c_img.resize((112, 52), Image.NEAREST)
        ox = bx + idx * 290
        d.rounded_rectangle([ox, 694, ox + 266, 822], radius=8, fill=(14, 10, 20), outline=(88, 66, 104))
        sheet.alpha_composite(w3, (ox + 10, 700))
        sheet.alpha_composite(c3, (ox + 140, 748))
        d.multiline_text((ox + 140, 706), f"{theme_dir}\nWing & Crest 3×", fill=(214, 204, 228), font=lbl_f)

    for p in (BUILD_BAR_PREVIEWS / "boss_health_bar_preview.png",
              ARTIFACT_PREVIEWS / "boss_health_bar_preview.png"):
        sheet.save(p)
    print("Saved boss_health_bar_preview.png")


def render_elisabeth_skills_preview():
    """Visual concept & verification sheet for Elisabeth's reworked mist body + 3 new skills."""
    W, H = 1280, 720
    img = Image.new("RGBA", (W, H), (14, 8, 18, 255))
    d = ImageDraw.Draw(img)
    title_f = _load_font(22)
    sec_f = _load_font(15)
    lbl_f = _load_font(12)

    d.text((28, 18), "Queen Elisabeth — Stage 3 Skills & Travelling Crimson Mist Visual Sheet",
           fill=(255, 212, 168), font=title_f)
    d.text((28, 46), "Actual client VFX parameters mirrored from CastleStage3 / CastleStage3Client / HereticVfxClient / sigils.json",
           fill=(192, 178, 202), font=lbl_f)

    panels = [
        (28, 78, 594, 300, "1. 紅霧移動 (Travelling Crimson Mist — NO floor ring)"),
        (652, 78, 600, 300, "2. 血の海 (Blood Sea — Undulating AoE + 100% Lifesteal)"),
        (28, 396, 594, 300, "3. ヴァンパイアソード (5 Overhead Gates -> Crimson Blades)"),
        (652, 396, 600, 300, "4. アポカリプス (HP≤50%: Air Mist -> Sky Sigil -> 13s 1m Pillars)"),
    ]
    for x, y, w, h, title in panels:
        d.rounded_rectangle([x, y, x + w, y + h], radius=10, fill=(22, 12, 26), outline=(112, 42, 66), width=2)
        d.text((x + 14, y + 10), title, fill=(255, 198, 208), font=sec_f)

    # Panel 1: Travelling Crimson Mist cloud gliding A -> B (NO floor light!)
    p1x, p1y = 28, 78
    # Castle floor line
    d.line([(p1x + 20, p1y + 240), (p1x + 574, p1y + 240)], fill=(76, 48, 68), width=3)
    # Departure & arrival silhouettes faded
    for gx, alpha, lab in ((p1x + 115, 70, "出発地点\n(床の光なし)"), (p1x + 480, 145, "到着地点\n(再実体化)")):
        d.ellipse([gx - 18, p1y + 128, gx + 18, p1y + 236], fill=(208, 42, 72, alpha))
        d.multiline_text((gx, p1y + 250), lab, fill=(198, 178, 196), font=lbl_f, anchor="ma", align="center")
    # Travelling motion trail arrows
    d.line([(p1x + 140, p1y + 182), (p1x + 452, p1y + 182)], fill=(255, 58, 92, 140), width=4)
    # Volumetric swirling 2.7m Crimson Mist body enveloping center
    mx, my = p1x + 300, p1y + 178
    for rx, ry, col in ((64, 72, (118, 8, 28, 150)), (44, 58, (226, 22, 52, 190)), (22, 34, (255, 128, 148, 210))):
        d.ellipse([mx - rx, my - ry, mx + rx, my + ry], fill=col)
    for k in range(6):
        ang = k * math.pi / 3
        d.arc([mx - 56, my - 56 + k * 4 - 10, mx + 56, my + 56 + k * 4 - 10],
              start=int(math.degrees(ang)), end=int(math.degrees(ang)) + 165, fill=(255, 78, 108, 220), width=3)
    d.text((mx, p1y + 250), "霧そのものが移動 (24t / 無敵 / 接触7dmg/5t)", fill=(255, 168, 184), font=lbl_f, anchor="mt")

    # Panel 2: Undulating Blood Sea + Lifesteal siphon
    p2x, p2y = 652, 78
    cx, cy = p2x + 300, p2y + 196
    # Layered undulating blood ellipse waves
    for i in range(5):
        rx = 225 - i * 36
        ry = 56 - i * 8
        c = lerp_rgb((98, 4, 20), (244, 38, 68), i / 4.0)
        d.ellipse([cx - rx, cy - ry, cx + rx, cy + ry], fill=rgba(c, 195), outline=(255, 122, 144, 180))
    # Surging wave crests
    for k in range(-5, 6):
        wx = cx + k * 36
        wy = cy - 10 + (k % 2) * 14
        d.polygon([(wx - 12, wy + 12), (wx, wy - 28 - abs(k % 3) * 10), (wx + 12, wy + 12)],
                  fill=(228, 24, 52, 220), outline=(255, 180, 192, 220))
    # Queen hovering center + siphon arrows from player silhouette
    d.ellipse([cx - 12, cy - 106, cx + 12, cy - 26], fill=(248, 232, 238, 230), outline=(255, 52, 82))
    d.line([(cx - 135, cy - 20), (cx - 18, cy - 68)], fill=(255, 142, 162, 230), width=3)
    d.text((cx, p2y + 262), "半径10m / 64t持続 / 12t毎に12dmg & 与ダメ分HP回復", fill=(255, 168, 184), font=lbl_f, anchor="mt")

    # Panel 3: 5 sequential overhead crimson magic circles firing glowing 3D swords
    p3x, p3y = 28, 396
    qx, qy = p3x + 297, p3y + 225
    d.ellipse([qx - 10, qy - 54, qx + 10, qy + 8], fill=(248, 232, 238, 235), outline=(255, 64, 96))
    for i in range(5):
        u = (i / 4.0) * 2.0 - 1.0
        gx = int(qx + u * 165)
        gy = int(p3y + 126 - (1.0 - u * u) * 38)
        d.ellipse([gx - 28, gy - 28, gx + 28, gy + 28], outline=(255, 42, 74, 240), width=3)
        d.ellipse([gx - 18, gy - 18, gx + 18, gy + 18], outline=(255, 184, 196, 220), width=2)
        # Glowing crimson sword emerging downward-forward from each gate
        tx = int(qx + u * 45)
        ty = p3y + 236
        d.line([(gx, gy), (tx, ty)], fill=(255, 48, 82, 220), width=6)
        d.line([(gx, gy), (tx, ty)], fill=(255, 244, 246, 255), width=2)
        d.text((gx, gy - 42), f"#{i+1}", fill=(255, 206, 152), font=lbl_f, anchor="mt")
    d.text((qx, p3y + 266), "5連魔陣(vampire_sword_gate) → 紅光の剣(KIND_VAMPIRE_SWORD) 19dmg",
           fill=(255, 168, 184), font=lbl_f, anchor="mt")

    # Panel 4: Apocalypse sky sigil + 13s 1-block-wide crimson pillars
    p4x, p4y = 652, 396
    ax, ay = p4x + 300, p4y + 92
    # Colossal multi-layer sky sigil perspective oval
    for rx, ry, col in ((220, 32, (255, 32, 68, 235)), (178, 25, (255, 118, 144, 220)),
                        (126, 18, (255, 208, 108, 235)), (66, 10, (255, 242, 246, 250))):
        d.ellipse([ax - rx, ay - ry, ax + rx, ay + ry], outline=col, width=3)
    # Hovering Queen just beneath sky circle
    d.polygon([(ax - 44, ay + 48), (ax, ay + 32), (ax + 44, ay + 48), (ax + 24, ay + 60), (ax - 24, ay + 60)],
              fill=(158, 12, 38, 220), outline=(255, 188, 128))
    d.ellipse([ax - 8, ay + 34, ax + 8, ay + 74], fill=(248, 232, 238, 240))
    # Ceaseless ~1-block-wide crimson pillars dropping from sky circle
    for px_off, warn in ((-162, False), (-98, True), (-28, False), (52, False), (118, True), (176, False)):
        bx = ax + px_off
        if warn:
            d.line([(bx, ay + 24), (bx, p4y + 242)], fill=(255, 62, 92, 160), width=2)
            d.ellipse([bx - 14, p4y + 236, bx + 14, p4y + 248], outline=(255, 168, 184, 220), width=2)
        else:
            d.rectangle([bx - 10, ay + 22, bx + 10, p4y + 242], fill=(224, 18, 52, 210))
            d.rectangle([bx - 4, ay + 22, bx + 4, p4y + 242], fill=(255, 232, 240, 255))
            d.ellipse([bx - 22, p4y + 234, bx + 22, p4y + 250], fill=(255, 48, 82, 180))
    d.line([(p4x + 20, p4y + 242), (p4x + 580, p4y + 242)], fill=(92, 52, 74), width=3)
    d.text((ax, p4y + 266), "HP≤50%発動 → 玉座上空へ霧移動 → 巨大陣展開44t → 13秒間(260t) 1マス幅の紅柱連撃",
           fill=(255, 198, 152), font=lbl_f, anchor="mt")

    for p in (BUILD_MODEL_PREVIEWS / "elisabeth_skills_preview.png",
              ARTIFACT_PREVIEWS / "elisabeth_skills_preview.png"):
        img.save(p)
    print("Saved elisabeth_skills_preview.png")


if __name__ == "__main__":
    build_bloom_assets()
    build_queen_assets()
    render_boss_bar_preview()
    render_elisabeth_skills_preview()
