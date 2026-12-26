"""Generate luminous animated Aether fluid textures and overhaul all 15 Magic Stone Cave
material icons with rich multi-tone shading, specular highlights, and unmistakable silhouettes.
Run from Solarion root: python tools/cavern_items_and_fluid_art.py
"""
from __future__ import annotations

import json
import math
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/solarion"
BLOCK_TEX = ASSETS / "textures/block"
ITEM_TEX = ASSETS / "textures/item"
PREVIEW_DIRS = [
    ROOT / "build/weapon_previews",
    Path(r"C:/Users/hosshi/.gemini/antigravity/brain/9d24963a-da7b-4077-93d2-353cf25f61cc/weapon_previews"),
]

for p in (BLOCK_TEX, ITEM_TEX, *PREVIEW_DIRS):
    p.mkdir(parents=True, exist_ok=True)


def clamp(v, lo=0, hi=255):
    return max(lo, min(hi, int(round(v))))


def load_font(size):
    for p in (r"C:\Windows\Fonts\meiryob.ttc", r"C:\Windows\Fonts\msgothic.ttc", r"C:\Windows\Fonts\arialbd.ttf"):
        if Path(p).exists():
            return ImageFont.truetype(p, size)
    return ImageFont.load_default()


# -------------------------------------------------------------------------
# 1. Animated Luminous Aether Fluid (32x512, 16 seamless frames)
# -------------------------------------------------------------------------
def build_aether_fluids():
    W, F = 32, 16
    still = Image.new("RGBA", (W, W * F), (0, 0, 0, 0))
    flow = Image.new("RGBA", (W, W * F), (0, 0, 0, 0))

    for f in range(F):
        phase = f * (math.tau / F)
        for y in range(W):
            for x in range(W):
                nx = x * (math.tau / W)
                ny = y * (math.tau / W)
                # Seamless swirling amethyst-indigo caustic veins
                c1 = math.sin(nx * 2.0 + math.sin(ny * 2.0 + phase) * 1.4 + phase)
                c2 = math.cos(ny * 2.0 - math.cos(nx * 2.0 - phase) * 1.2 - phase * 1.0)
                c3 = math.sin((nx + ny) * 2.0 + phase * 2.0) * 0.5
                caustic = (c1 + c2 + c3) / 2.5
                # Bright glowing ridge where liquid nurtures crystal energy
                vein = max(0.0, caustic - 0.18) ** 1.35
                spark = 0.0
                if ((x * 7 + y * 13 + f * 3) % 47 == 0) and caustic > 0.2:
                    spark = 0.65

                r = 68 + 94 * (caustic * 0.5 + 0.5) + 120 * vein + 80 * spark
                g = 22 + 34 * (caustic * 0.5 + 0.5) + 108 * vein + 140 * spark
                b = 148 + 78 * (caustic * 0.5 + 0.5) + 84 * vein + 100 * spark
                a = clamp(216 + 32 * vein + 25 * spark, 195, 250)
                still.putpixel((x, f * W + y), (clamp(r), clamp(g), clamp(b), a))

                # Directional flowing crystal-violet streaks moving downward
                fy_phase = (ny - phase * 2.0)
                fc1 = math.sin(nx * 3.0 + math.sin(fy_phase * 2.0) * 0.9)
                fc2 = math.cos(fy_phase * 4.0 + nx * 1.0)
                fvein = max(0.0, (fc1 + fc2) * 0.5 - 0.12) ** 1.25
                fr = 78 + 86 * (fc1 * 0.5 + 0.5) + 115 * fvein
                fg = 28 + 38 * (fc2 * 0.5 + 0.5) + 112 * fvein
                fb = 160 + 68 * (fc1 * 0.5 + 0.5) + 82 * fvein
                fa = clamp(218 + 30 * fvein, 200, 252)
                flow.putpixel((x, f * W + y), (clamp(fr), clamp(fg), clamp(fb), fa))

    still.save(BLOCK_TEX / "aether_still.png")
    (BLOCK_TEX / "aether_still.png.mcmeta").write_text(
        json.dumps({"animation": {"frametime": 2, "interpolate": True}}, indent=2) + "\n", encoding="utf-8"
    )
    flow.save(BLOCK_TEX / "aether_flow.png")
    (BLOCK_TEX / "aether_flow.png.mcmeta").write_text(
        json.dumps({"animation": {"frametime": 1, "interpolate": True}}, indent=2) + "\n", encoding="utf-8"
    )
    return still.crop((0, 0, W, W)), still.crop((0, 4 * W, W, 5 * W)), flow.crop((0, 0, W, W))


