"""Generate animated Queen's Rose item texture, item model, custom crimson-obsidian-gold
ability UI atlas (5 icons), Gothic rose-thorn & bat-wing motif brackets, and preview sheet.
Run from Solarion root with Pillow + NumPy: python tools/queens_rose_art.py
"""
from __future__ import annotations

import json
import math
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/solarion"
TEX_ITEM = ASSETS / "textures/item"
TEX_GUI = ASSETS / "textures/gui"
MODELS_ITEM = ASSETS / "models/item"
PREVIEW_DIRS = [
    ROOT / "build/weapon_previews",
    Path(r"C:/Users/hosshi/.gemini/antigravity/brain/9d24963a-da7b-4077-93d2-353cf25f61cc/weapon_previews"),
]

for p in (TEX_ITEM, TEX_GUI, MODELS_ITEM, *PREVIEW_DIRS):
    p.mkdir(parents=True, exist_ok=True)


def clamp(v, lo=0, hi=255):
    return max(lo, min(hi, int(round(v))))


def draw_queens_rose_frame(frame_idx: int) -> Image.Image:
    """32x32 frame: sculptural crimson velvet rose wrapped in ominous flickering black/crimson aura."""
    W = H = 32
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    px = img.load()
    phase = frame_idx * (math.tau / 8.0)

    # 1. Ominous pitch-black & dark-crimson flickering aura behind the rose
    cx, cy = 16.0, 12.6
    for y in range(H):
        for x in range(W):
            dx = x - cx
            dy = y - cy
            ang = math.atan2(dy, dx)
            dist = math.hypot(dx * 0.94, dy * 1.04)

            # Flickering jagged dark flame/tendril radius
            tendril = (
                1.8 * math.sin(ang * 5.0 - phase * 1.0)
                + 1.3 * math.cos(ang * 3.0 + phase * 2.0)
                + 0.9 * math.sin(ang * 7.0 + phase * 1.0 + y * 0.25)
            )
            rise = max(0.0, -dy) * 0.14
            outer_r = 10.6 + tendril + rise
            # Elongate slightly downward along stem
            stem_d = abs(x - (16.0 - (y - 16.0) * 0.18))
            if y > 16 and y < 29:
                stem_r = 5.4 + 1.0 * math.sin(y * 0.65 - phase * 2.0)
                stem_cov = max(0.0, 1.0 - stem_d / stem_r) * (1.0 - (y - 16.0) / 14.5)
            else:
                stem_cov = 0.0

            aura_cov = max(stem_cov, max(0.0, 1.0 - max(0.0, dist - 5.2) / max(1.0, outer_r - 5.2)))
            if aura_cov > 0.12:
                # Pitch obsidian outer wisps with eerie dark-crimson inner glow
                inner = max(0.0, 1.0 - dist / 10.8)
                flick = 0.5 + 0.5 * math.sin(ang * 4.0 + phase * 2.0 + dist * 0.45)
                if aura_cov < 0.42:
                    # Pure ominous black smoke wisps
                    r = 10 + 18 * flick * inner
                    g = 3 + 4 * inner
                    b = 12 + 10 * inner
                    a = clamp(120 + aura_cov * 230)
                elif aura_cov < 0.72:
                    # Blackened blood-crimson shroud
                    r = 46 + 98 * inner * (0.65 + 0.35 * flick)
                    g = 5 + 10 * inner
                    b = 16 + 22 * inner
                    a = clamp(168 + aura_cov * 90)
                else:
                    # Saturated eerie dark-crimson halo hugging petals
                    r = 96 + 88 * flick * inner
                    g = 8 + 14 * inner
                    b = 26 + 24 * inner
                    a = clamp(210 + aura_cov * 45)
                px[x, y] = (clamp(r), clamp(g), clamp(b), a)

    # Floating dark-crimson embers & shadow motes orbiting upward
    motes = [
        (0, 6.2, 11.2, (255, 58, 92, 235)),
        (1, 25.0, 9.5, (18, 4, 16, 230)),
        (2, 8.8, 5.2, (255, 112, 134, 240)),
        (3, 23.4, 14.0, (205, 18, 52, 225)),
        (4, 12.2, 3.0, (255, 76, 108, 220)),
        (5, 22.0, 4.8, (20, 4, 18, 235)),
        (6, 5.5, 16.5, (190, 14, 46, 215)),
        (7, 25.8, 17.8, (255, 92, 118, 215)),
    ]
    for seed, bx, by, col in motes:
        t = ((frame_idx + seed) % 8) / 8.0
        mx = clamp(round(bx + math.sin(phase + seed * 1.4) * 1.3), 1, W - 2)
        my = clamp(round(by - t * 4.5), 1, H - 2)
        if px[mx, my][3] < 230:
            px[mx, my] = col
        if seed % 2 == 0 and t < 0.6 and my + 1 < H:
            px[mx, my + 1] = (col[0] // 2, col[1] // 2, col[2] // 2, 170)

    d = ImageDraw.Draw(img)

    # 2. Thorny obsidian-emerald stem (curved gracefully)
    stem_pts = [
        (16, 18), (16, 19), (15, 20), (15, 21), (15, 22),
        (14, 23), (14, 24), (14, 25), (13, 26), (13, 27), (12, 28), (12, 29),
    ]
    for i, (sx, sy) in enumerate(stem_pts):
        d.point((sx - 1, sy), fill=(18, 14, 20, 255))
        d.point((sx, sy), fill=(42, 62, 48, 255) if i < 6 else (32, 44, 36, 255))
        d.point((sx + 1, sy), fill=(68, 92, 68, 255) if i % 2 == 0 else (26, 36, 30, 255))
        if i == 3:
            d.point((sx + 2, sy), fill=(184, 136, 56, 255))  # Gold-tipped thorn
            d.point((sx + 2, sy + 1), fill=(26, 12, 18, 255))
        if i == 6:
            d.point((sx - 2, sy), fill=(184, 136, 56, 255))
            d.point((sx - 2, sy + 1), fill=(26, 12, 18, 255))
        if i == 9:
            d.point((sx + 2, sy), fill=(142, 20, 44, 255))  # Blood-stained thorn

    # 3. Left & Right sculpted dark-emerald leaves with crimson-gold veins
    left_leaf = [
        (12, 21), (11, 20), (10, 20), (9, 20), (8, 21), (7, 22),
        (8, 23), (9, 23), (10, 23), (11, 23), (12, 22), (13, 22),
        (9, 21), (10, 21), (11, 21), (9, 22), (10, 22), (11, 22),
    ]
    for lx, ly in left_leaf:
        px[lx, ly] = (24, 42, 34, 255)
    for lx, ly in [(8, 21), (9, 21), (10, 21), (11, 21)]:
        px[lx, ly] = (54, 86, 62, 255)
    for lx, ly in [(9, 22), (10, 22), (11, 22), (12, 22)]:
        px[lx, ly] = (40, 66, 48, 255)
    px[7, 22] = (18, 26, 24, 255)
    px[10, 21] = (92, 126, 86, 255)
    px[8, 22] = (86, 22, 36, 255)

    right_leaf = [
        (17, 22), (18, 21), (19, 20), (20, 20), (21, 20), (22, 21),
        (21, 22), (20, 23), (19, 23), (18, 23), (17, 23), (16, 23),
        (18, 22), (19, 22), (20, 22), (19, 21), (20, 21),
    ]
    for rx, ry in right_leaf:
        px[rx, ry] = (22, 38, 32, 255)
    for rx, ry in [(19, 21), (20, 21), (21, 21)]:
        px[rx, ry] = (52, 82, 58, 255)
    for rx, ry in [(17, 22), (18, 22), (19, 22)]:
        px[rx, ry] = (38, 62, 46, 255)
    px[22, 21] = (16, 24, 22, 255)
    px[20, 21] = (86, 120, 82, 255)
    px[21, 22] = (98, 24, 40, 255)

    # Calyx (sepals cradling the crimson rose)
    for sx, sy in [(12, 17), (13, 18), (14, 18), (15, 19), (16, 19), (17, 19), (18, 18), (19, 18), (20, 17)]:
        px[sx, sy] = (32, 52, 38, 255)
    for sx, sy in [(13, 17), (15, 18), (16, 18), (17, 18), (19, 17)]:
        px[sx, sy] = (58, 86, 62, 255)
    px[11, 16] = (22, 34, 26, 255)
    px[21, 16] = (22, 34, 26, 255)

    # 4. Richly sculpted multi-petal crimson velvet rose blossom
    # Outer dark outline -> deep burgundy -> crimson velvet -> bright ruby edge -> golden specular shimmer
    rose_cx, rose_cy = 16.0, 11.8
    pulse = 0.06 * math.sin(phase)

    for y in range(4, 19):
        for x in range(8, 25):
            dx = (x - rose_cx) / 7.1
            dy = (y - rose_cy) / 6.2
            r = math.hypot(dx, dy)
            theta = math.atan2(dy, dx)

            # Organic ruffled 5-lobed rose silhouette
            ruffle = 0.10 * math.sin(theta * 5.0 + 0.4) + 0.05 * math.cos(theta * 3.0 - 0.8)
            edge_r = 1.0 + ruffle + (0.04 if y > 13 else 0.0)
            if r > edge_r:
                continue

            if r > edge_r - 0.13:
                # Crisp dark velvet outline
                px[x, y] = (34, 4, 12, 255)
                continue

            # Layered spiral petal folds
            spiral = r * 11.2 + theta * 1.15 + math.sin(theta * 3.0 + r * 4.0) * 0.42
            fold = math.sin(spiral)
            crease = fold < -0.52
            ridge = fold > 0.56

            # Light from upper-left
            lit = clamp((0.55 - dx * 0.35 - dy * 0.42) * 1.0, 0.0, 1.0) if False else max(0.0, min(1.0, 0.55 - dx * 0.35 - dy * 0.42))

            if r < 0.24:
                # Deep abyssal crimson-black rose heart
                col = (58, 4, 18, 255) if crease else (112, 8, 28, 255)
                if r < 0.14 and lit > 0.55:
                    col = (212, 34, 62, 255)
            elif crease:
                # Deep shadow fold between petals
                col = (74, 6, 22, 255)
            elif ridge:
                # Bright glowing ruby-crimson petal lip
                rr = 205 + 48 * lit + 10 * pulse
                gg = 26 + 52 * (lit ** 1.6)
                bb = 54 + 44 * (lit ** 1.8)
                col = (clamp(rr), clamp(gg), clamp(bb), 255)
            else:
                # Velvet crimson petal body
                rr = 128 + 78 * lit
                gg = 10 + 18 * lit
                bb = 30 + 24 * lit
                col = (clamp(rr), clamp(gg), clamp(bb), 255)

            px[x, y] = col

    # Subtle animated royal ruby-gold glint traversing the upper petal lip
    glint_pts = [
        (13, 7), (14, 7), (15, 6), (17, 7), (18, 8), (19, 9), (14, 9), (16, 10)
    ]
    gx, gy = glint_pts[frame_idx % len(glint_pts)]
    if px[gx, gy][3] == 255:
        px[gx, gy] = (255, 214, 186, 255)
    # Tiny bright specular dot on left upper petal always present
    px[12, 9] = (255, 168, 178, 255)
    px[13, 8] = (255, 132, 152, 255)

    return img


def make_item_assets():
    sheet = Image.new("RGBA", (32, 32 * 8), (0, 0, 0, 0))
    frames = []
    for i in range(8):
        fr = draw_queens_rose_frame(i)
        frames.append(fr)
        sheet.paste(fr, (0, i * 32))
    sheet.save(TEX_ITEM / "queens_rose.png")
    (TEX_ITEM / "queens_rose.png.mcmeta").write_text(
        json.dumps({"animation": {"frametime": 2, "interpolate": True}}, indent=2) + "\n",
        encoding="utf-8",
    )
    (MODELS_ITEM / "queens_rose.json").write_text(
        json.dumps({
            "parent": "minecraft:item/generated",
            "textures": {"layer0": "solarion:item/queens_rose"},
        }, indent=2) + "\n",
        encoding="utf-8",
    )
    return frames


def draw_icon_blood_sea() -> Image.Image:
    im = Image.new("RGBA", (24, 24), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    # Deep night circular backing glow
    d.ellipse([2, 2, 21, 21], fill=(28, 6, 16, 210), outline=(120, 22, 42, 255))
    # Surging crimson blood tide layers
    for y in range(11, 20):
        for x in range(3, 21):
            if (x - 11.5) ** 2 + (y - 11.5) ** 2 <= 8.6 ** 2:
                w = 12.8 + math.sin(x * 0.72) * 1.4
                if y >= w:
                    col = (255, 86, 114, 255) if y < w + 1.3 else ((198, 16, 48, 255) if y < 16 else (118, 6, 26, 255))
                    im.putpixel((x, y), col)
    # High curling wave crest & droplet spray
    d.arc([4, 5, 19, 17], 205, 345, fill=(255, 116, 138, 255), width=2)
    d.point((7, 6), fill=(255, 188, 198, 255))
    d.point((16, 5), fill=(255, 152, 168, 255))
    d.point((12, 4), fill=(255, 228, 164, 255))
    d.point((11, 14), fill=(255, 198, 142, 255))
    return im


def draw_icon_vampire_sword() -> Image.Image:
    im = Image.new("RGBA", (24, 24), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    # Overhead crimson magic gate ring
    d.ellipse([4, 2, 19, 9], outline=(228, 42, 76, 255), width=1)
    d.ellipse([6, 3, 17, 8], outline=(255, 196, 110, 220), width=1)
    # Glowing crimson blade descending diagonally
    for i in range(13):
        bx = 12
        by = 5 + i
        im.putpixel((bx, by), (255, 232, 238, 255))
        if i > 0 and i < 11:
            im.putpixel((bx - 1, by), (255, 38, 72, 255))
            im.putpixel((bx + 1, by), (206, 18, 52, 255))
    # Crossguard & pommel
    d.line([(8, 7), (16, 7)], fill=(238, 194, 96, 255))
    d.rectangle([11, 4, 13, 6], fill=(92, 14, 30, 255))
    d.point((12, 3), fill=(255, 214, 128, 255))
    # Side mini blades
    for sx in (6, 18):
        d.line([(sx, 9), (sx, 16)], fill=(232, 38, 72, 220))
        d.point((sx, 17), fill=(255, 184, 198, 255))
    d.point((12, 19), fill=(255, 188, 202, 255))
    d.point((12, 20), fill=(255, 58, 92, 220))
    return im


def draw_icon_red_mist() -> Image.Image:
    im = Image.new("RGBA", (24, 24), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    # Swirling obsidian-crimson mist vortex
    d.ellipse([3, 3, 20, 20], fill=(32, 4, 14, 175))
    d.ellipse([5, 5, 18, 18], fill=(122, 10, 32, 195))
    d.ellipse([8, 7, 15, 16], fill=(214, 24, 58, 225))
    # Spiraling translucent crimson ribbons
    d.arc([2, 4, 21, 19], 10, 170, fill=(255, 68, 98, 240), width=2)
    d.arc([3, 6, 20, 21], 190, 350, fill=(142, 12, 38, 235), width=2)
    d.arc([6, 2, 18, 15], 220, 45, fill=(255, 148, 166, 235), width=1)
    # Piercing crimson eyes inside the mist
    d.point((10, 11), fill=(255, 228, 146, 255))
    d.point((14, 11), fill=(255, 228, 146, 255))
    return im


def draw_icon_apocalypse() -> Image.Image:
    im = Image.new("RGBA", (24, 24), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    # 4-tier sky astrolabe bars at top
    d.line([(2, 4), (21, 4)], fill=(255, 42, 74, 255))
    d.line([(4, 7), (19, 7)], fill=(255, 208, 108, 255))
    d.line([(6, 10), (17, 10)], fill=(255, 76, 106, 255))
    d.line([(9, 13), (14, 13)], fill=(255, 174, 192, 255))
    # Descending crimson judgment pillar
    d.rectangle([10, 5, 13, 21], fill=(224, 18, 52, 235))
    d.rectangle([11, 4, 12, 21], fill=(255, 234, 210, 255))
    # Side secondary pillars
    d.line([(6, 8), (6, 19)], fill=(238, 42, 72, 200))
    d.line([(17, 8), (17, 19)], fill=(238, 42, 72, 200))
    # Ground flare
    d.ellipse([5, 18, 18, 22], fill=(255, 36, 72, 185))
    d.line([(7, 20), (16, 20)], fill=(255, 220, 142, 255))
    return im


def draw_icon_red_devil() -> Image.Image:
    im = Image.new("RGBA", (24, 24), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    # Upright crimson reticle magic gate in background
    d.ellipse([2, 2, 21, 21], outline=(218, 32, 64, 225), width=1)
    d.polygon([(12, 3), (20, 12), (12, 20), (4, 12)], outline=(255, 198, 96, 210))
    d.ellipse([6, 6, 17, 17], outline=(255, 76, 108, 220), width=1)
    # Glowing crimson demonic lance piercing diagonally lower-left -> upper-right
    for i in range(16):
        lx = 4 + i
        ly = 19 - i
        im.putpixel((lx, ly), (255, 242, 232, 255))
        if lx - 1 >= 0:
            im.putpixel((lx - 1, ly), (255, 38, 68, 245))
        if ly + 1 < 24:
            im.putpixel((lx, ly + 1), (186, 12, 42, 240))
    # Blazing spearhead & twin side barbs at top-right
    d.polygon([(21, 2), (14, 5), (17, 8)], fill=(255, 58, 86, 255))
    d.polygon([(21, 2), (19, 9), (16, 6)], fill=(255, 134, 118, 255))
    d.point((20, 3), fill=(255, 250, 230, 255))
    # Crossbar crown guard
    d.line([(13, 6), (17, 10)], fill=(242, 194, 88, 255))
    d.point((5, 18), fill=(255, 206, 120, 255))
    return im


def draw_icon_emblem() -> Image.Image:
    # Royal Queen's Rose emblem scaled cleanly to 24x24
    base = draw_queens_rose_frame(0)
    cropped = base.crop((4, 2, 28, 26))
    d = ImageDraw.Draw(cropped)
    # Gold diamond frame corners
    for cx, cy in [(1, 1), (22, 1), (1, 22), (22, 22)]:
        d.point((cx, cy), fill=(255, 218, 118, 255))
    return cropped


def make_ability_ui():
    atlas = Image.new("RGBA", (144, 24), (0, 0, 0, 0))
    icons = [
        draw_icon_blood_sea(),
        draw_icon_vampire_sword(),
        draw_icon_red_mist(),
        draw_icon_red_devil(),
        draw_icon_apocalypse(),
        draw_icon_emblem(),
    ]
    for i, ic in enumerate(icons):
        atlas.paste(ic, (i * 24, 0))
    atlas.save(TEX_GUI / "queens_rose_abilities.png")

    # Gothic rose-thorn & bat-wing brackets (72x32: left 36x32 + mirrored right 36x32)
    left = Image.new("RGBA", (36, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(left)
    # Sweeping obsidian-crimson bat wing silhouette
    wing = [
        (35, 6), (26, 4), (16, 2), (6, 4), (2, 10),
        (9, 13), (6, 19), (14, 20), (16, 27), (24, 24), (35, 26),
    ]
    d.polygon(wing, fill=(32, 6, 16, 245), outline=(146, 20, 46, 255))
    # Inner velvet crimson web
    inner = [(34, 9), (24, 7), (14, 6), (7, 10), (14, 15), (16, 22), (26, 20), (34, 22)]
    d.polygon(inner, fill=(98, 12, 30, 220))
    # Royal gold filigree ribs & thorn crest
    d.line([(35, 8), (22, 6), (11, 5), (4, 10)], fill=(232, 186, 84, 255))
    d.line([(35, 16), (22, 14), (10, 14)], fill=(198, 148, 62, 235))
    d.line([(35, 24), (22, 22), (16, 25)], fill=(166, 118, 48, 220))
    # Glowing crimson rose jewel near frame join
    d.ellipse([27, 11, 33, 19], fill=(182, 16, 48, 255), outline=(255, 212, 120, 255))
    d.point((29, 13), fill=(255, 168, 184, 255))
    d.point((30, 14), fill=(255, 92, 118, 255))

    motif = Image.new("RGBA", (72, 32), (0, 0, 0, 0))
    motif.paste(left, (0, 0))
    motif.paste(left.transpose(Image.Transpose.FLIP_LEFT_RIGHT), (36, 0))
    motif.save(TEX_GUI / "queens_rose_motif.png")
    return icons, motif


def load_font(size):
    for p in (r"C:\Windows\Fonts\meiryob.ttc", r"C:\Windows\Fonts\msgothic.ttc", r"C:\Windows\Fonts\arialbd.ttf"):
        if Path(p).exists():
            return ImageFont.truetype(p, size)
    return ImageFont.load_default()


def make_preview(frames, icons, motif):
    W, H = 1280, 740
    canvas = Image.new("RGBA", (W, H), (14, 9, 20, 255))
    d = ImageDraw.Draw(canvas)
    title_f = load_font(22)
    sec_f = load_font(15)
    lbl_f = load_font(12)

    d.text((28, 18), "女王のバラ (Queen's Rose) — Animated Item, Ability Icons & HUD Motif Preview",
           fill=(255, 218, 166), font=title_f)
    d.text((28, 48), "Item: 32x256 (8 frames, frametime=2, interpolate=true)  |  HUD Atlas: 144x24 (6 icons)  |  Motif: 72x32",
           fill=(196, 178, 208), font=lbl_f)

    # Panel 1: Hero zoomed view of frame 0 & frame 4 (dark aura flickering!)
    d.rounded_rectangle([28, 86, 470, 410], radius=10, fill=(22, 14, 30, 255), outline=(138, 36, 62, 255), width=2)
    d.text((46, 98), "Hero Item Zoom (x6) — Frame 0 vs Frame 4", fill=(255, 204, 216), font=sec_f)
    hero0 = frames[0].resize((192, 192), Image.Resampling.NEAREST)
    hero4 = frames[4].resize((192, 192), Image.Resampling.NEAREST)
    canvas.alpha_composite(hero0, (48, 134))
    canvas.alpha_composite(hero4, (260, 134))
    d.text((144, 344), "Frame 0 (32x32 -> 192x192)", fill=(226, 204, 214), font=lbl_f, anchor="mt")
    d.text((356, 344), "Frame 4 (オーラ揺らめき)", fill=(226, 204, 214), font=lbl_f, anchor="mt")
    d.text((249, 376), "tooltip: 「復活の時…」 (ゲージバー非表示)", fill=(255, 212, 148), font=lbl_f, anchor="mt")

    # Panel 2: All 8 animated frames strip
    d.rounded_rectangle([490, 86, 1252, 260], radius=10, fill=(22, 14, 30, 255), outline=(138, 36, 62, 255), width=2)
    d.text((510, 98), "All 8 Animation Frames (x2.5 Preview)", fill=(255, 204, 216), font=sec_f)
    for i, fr in enumerate(frames):
        fx = 510 + i * 91
        d.rounded_rectangle([fx, 132, fx + 84, 216], radius=6, fill=(32, 22, 42, 255), outline=(88, 32, 48, 255))
        canvas.alpha_composite(fr.resize((80, 80), Image.Resampling.NEAREST), (fx + 2, 134))
        d.text((fx + 42, 224), f"F{i}", fill=(224, 204, 216), font=lbl_f, anchor="mt")

    # Panel 3: HUD Motif bracket preview
    d.rounded_rectangle([490, 278, 1252, 410], radius=10, fill=(22, 14, 30, 255), outline=(138, 36, 62, 255), width=2)
    d.text((510, 290), "Custom HUD Motif Brackets (queens_rose_motif.png, x2.5)", fill=(255, 204, 216), font=sec_f)
    m_zoom = motif.resize((motif.width * 2, motif.height * 2), Image.Resampling.NEAREST)
    canvas.alpha_composite(m_zoom.crop((0, 0, 72, 64)), (512, 326))
    d.rounded_rectangle([588, 330, 1154, 386], radius=4, fill=(30, 8, 18, 255), outline=(232, 186, 84, 255), width=2)
    d.text((871, 358), "1 血の海  |  2 ヴァンパイアソード  |  3 赤霧化  |  4 レッドデビル  |  5 アポカリプス",
           fill=(255, 228, 214), font=lbl_f, anchor="mm")
    canvas.alpha_composite(m_zoom.crop((72, 0, 144, 64)), (1158, 326))

    # Panel 4: All 6 zoomed ability icons (x4.5)
    d.rounded_rectangle([28, 430, 1252, 708], radius=10, fill=(22, 14, 30, 255), outline=(138, 36, 62, 255), width=2)
    d.text((48, 444), "Ability HUD Icons (queens_rose_abilities.png, 24x24 -> x4.5 Zoom)", fill=(255, 204, 216), font=sec_f)
    labels = [
        ("0: 血の海", "混沌 / 威力33 / MP40 / 6s"),
        ("1: ヴァンパイアソード", "混沌 / 威力20×5 / MP60 / 4s"),
        ("2: 赤霧化", "空間 / 無敵・飛行10s / MP100"),
        ("3: レッドデビル", "混沌 / 威力100 / MP100 / 15s"),
        ("4: アポカリプス", "混沌 / 自頭上4層13s / MP150"),
        ("5: 女王の紋章", "左HUDエンブレム (X解除)"),
    ]
    for i, (ic, (title, sub)) in enumerate(zip(icons, labels)):
        bx = 44 + i * 200
        d.rounded_rectangle([bx, 484, bx + 188, 686], radius=8, fill=(32, 20, 40, 255), outline=(108, 38, 58, 255), width=2)
        ic_box_x, ic_box_y = bx + 40, 502
        for cy in range(0, 108, 12):
            for cx in range(0, 108, 12):
                c = (44, 30, 52, 255) if ((cx // 12 + cy // 12) % 2 == 0) else (28, 18, 36, 255)
                d.rectangle([ic_box_x + cx, ic_box_y + cy, ic_box_x + cx + 11, ic_box_y + cy + 11], fill=c)
        canvas.alpha_composite(ic.resize((108, 108), Image.Resampling.NEAREST), (ic_box_x, ic_box_y))
        d.text((bx + 94, 628), title, fill=(255, 224, 212), font=sec_f, anchor="mt")
        d.text((bx + 94, 654), sub, fill=(198, 182, 212), font=lbl_f, anchor="mt")

    out_img = canvas.convert("RGB")
    for p in PREVIEW_DIRS:
        out_img.save(p / "queens_rose_preview.png")
    print("Saved queens_rose_preview.png")


if __name__ == "__main__":
    frames = make_item_assets()
    icons, motif = make_ability_ui()
    make_preview(frames, icons, motif)