# -------------------------------------------------------------------------
# 2. Overhauled 32x32 Material Icons (rich multi-tone shading)
# -------------------------------------------------------------------------
def draw_crystal_shell() -> Image.Image:
    """Unmistakable curved, ribbed beetle carapace shell in sky-cyan (水色) & deep navy (紺)."""
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    px = im.load()
    cx, cy = 16.0, 15.2
    for y in range(3, 29):
        for x in range(4, 29):
            # Curved oval dome carapace slightly wider at belly, pointed tip at upper-left
            dx = (x - cx) / 10.6
            dy = (y - cy) / 11.4
            tilt_x = dx * 0.90 + dy * 0.38
            tilt_y = -dx * 0.38 + dy * 0.90
            r = math.hypot(tilt_x, tilt_y)
            if r > 1.0:
                continue
            # Hollow dark underside edge on lower-right so it clearly reads as a SHELL (殻)
            if tilt_y > 0.32 and r < 0.88 and abs(tilt_x) < 0.72:
                # Recessed hollow concave underside
                inner_d = math.hypot(tilt_x / 0.72, (tilt_y - 0.56) / 0.42)
                if inner_d < 0.95:
                    px[x, y] = (14, 22, 48, 255) if inner_d > 0.55 else (8, 12, 30, 255)
                    continue
            if r > 0.91:
                px[x, y] = (12, 20, 46, 255)  # crisp deep-navy shell outline
                continue
            # Ribbed crystalline carapace segments sweeping across dome
            seg = math.sin(tilt_y * 10.5 + abs(tilt_x) * 2.2)
            spine = abs(tilt_x) < 0.10
            lit = max(0.0, min(1.0, 0.55 - tilt_x * 0.48 - tilt_y * 0.52))
            if spine:
                # Sky-cyan dorsal ridge seam
                col = (152, 234, 255, 255) if lit > 0.45 else (56, 122, 188, 255)
            elif seg < -0.58:
                # Deep navy groove between shell plates
                col = (18, 36, 86, 255)
            elif seg > 0.58 and lit > 0.35:
                # Bright sky-cyan crystalline plate crest
                col = (clamp(112 + 124 * lit), clamp(202 + 48 * lit), 255, 255)
            else:
                # Blended sky-cyan + deep navy carapace body
                t = lit * 0.85
                col = (clamp(22 + 96 * t), clamp(44 + 162 * t), clamp(104 + 148 * t), 255)
            px[x, y] = col
    # Crisp glassy carapace specular sheen on upper-left curved dome
    for sx, sy, c in [
        (11, 9, (240, 252, 255, 255)), (12, 8, (220, 248, 255, 255)),
        (10, 10, (190, 240, 255, 255)), (11, 11, (160, 228, 255, 230)),
        (13, 9, (205, 244, 255, 240)),
    ]:
        px[sx, sy] = c
    return im


def draw_high_density_glass() -> Image.Image:
    """luminous_matrix renamed to 高濃度ガラス: crisp square beveled blue-dominant glass pane."""
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    px = im.load()
    d = ImageDraw.Draw(im)
    # Square optical pane spanning (4,4)..(27,27) with thick beveled sapphire frame
    for y in range(4, 28):
        for x in range(4, 28):
            outer = (x in (4, 27) or y in (4, 27))
            bevel = (x in (5, 26) or y in (5, 26))
            inner_rim = (x in (6, 25) or y in (6, 25))
            if outer:
                # Deep sapphire border
                px[x, y] = (14, 34, 88, 255)
            elif bevel:
                # Light blue top/left bevel, deep cobalt bottom/right bevel
                top_left = (x == 5 or y == 5)
                px[x, y] = (138, 206, 255, 255) if top_left else (28, 76, 168, 255)
            elif inner_rim:
                px[x, y] = (46, 118, 220, 245)
            else:
                # Translucent blue-dominant high-density optical glass interior
                u = (x - 7) / 18.0
                v = (y - 7) / 18.0
                # Soft diagonal glass refraction bands
                diag1 = abs((x + y) - 24)
                diag2 = abs((x + y) - 34)
                gloss = 0.72 if diag1 <= 1 else (0.48 if diag1 == 2 else (0.42 if diag2 <= 1 else 0.0))
                depth = 1.0 - 0.30 * (u * 0.6 + v * 0.7)
                r = 38 + 68 * depth + 165 * gloss
                g = 112 + 86 * depth + 110 * gloss
                b = 212 + 40 * depth + 35 * gloss
                a = clamp(210 + 40 * gloss + (18 if diag1 <= 1 else 0))
                px[x, y] = (clamp(r), clamp(g), clamp(b), a)
    # Crisp corner facet highlights + tiny geometric prism cross in center
    for cx, cy in [(6, 6), (25, 6), (6, 25), (25, 25)]:
        px[cx, cy] = (198, 238, 255, 255)
    d.line([(13, 16), (18, 16)], fill=(214, 246, 255, 190))
    d.line([(16, 13), (16, 18)], fill=(214, 246, 255, 190))
    px[16, 16] = (255, 255, 255, 235)
    # Cut corner pixels softly for refined beveled glass feel
    for cx, cy in [(4, 4), (27, 4), (4, 27), (27, 27)]:
        px[cx, cy] = (0, 0, 0, 0)
    return im


def draw_aether_bottle_frame(frame_idx: int) -> Image.Image:
    """High-craft ornate faceted crystal alchemy bottle with animated glowing violet Aether."""
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    px = im.load()
    d = ImageDraw.Draw(im)
    phase = frame_idx * (math.tau / 8.0)

    # Cork stopper & royal silver-gold neck band
    d.rectangle([13, 2, 18, 5], fill=(166, 114, 64, 255), outline=(52, 28, 16, 255))
    d.line([(14, 3), (17, 3)], fill=(218, 168, 108, 255))
    d.rectangle([11, 5, 20, 7], fill=(216, 204, 232, 255), outline=(62, 46, 86, 255))
    d.line([(12, 6), (19, 6)], fill=(246, 238, 255, 255))
    # Neck glass
    d.rectangle([12, 7, 19, 10], fill=(164, 204, 244, 175), outline=(44, 52, 92, 255))

    # Octagonal faceted alchemy flask silhouette
    for y in range(11, 29):
        dy = (y - 19.5) / 9.2
        if y < 14:
            hw = 4.5 + (y - 11) * 1.9
        elif y > 25:
            hw = 9.2 - (y - 25) * 1.5
        else:
            hw = 9.4 - abs(dy) * 0.6
        hw = int(round(hw))
        x0, x1 = 16 - hw, 15 + hw
        for x in range(x0, x1 + 1):
            if x == x0 or x == x1 or y == 28:
                px[x, y] = (34, 24, 62, 255)
            elif x == x0 + 1 or x == x1 - 1 or y == 27:
                # Silver-blue faceted glass rim
                px[x, y] = (182, 214, 252, 225) if x == x0 + 1 else (106, 128, 188, 225)
            else:
                wave = 14.8 + math.sin(phase + x * 0.55) * 1.25
                if y >= wave:
                    depth = (y - wave) / 13.0
                    swirl = math.sin(phase * 1.0 + x * 0.52 - y * 0.48)
                    if y < wave + 1.2:
                        px[x, y] = (242, 198, 255, 255)
                    elif swirl > 0.52:
                        px[x, y] = (196, 98, 255, 255)
                    else:
                        r = 92 + 68 * (1.0 - depth)
                        g = 24 + 34 * (1.0 - depth)
                        b = 186 + 64 * (1.0 - depth)
                        px[x, y] = (clamp(r), clamp(g), clamp(b), 245)
                else:
                    px[x, y] = (204, 228, 255, 92)

    # Ornate gold collar charm & shoulder filigree
    d.line([(11, 10), (20, 10)], fill=(238, 196, 102, 255))
    d.point((15, 11), fill=(255, 232, 148, 255))
    d.point((16, 11), fill=(255, 232, 148, 255))
    d.line([(11, 28), (20, 28)], fill=(212, 172, 92, 255))

    # Rising luminous bubble + crisp specular glare
    bx = 12 + (frame_idx * 2) % 8
    by = 25 - (frame_idx * 2) % 10
    if 16 <= by <= 25 and px[bx, by][3] > 180:
        px[bx, by] = (255, 240, 255, 255)
    for gx, gy in [(9, 16), (9, 17), (9, 18), (10, 15), (10, 19)]:
        px[gx, gy] = (255, 255, 255, 225)
    if frame_idx in (0, 4):
        d.line([(23, 8), (27, 8)], fill=(236, 182, 255, 255))
        d.line([(25, 6), (25, 10)], fill=(236, 182, 255, 255))
    return im


def draw_aether_bucket_frame(frame_idx: int) -> Image.Image:
    """Detailed shaded forged iron-silver bucket brimming with luminous animated Aether."""
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    px = im.load()
    d = ImageDraw.Draw(im)
    phase = frame_idx * (math.tau / 8.0)

    # Arched handle
    d.arc([7, 2, 24, 18], 190, 350, fill=(64, 68, 92, 255), width=2)
    d.arc([8, 3, 23, 17], 205, 335, fill=(176, 190, 222, 255), width=1)

    # Tapered forged bucket body with brushed metallic shading
    for y in range(13, 28):
        t = (y - 13) / 14.0
        hw = int(round(9.8 - t * 2.6))
        x0, x1 = 16 - hw, 15 + hw
        for x in range(x0, x1 + 1):
            if x == x0 or x == x1 or y == 27:
                px[x, y] = (32, 34, 52, 255)
            else:
                u = (x - x0) / max(1, x1 - x0)
                sheen = math.sin(u * math.pi)
                band = (y in (18, 24))
                if band:
                    # Subtle forged rim bands
                    col = (clamp(62 + 86 * sheen), clamp(68 + 92 * sheen), clamp(96 + 98 * sheen), 255)
                else:
                    # Cool brushed steel gradient (bright upper-left highlight)
                    lit = 1.0 - abs(u - 0.30) * 1.15
                    lit = max(0.15, lit)
                    col = (clamp(72 + 128 * lit), clamp(82 + 132 * lit), clamp(108 + 130 * lit), 255)
                px[x, y] = col

    # Oval rim lip & brimming glowing violet Aether pool surface
    for y in range(9, 16):
        dy = (y - 12.2) / 3.2
        hw = int(round(10.0 * math.sqrt(max(0.0, 1.0 - dy * dy))))
        x0, x1 = 16 - hw, 15 + hw
        for x in range(x0, x1 + 1):
            if x == x0 or x == x1 or (y == 9 and abs(x - 16) <= 8) or (y == 15 and abs(x - 16) <= 7):
                px[x, y] = (46, 52, 76, 255)
            elif abs(dy) > 0.72:
                px[x, y] = (188, 204, 232, 255)
            else:
                swirl = math.sin(phase + x * 0.62 - y * 0.9)
                crest = math.cos(phase * 1.0 + x * 0.45 + y * 0.5)
                if swirl > 0.52:
                    px[x, y] = (248, 210, 255, 255)
                elif crest > 0.35:
                    px[x, y] = (196, 98, 255, 255)
                else:
                    px[x, y] = (128, 36, 218, 255)

    # Tiny overflowing luminous droplet on front lip + rising sparkles
    drop_y = 16 + (frame_idx % 4)
    if drop_y < 21:
        px[19, drop_y] = (212, 118, 255, 255)
    sx = 10 + (frame_idx * 3) % 12
    sy = 7 - (frame_idx % 3)
    d.point((sx, sy), fill=(246, 206, 255, 235))
    return im


def draw_mana_core_frame(frame_idx: int) -> Image.Image:
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    px = im.load()
    d = ImageDraw.Draw(im)
    phase = frame_idx * (math.tau / 8.0)
    pulse = 0.5 + 0.5 * math.sin(phase)
    # Outer silver-gold astrolabe cage rings
    d.ellipse([4, 9, 27, 22], outline=(218, 178, 96, 255), width=2)
    d.ellipse([9, 4, 22, 27], outline=(168, 188, 228, 255), width=2)
    # Glowing arcane core sphere
    for y in range(9, 23):
        for x in range(9, 23):
            dist = math.hypot(x - 15.5, y - 15.5) / 6.6
            if dist > 1.0:
                continue
            r = 88 + 148 * (1 - dist) + 28 * pulse
            g = 128 + 118 * (1 - dist)
            b = 255
            px[x, y] = (clamp(r), clamp(g), clamp(b), 255)
    d.point((14, 14), fill=(255, 255, 255, 255))
    d.point((15, 13), fill=(235, 250, 255, 255))
    return im


def draw_pure_crystal_frame(frame_idx: int) -> Image.Image:
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    phase = frame_idx * (math.tau / 8.0)
    # Left & Right prismatic flank spires
    d.polygon([(4, 21), (9, 8), (14, 17), (12, 27), (6, 26)], fill=(122, 188, 255, 255), outline=(28, 36, 92, 255))
    d.polygon([(27, 21), (22, 8), (17, 17), (19, 27), (25, 26)], fill=(176, 118, 255, 255), outline=(44, 24, 92, 255))
    # Tall central pearlescent-cyan-violet master crystal spire
    d.polygon([(16, 2), (22, 12), (20, 27), (16, 29), (12, 27), (10, 12)], fill=(186, 224, 255, 255), outline=(36, 30, 96, 255))
    d.polygon([(16, 3), (16, 28), (12, 26), (11, 12)], fill=(242, 248, 255, 255))
    d.polygon([(16, 10), (21, 12), (19, 26), (16, 28)], fill=(192, 132, 255, 255))
    # Animated prism glint
    gx = 13 + round(math.sin(phase) * 3)
    gy = 10 + round(math.cos(phase) * 3)
    d.line([(gx - 2, gy), (gx + 2, gy)], fill=(255, 255, 255, 245))
    d.line([(gx, gy - 2), (gx, gy + 2)], fill=(255, 255, 255, 245))
    return im


def draw_mana_concentrate_frame(frame_idx: int) -> Image.Image:
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    phase = frame_idx * (math.tau / 8.0)
    # Slender royal gilded ampoule
    d.rectangle([13, 2, 18, 5], fill=(228, 186, 92, 255), outline=(62, 42, 18, 255))
    d.polygon([(11, 7), (20, 7), (22, 22), (16, 29), (9, 22)], fill=(24, 34, 78, 220), outline=(42, 32, 72, 255))
    # Swirling electric azure-violet fluid inside
    for y in range(11, 27):
        hw = 7 - max(0, y - 21)
        for x in range(16 - hw, 15 + hw):
            w = math.sin(phase + x * 0.6 + y * 0.45)
            col = (128, 212, 255, 255) if w > 0.35 else (164, 76, 255, 255) if w < -0.25 else (82, 118, 255, 255)
            im.putpixel((x, y), col)
    d.line([(10, 12), (10, 21)], fill=(238, 248, 255, 220))
    d.rectangle([11, 6, 20, 8], fill=(236, 194, 98, 255))
    d.line([(12, 22), (19, 22)], fill=(236, 194, 98, 255))
    return im


def draw_essence(palette) -> Image.Image:
    """Richly shaded elemental essence droplet/spirit orb."""
    edge, deep, mid, bright, hi = palette
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    px = im.load()
    for y in range(4, 28):
        for x in range(6, 26):
            dy = (y - 17.5) / 9.2
            taper = max(0.28, 1.0 - max(0.0, (14.5 - y) / 13.0))
            dx = (x - 15.5) / (8.4 * taper)
            r = math.hypot(dx, dy)
            if r > 1.0:
                continue
            if r > 0.88:
                px[x, y] = (*edge, 255)
            elif r > 0.68:
                px[x, y] = (*deep, 255)
            elif r > 0.40:
                px[x, y] = (*mid, 255)
            else:
                px[x, y] = (*bright, 255)
    # Specular glint & tiny orbiting mote
    for sx, sy in [(12, 14), (13, 13), (12, 15)]:
        px[sx, sy] = (*hi, 255)
    px[23, 9] = (*bright, 235)
    px[8, 11] = (*hi, 220)
    return im


def draw_prism(palette) -> Image.Image:
    """Ornate faceted elemental prism framed in gold/obsidian filigree."""
    edge, deep, mid, bright, hi = palette
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    # Back gold filigree halo diamond
    d.polygon([(16, 2), (29, 16), (16, 29), (3, 16)], outline=(232, 188, 92, 255))
    # Main faceted diamond prism
    d.polygon([(16, 4), (26, 16), (16, 27), (6, 16)], fill=(*deep, 255), outline=(*edge, 255))
    d.polygon([(16, 5), (16, 16), (7, 16)], fill=(*hi, 255))
    d.polygon([(16, 5), (25, 16), (16, 16)], fill=(*bright, 255))
    d.polygon([(16, 16), (16, 26), (7, 16)], fill=(*mid, 255))
    d.polygon([(16, 16), (25, 16), (16, 26)], fill=(*deep, 255))
    # Filigree corner pins
    for cx, cy in [(16, 2), (29, 16), (16, 29), (3, 16)]:
        d.rectangle([cx - 1, cy - 1, cx + 1, cy + 1], fill=(248, 214, 118, 255))
    return im


def build_all_items():
    out = {}
    shell = draw_crystal_shell()
    shell.save(ITEM_TEX / "crystal_shell.png")
    out["crystal_shell"] = shell

    glass = draw_high_density_glass()
    glass.save(ITEM_TEX / "luminous_matrix.png")
    out["luminous_matrix"] = glass

    for name, fn in [
        ("aether_bottle", draw_aether_bottle_frame),
        ("aether_bucket", draw_aether_bucket_frame),
        ("mana_core", draw_mana_core_frame),
        ("pure_crystal", draw_pure_crystal_frame),
        ("mana_concentrate", draw_mana_concentrate_frame),
    ]:
        sheet = Image.new("RGBA", (32, 32 * 8), (0, 0, 0, 0))
        for i in range(8):
            fr = fn(i)
            sheet.paste(fr, (0, i * 32))
            if i == 0:
                out[name] = fr
        sheet.save(ITEM_TEX / f"{name}.png")
        (ITEM_TEX / f"{name}.png.mcmeta").write_text(
            json.dumps({"animation": {"frametime": 2, "interpolate": True}}, indent=2) + "\n", encoding="utf-8"
        )

    palettes = {
        "nature": ((18, 52, 26), (34, 108, 48), (68, 192, 92), (168, 248, 134), (242, 255, 212)),
        "space": ((26, 22, 68), (58, 48, 152), (88, 138, 236), (134, 228, 255), (228, 248, 255)),
        "order": ((76, 52, 16), (168, 118, 28), (236, 186, 58), (255, 234, 132), (255, 252, 228)),
        "chaos": ((46, 10, 22), (124, 16, 42), (208, 28, 68), (255, 86, 124), (255, 206, 218)),
    }
    for el, pal in palettes.items():
        e = draw_essence(pal)
        e.save(ITEM_TEX / f"{el}_essence.png")
        out[f"{el}_essence"] = e
        pr = draw_prism(pal)
        pr.save(ITEM_TEX / f"{el}_prism.png")
        out[f"{el}_prism"] = pr
    return out


def make_preview(a0, a4, af, items):
    W, H = 1360, 760
    canvas = Image.new("RGBA", (W, H), (14, 10, 24, 255))
    d = ImageDraw.Draw(canvas)
    title_f = load_font(22)
    sec_f = load_font(15)
    lbl_f = load_font(12)

    d.text((28, 18), "魔石の洞窟 — エーテル液体＆改変素材アイコン一覧プレビュー",
           fill=(232, 214, 255), font=title_f)
    d.text((28, 48), "晶殻（水色×紺の殻） / 高濃度ガラス（青主体の四角板） / エーテル瓶・バケツ（発光アニメーション） / 4属性素材",
           fill=(182, 198, 228), font=lbl_f)

    # Top row: Aether fluids + hero highlights (crystal_shell, luminous_matrix, aether_bottle, aether_bucket)
    d.rounded_rectangle([28, 84, 340, 326], radius=10, fill=(22, 16, 38, 255), outline=(126, 78, 218, 255), width=2)
    d.text((44, 96), "エーテル液体 (32x512, 16F)", fill=(226, 202, 255), font=sec_f)
    for i, (im, lbl) in enumerate([(a0, "静止 F0"), (a4, "静止 F4"), (af, "流動 F0")]):
        bx = 44 + i * 96
        canvas.alpha_composite(im.resize((84, 84), Image.Resampling.NEAREST), (bx, 134))
        d.text((bx + 42, 228), lbl, fill=(208, 196, 232), font=lbl_f, anchor="mt")
    d.text((184, 272), "発光・うねり・クリスタル共鳴粒子", fill=(214, 178, 255), font=lbl_f, anchor="mt")

    heroes = [
        ("crystal_shell", "晶殻\n(水色×紺の殻)"),
        ("luminous_matrix", "高濃度ガラス\n(青・四角ガラス板)"),
        ("aether_bottle", "エーテルの瓶\n(8Fアニメ)"),
        ("aether_bucket", "エーテル入りバケツ\n(8Fアニメ)"),
    ]
    d.rounded_rectangle([360, 84, 1332, 326], radius=10, fill=(22, 16, 38, 255), outline=(92, 148, 228, 255), width=2)
    d.text((380, 96), "主要改変素材 (32x32 -> x4.5 Zoom)", fill=(198, 232, 255), font=sec_f)
    for i, (key, lbl) in enumerate(heroes):
        bx = 392 + i * 234
        ix, iy = bx + 42, 132
        for cy in range(0, 128, 16):
            for cx in range(0, 128, 16):
                c = (38, 30, 56, 255) if ((cx // 16 + cy // 16) % 2 == 0) else (24, 18, 40, 255)
                d.rectangle([ix + cx, iy + cy, ix + cx + 15, iy + cy + 15], fill=c)
        canvas.alpha_composite(items[key].resize((128, 128), Image.Resampling.NEAREST), (ix, iy))
        d.multiline_text((bx + 106, 268), lbl, fill=(224, 238, 255), font=lbl_f, anchor="ma", align="center")

    # Bottom row: remaining 11 items
    d.rounded_rectangle([28, 348, 1332, 728], radius=10, fill=(22, 16, 38, 255), outline=(126, 78, 218, 255), width=2)
    d.text((48, 362), "魔石の洞窟 その他全素材アイコン (32x32 -> x3.5 Zoom)", fill=(226, 202, 255), font=sec_f)
    rest = [
        ("mana_core", "魔力核(8F)"), ("pure_crystal", "高純度魔石(8F)"), ("mana_concentrate", "濃縮魔力液(8F)"),
        ("nature_essence", "自然エッセンス"), ("space_essence", "空間エッセンス"),
        ("order_essence", "秩序エッセンス"), ("chaos_essence", "混沌エッセンス"),
        ("nature_prism", "自然の輝晶"), ("space_prism", "空間の輝晶"),
        ("order_prism", "秩序の輝晶"), ("chaos_prism", "混沌の輝晶"),
    ]
    for i, (key, lbl) in enumerate(rest):
        col = i % 6
        row = i // 6
        bx = 52 + col * 212
        by = 404 + row * 158
        ix, iy = bx + 44, by + 6
        for cy in range(0, 108, 12):
            for cx in range(0, 108, 12):
                c = (38, 30, 56, 255) if ((cx // 12 + cy // 12) % 2 == 0) else (24, 18, 40, 255)
                d.rectangle([ix + cx, iy + cy, ix + cx + 11, iy + cy + 11], fill=c)
        canvas.alpha_composite(items[key].resize((108, 108), Image.Resampling.NEAREST), (ix, iy))
        d.text((bx + 98, by + 122), lbl, fill=(224, 214, 242), font=lbl_f, anchor="mt")

    out = canvas.convert("RGB")
    for p in PREVIEW_DIRS:
        out.save(p / "cavern_items_and_aether_preview.png")
    print("Saved cavern_items_and_aether_preview.png")


if __name__ == "__main__":
    a0, a4, af = build_aether_fluids()
    items = build_all_items()
    make_preview(a0, a4, af, items)
