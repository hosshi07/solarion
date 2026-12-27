#!/usr/bin/env python3
"""Generate 4 animated 2D Star-Named terrain-destruction weapon/item textures (32x32 x 12 frames),
.mcmeta files, 2D item JSON models, and a preview sheet with animation frames,
Inventory/1P handheld framing, and terrain-destruction shape diagrams.
"""
from __future__ import annotations

import json
import math
import random
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
TEX_ITEM = ROOT / "src/main/resources/assets/solarion/textures/item"
MOD_ITEM = ROOT / "src/main/resources/assets/solarion/models/item"
PREV_BUILD = ROOT / "build/astral_cavern_previews"
PREV_ART = Path(r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc\astral_cavern_previews")

for d in (TEX_ITEM, MOD_ITEM, PREV_BUILD, PREV_ART):
    d.mkdir(parents=True, exist_ok=True)


def clamp(v: float, lo: float = 0.0, hi: float = 255.0) -> int:
    return int(max(lo, min(hi, round(v))))


def rgba(c: tuple[int, int, int], a: int = 255) -> tuple[int, int, int, int]:
    return (clamp(c[0]), clamp(c[1]), clamp(c[2]), clamp(a))


def lerp_rgb(a: tuple[int, int, int], b: tuple[int, int, int], t: float) -> tuple[int, int, int]:
    t = max(0.0, min(1.0, t))
    return (clamp(a[0] + (b[0] - a[0]) * t), clamp(a[1] + (b[1] - a[1]) * t), clamp(a[2] + (b[2] - a[2]) * t))


def load_font(size: int) -> ImageFont.ImageFont:
    for fp in (
        "C:/Windows/Fonts/meiryo.ttc",
        "C:/Windows/Fonts/YuGothM.ttc",
        "C:/Windows/Fonts/msgothic.ttc",
        "C:/Windows/Fonts/arial.ttf",
    ):
        if Path(fp).exists():
            try:
                return ImageFont.truetype(fp, size)
            except OSError:
                pass
    return ImageFont.load_default()


def add_star_flare(
    img: Image.Image, cx: float, cy: float,
    arm: float, core_rgb: tuple[int, int, int], ray_rgb: tuple[int, int, int],
    diag_arm: float = 0.0, alpha_scale: float = 1.0,
) -> None:
    """Draw a crisp pixel-art diffraction star flare with soft corona halo."""
    ov = Image.new("RGBA", img.size, (0, 0, 0, 0))
    px = ov.load()
    w, h = img.size
    max_r = max(arm, diag_arm) + 2.0
    for y in range(max(0, int(cy - max_r)), min(h, int(cy + max_r + 1))):
        for x in range(max(0, int(cx - max_r)), min(w, int(cx + max_r + 1))):
            dx, dy = abs(x - cx), abs(y - cy)
            a_val = 0.0
            col = ray_rgb
            # Cardinal 4-point diffraction spikes
            if dx < 0.72 and dy <= arm:
                t = 1.0 - dy / max(0.5, arm)
                a_val = max(a_val, (t ** 0.75) * 245)
                col = lerp_rgb(ray_rgb, core_rgb, t)
            if dy < 0.72 and dx <= arm:
                t = 1.0 - dx / max(0.5, arm)
                a_val = max(a_val, (t ** 0.75) * 245)
                col = lerp_rgb(ray_rgb, core_rgb, t)
            # Optional diagonal 8-point starburst spikes
            if diag_arm > 0.5 and abs(dx - dy) < 0.85:
                rd = math.hypot(dx, dy)
                if rd <= diag_arm:
                    t = 1.0 - rd / diag_arm
                    a_val = max(a_val, (t ** 0.85) * 190)
                    col = lerp_rgb(ray_rgb, core_rgb, t * 0.7)
            # Soft radial corona
            dist = math.hypot(dx, dy)
            if dist <= 3.6:
                ht = 1.0 - dist / 3.6
                a_val = max(a_val, ht * 155)
                col = lerp_rgb(col, core_rgb, ht)
            if a_val > 8:
                px[x, y] = rgba(col, a_val * alpha_scale)
    img.alpha_composite(ov)


def save_anim_item(name: str, frames: list[Image.Image], parent: str) -> None:
    sheet = Image.new("RGBA", (32, 32 * len(frames)), (0, 0, 0, 0))
    for i, fr in enumerate(frames):
        sheet.paste(fr, (0, i * 32))
    sheet.save(TEX_ITEM / f"{name}.png")
    (TEX_ITEM / f"{name}.png.mcmeta").write_text(
        json.dumps({"animation": {"frametime": 2, "interpolate": True}}, indent=2) + "\n",
        encoding="utf-8",
    )
    (MOD_ITEM / f"{name}.json").write_text(
        json.dumps({"parent": parent, "textures": {"layer0": f"solarion:item/{name}"}}, indent=2) + "\n",
        encoding="utf-8",
    )


def make_sirius_lance() -> list[Image.Image]:
    """Piercing blue-white Sirius star lance w/ breathing 4-point diffraction spikes."""
    frames = []
    n = 12
    for fi in range(n):
        ph = fi * math.tau / n
        pulse = 0.5 + 0.5 * math.sin(ph)
        fr = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        d = ImageDraw.Draw(fr)
        # Long dark-indigo star shaft (bottom-left to top-right diagonal)
        d.line((4, 27, 21, 10), fill=rgba((14, 20, 48)), width=4)
        d.line((4, 27, 21, 10), fill=rgba((44, 68, 134)), width=2)
        # Drifting micro-stars up the shaft
        for k in range(4):
            t = ((fi / n) + k * 0.25) % 1.0
            sx = 5 + t * 15
            sy = 26 - t * 15
            d.point((int(sx), int(sy)), fill=rgba((168, 228, 255), int(150 + 100 * pulse)))
        # Silver-sapphire winged spear guard
        d.polygon([(14, 10), (19, 13), (22, 18), (18, 15)], fill=rgba((132, 198, 248)), outline=rgba((20, 32, 74)))
        # Sharp crystal-star spearhead
        d.polygon([(27, 4), (17, 9), (20, 12), (23, 15)], fill=rgba((172, 228, 255)), outline=rgba((28, 52, 118)))
        d.polygon([(27, 4), (19, 10), (22, 13)], fill=rgba((238, 252, 255)))
        # Breathing Sirius blue-white diffraction star flare at tip!
        add_star_flare(fr, 24.5, 6.5, 5.2 + 2.6 * pulse, (255, 255, 255), (96, 198, 255), diag_arm=2.4 + 1.2 * pulse)
        # Small counter-twinkle at pommel
        add_star_flare(fr, 4.5, 26.5, 2.2 + 1.1 * (1.0 - pulse), (232, 248, 255), (86, 168, 255))
        frames.append(fr)
    save_anim_item("sirius_lance", frames, "minecraft:item/handheld")
    return frames


def make_vega_breaker() -> list[Image.Image]:
    """Ominous jagged obsidian star-maul cradling a huge radiant blue star (Vega)."""
    frames = []
    n = 12
    for fi in range(n):
        ph = fi * math.tau / n
        pulse = 0.5 + 0.5 * math.sin(ph)
        alt_pulse = 0.5 + 0.5 * math.cos(ph)
        fr = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        d = ImageDraw.Draw(fr)

        # Soft ominous dark-indigo aura behind the shaft + large blue stellar corona behind the head
        aura = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        ap = aura.load()
        cx, cy = 20.5, 10.5
        for y in range(32):
            for x in range(32):
                dist = math.hypot(x - cx, y - cy)
                if dist <= 11.2 + pulse * 1.4:
                    t = 1.0 - dist / (11.2 + pulse * 1.4)
                    col = lerp_rgb((18, 56, 178), (118, 212, 255), t ** 0.9)
                    ap[x, y] = rgba(col, (t ** 1.45) * (160 + 55 * pulse))
        fr.alpha_composite(aura)

        # --- Sinister / ominous handle (まがまがしい手持ち部分) ---
        # Twisted, thorny dark-obsidian shaft from bottom-left (3,28) to cradle (16,15)
        d.line((3, 28, 16, 15), fill=rgba((8, 6, 18)), width=4)
        d.line((3, 28, 15, 16), fill=rgba((30, 18, 48)), width=2)
        # Jagged asymmetrical thorns & bony spikes protruding from shaft
        thorns = [
            [(5, 24), (2, 21), (7, 23)],
            [(9, 25), (12, 27), (10, 22)],
            [(8, 19), (5, 16), (11, 18)],
            [(13, 21), (16, 22), (14, 18)],
            [(11, 15), (9, 11), (14, 14)],
        ]
        for tri in thorns:
            d.polygon(tri, fill=rgba((18, 12, 32)), outline=rgba((6, 4, 14)))
        # Pulsing sinister dark-crimson/violet veins creeping along the grip
        vein_col = lerp_rgb((82, 22, 138), (192, 46, 142), alt_pulse)
        for k in range(5):
            t = 0.14 + k * 0.17
            vx = int(3 + t * 12 + (1 if k % 2 == 0 else -1))
            vy = int(28 - t * 12 + (1 if k % 2 == 1 else 0))
            fr.putpixel((clamp(vx, 0, 31), clamp(vy, 0, 31)), rgba(vein_col, 240))
            if vx + 1 < 32 and vy - 1 >= 0:
                fr.putpixel((vx + 1, vy - 1), rgba(lerp_rgb(vein_col, (96, 168, 255), 0.35), 210))
        # Spiked abyssal pommel
        d.polygon([(1, 30), (3, 24), (7, 27), (4, 30)], fill=rgba((14, 10, 26)), outline=rgba((48, 28, 86)))
        d.point((3, 27), fill=rgba((140, 62, 212), int(180 + 70 * alt_pulse)))

        # Rear curved obsidian claw prongs (behind the blue star)
        d.polygon([(13, 14), (10, 8), (12, 4), (14, 9), (16, 12)], fill=rgba((14, 12, 28)), outline=rgba((52, 42, 92)))
        d.polygon([(16, 16), (22, 19), (26, 17), (21, 15), (17, 13)], fill=rgba((14, 12, 28)), outline=rgba((52, 42, 92)))

        # --- Huge radiant blue star head (先端が大きな青い恒星) ---
        r_star = 6.9 + pulse * 0.55
        for y in range(1, 22):
            for x in range(10, 31):
                dx, dy = x - cx, y - cy
                dist = math.hypot(dx, dy)
                if dist <= r_star:
                    t = max(0.0, 1.0 - dist / r_star)
                    ang = math.atan2(dy, dx)
                    swirl = math.sin(ang * 3.0 + dist * 0.7 - ph * 2.0) * 0.14
                    k = max(0.0, min(1.0, t + swirl))
                    if k > 0.72:
                        c = lerp_rgb((152, 228, 255), (248, 253, 255), (k - 0.72) / 0.28)
                    elif k > 0.36:
                        c = lerp_rgb((36, 114, 242), (152, 228, 255), (k - 0.36) / 0.36)
                    else:
                        c = lerp_rgb((16, 42, 148), (36, 114, 242), k / 0.36)
                    fr.putpixel((x, y), rgba(c, 255))

        # Subtle stellar prominence arcs licking outward
        for k in range(3):
            a = ph + k * math.tau / 3.0
            px_p = cx + math.cos(a) * (r_star + 0.9)
            py_p = cy + math.sin(a) * (r_star + 0.9)
            d.ellipse((px_p - 1.1, py_p - 1.1, px_p + 1.1, py_p + 1.1),
                      fill=rgba((142, 224, 255), int(165 + 75 * pulse)))

        # Front dark claw talons clutching the base of the blue star
        d.polygon([(14, 15), (15, 11), (17, 13), (15, 17)], fill=rgba((10, 8, 22)), outline=rgba((92, 158, 245)))
        d.polygon([(16, 16), (19, 15), (18, 18), (15, 18)], fill=rgba((10, 8, 22)), outline=rgba((92, 158, 245)))

        # Crisp breathing 8-point blue-white diffraction star flare at Vega core!
        add_star_flare(fr, cx, cy, 5.4 + 2.6 * pulse, (255, 255, 255), (86, 194, 255),
                       diag_arm=3.6 + 1.5 * pulse, alpha_scale=0.92)
        frames.append(fr)
    save_anim_item("vega_breaker", frames, "minecraft:item/handheld")
    return frames


def make_altair_cleaver() -> list[Image.Image]:
    """Sweeping crescent astral cleaver w/ brisk pale-gold & icy-white Altair starlight."""
    frames = []
    n = 12
    for fi in range(n):
        ph = fi * math.tau / n
        pulse = 0.5 + 0.5 * math.sin(ph)
        fr = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        d = ImageDraw.Draw(fr)
        # Wrapped starlit grip & wing guard
        d.line((4, 27, 11, 20), fill=rgba((24, 26, 54)), width=4)
        d.line((4, 27, 11, 20), fill=rgba((178, 156, 86)), width=2)
        d.polygon([(8, 16), (16, 24), (13, 25), (7, 19)], fill=rgba((238, 214, 134)), outline=rgba((62, 48, 26)))
        # Sweeping curved crescent blade
        outer = [(10, 19), (13, 12), (18, 6), (26, 3), (28, 7), (25, 14), (19, 20), (13, 22)]
        d.polygon(outer, fill=rgba((46, 58, 102)), outline=rgba((14, 20, 44)))
        # Brisk pale-gold & icy-white cutting edge shimmering along blade
        edge_pts = [(13, 12), (18, 6), (26, 3), (27, 6), (22, 11), (16, 17)]
        d.polygon(edge_pts, fill=rgba(lerp_rgb((226, 232, 255), (255, 242, 182), pulse)))
        # Travelling glint sweeping smoothly from hilt to tip along the curved edge!
        t = (fi / n)
        gx = 13 + t * 13
        gy = 14 - t * 10
        add_star_flare(fr, gx, gy, 3.6 + 1.8 * math.sin(t * math.pi), (255, 255, 245), (255, 224, 128), diag_arm=1.8)
        add_star_flare(fr, 25.0, 5.0, 3.8 + 1.8 * pulse, (255, 255, 255), (196, 234, 255))
        frames.append(fr)
    save_anim_item("altair_cleaver", frames, "minecraft:item/handheld")
    return frames


def make_antares_core() -> list[Image.Image]:
    """Blazing crimson-gold Antares supergiant core encircled by dark-blue Hymetius ring."""
    frames = []
    n = 12
    rng = random.Random(3091)
    motes = [(rng.uniform(0, math.tau), rng.uniform(9.0, 12.2), rng.uniform(0, math.tau)) for _ in range(8)]
    for fi in range(n):
        ph = fi * math.tau / n
        pulse = 0.5 + 0.5 * math.sin(ph)
        fr = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        d = ImageDraw.Draw(fr)
        # Soft crimson-gold radial stellar corona (smooth alpha falloff!)
        halo = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        hp = halo.load()
        r_max = 12.2 + pulse * 2.2
        for y in range(32):
            for x in range(32):
                dist = math.hypot(x - 15.5, y - 15.5)
                if dist <= r_max:
                    t = 1.0 - dist / r_max
                    hp[x, y] = rgba(lerp_rgb((186, 28, 28), (255, 132, 64), t), (t ** 1.7) * (120 + 55 * pulse))
        fr.alpha_composite(halo)
        # Dark-blue Hymetius swirling nebula ring tilted obliquely
        for i in range(28):
            a = i * math.tau / 28 + ph * 0.5
            rx = 16 + math.cos(a) * 11.2
            ry = 16 + math.sin(a) * 4.8
            if math.sin(a) < 0:
                c = lerp_rgb((12, 24, 68), (58, 126, 232), 0.5 + 0.5 * math.cos(a * 2 - ph))
                d.ellipse((rx - 1.5, ry - 1.5, rx + 1.5, ry + 1.5), fill=rgba(c, 230))
        # Blazing Antares supergiant star sphere
        for y in range(7, 25):
            for x in range(7, 25):
                dist = math.hypot(x - 15.5, y - 15.5)
                if dist <= 7.2 + pulse * 0.45:
                    t = max(0.0, 1.0 - dist / 7.5)
                    sw = math.sin(x * 0.65 + y * 0.45 + ph) * 0.14
                    k = max(0.0, min(1.0, t + sw))
                    if k > 0.72:
                        c = lerp_rgb((255, 206, 98), (255, 252, 232), (k - 0.72) / 0.28)
                    elif k > 0.35:
                        c = lerp_rgb((218, 42, 34), (255, 198, 86), (k - 0.35) / 0.37)
                    else:
                        c = lerp_rgb((92, 10, 24), (218, 42, 34), k / 0.35)
                    fr.putpixel((x, y), rgba(c))
        # Front half of Hymetius ring
        for i in range(28):
            a = i * math.tau / 28 + ph * 0.5
            rx = 16 + math.cos(a) * 11.2
            ry = 16 + math.sin(a) * 4.8
            if math.sin(a) >= 0:
                c = lerp_rgb((16, 36, 96), (92, 178, 255), 0.5 + 0.5 * math.cos(a * 2 + ph))
                d.ellipse((rx - 1.5, ry - 1.5, rx + 1.5, ry + 1.5), fill=rgba(c, 245))
        # Orbiting sparkling star motes
        for a0, rad, sp in motes:
            a = a0 + ph
            tw = 0.35 + 0.65 * (0.5 + 0.5 * math.sin(ph * 2 + sp))
            mx, my = clamp(16 + math.cos(a) * rad, 0, 31), clamp(16 + math.sin(a) * rad * 0.72, 0, 31)
            fr.putpixel((mx, my), rgba((255, 232, 176), int(255 * tw)))
        # Crisp Antares core flare
        add_star_flare(fr, 15.5, 15.5, 6.2 + 2.8 * pulse, (255, 252, 236), (255, 112, 68), diag_arm=3.2 + 1.4 * pulse, alpha_scale=0.88)
        frames.append(fr)
    save_anim_item("antares_core", frames, "minecraft:item/generated")
    return frames


def render_preview(all_frames: dict[str, list[Image.Image]]) -> None:
    canvas = Image.new("RGBA", (1420, 820), (10, 12, 24, 255))
    d = ImageDraw.Draw(canvas)
    for gx in range(0, 1420, 40):
        d.line((gx, 0, gx, 820), fill=(16, 20, 38))
    for gy in range(0, 820, 40):
        d.line((0, gy, 1420, gy), fill=(16, 20, 38))

    f_title = load_font(22)
    f_sec = load_font(15)
    f_sm = load_font(12)

    d.rectangle((0, 0, 1420, 56), fill=(16, 20, 42))
    d.line((0, 56, 1420, 56), fill=(132, 198, 255), width=2)
    d.text((20, 12), "星海の洞窟×魔石の洞窟 地形破壊アイテム4種（アニメーション2Dモデル・プレビュー）", font=f_title, fill=(232, 246, 255))

    specs = [
        ("sirius_lance",   "シリウスの星槍（空間）",   "3×3 直線貫通トンネル",       (98, 206, 255)),
        ("vega_breaker",   "ベガの星槌（自然）",       "10秒詠唱・青恒星落下爆発", (88, 182, 255)),
        ("altair_cleaver", "アルタイル・カッター（秩序）", "前方扇形の水平整地",     (255, 224, 138)),
        ("antares_core",   "アンタレスの星核（混沌）", "オレンジ結界＆青周回環",     (255, 118, 48)),
    ]

    for row, (key, title, shape_desc, col) in enumerate(specs):
        y0 = 72 + row * 184
        d.rounded_rectangle((20, y0, 1400, y0 + 170), radius=8, fill=(16, 20, 38), outline=col, width=2)
        d.text((34, y0 + 10), f"{title}  ({key})", font=f_sec, fill=(240, 248, 255))
        d.text((380, y0 + 12), f"地形破壊：{shape_desc}", font=f_sm, fill=col)

        # 4 animation frames (f0, f3, f6, f9)
        for i, fi in enumerate((0, 3, 6, 9)):
            fx = 44 + i * 116
            fy = y0 + 44
            d.rounded_rectangle((fx - 2, fy - 2, fx + 98, fy + 98), radius=6, fill=(8, 10, 20), outline=(72, 92, 132))
            canvas.alpha_composite(all_frames[key][fi].resize((96, 96), Image.Resampling.NEAREST), (fx, fy))
            d.text((fx + 26, fy + 102), f"f{fi}", font=f_sm, fill=(182, 206, 232))

        # Inventory & 1P handheld mockups
        ix, iy = 540, y0 + 62
        d.rounded_rectangle((ix, iy, ix + 64, iy + 64), radius=6, fill=(38, 42, 54), outline=col, width=2)
        canvas.alpha_composite(all_frames[key][3].resize((56, 56), Image.Resampling.NEAREST), (ix + 4, iy + 4))
        d.text((ix + 12, iy + 72), "GUI", font=f_sm, fill=(182, 206, 232))

        px0, py0, px1, py1 = 640, y0 + 40, 860, y0 + 150
        d.rectangle((px0, py0, px1, py1), fill=(12, 16, 30), outline=(92, 118, 152), width=2)
        d.line((742, py0 + 55, 758, py0 + 55), fill=(255, 255, 255, 190))
        d.line((750, py0 + 47, 750, py0 + 63), fill=(255, 255, 255, 190))
        fp = all_frames[key][4].resize((76, 76), Image.Resampling.NEAREST)
        canvas.alpha_composite(fp, (px1 - 84, py1 - 74))
        d.text((px0 + 70, py1 + 2), "一人称 1P", font=f_sm, fill=(182, 206, 232))

        # Terrain-destruction shape schematic (alpha-blended)
        sx0, sy0, sx1, sy1 = 900, y0 + 38, 1378, y0 + 152
        d.rounded_rectangle((sx0, sy0, sx1, sy1), radius=6, fill=(12, 16, 28), outline=(72, 92, 128))
        d.rectangle((sx0 + 18, sy0 + 68, sx1 - 18, sy1 - 14), fill=(48, 52, 68))
        ov = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
        od = ImageDraw.Draw(ov, "RGBA")
        if key == "sirius_lance":
            od.rectangle((sx0 + 54, sy0 + 42, sx1 - 44, sy0 + 76), fill=rgba(col, 85), outline=col, width=2)
            od.line((sx0 + 44, sy0 + 59, sx1 - 36, sy0 + 59), fill=(255, 255, 255, 230), width=2)
            d.text((sx0 + 120, sy0 + 12), "視線方向へ 14〜22B の直線 3×3 貫通坑道", font=f_sm, fill=(224, 240, 255))
        elif key == "vega_breaker":
            od.ellipse((sx0 + 148, sy0 + 24, sx0 + 328, sy0 + 36), outline=(58, 166, 255, 220), width=2)
            od.ellipse((sx0 + 178, sy0 + 30, sx0 + 298, sy0 + 40), outline=(244, 251, 255, 220), width=1)
            od.ellipse((sx0 + 220, sy0 + 26, sx0 + 256, sy0 + 62), fill=(118, 208, 255, 180), outline=(255, 255, 255, 255), width=2)
            od.ellipse((sx0 + 162, sy0 + 56, sx0 + 314, sy0 + 110), fill=rgba(col, 72), outline=(142, 224, 255, 240), width=2)
            d.text((sx0 + 66, sy0 + 7), "10秒で巨大魔法陣＆青恒星ベガを構築→緩徐降下→大爆発（7.5〜10.5B）", font=f_sm, fill=(224, 240, 255))
        elif key == "altair_cleaver":
            od.polygon([(sx0 + 80, sy0 + 68), (sx0 + 398, sy0 + 38), (sx0 + 398, sy0 + 72), (sx0 + 80, sy0 + 72)], fill=rgba(col, 90), outline=col)
            d.text((sx0 + 96, sy0 + 10), "足元高さ基準で前方扇形（幅8×高3）を水平整地", font=f_sm, fill=(224, 240, 255))
        else:
            od.ellipse((sx0 + 132, sy0 + 48, sx0 + 344, sy0 + 86), outline=(58, 152, 255, 235), width=3)
            od.ellipse((sx0 + 196, sy0 + 24, sx0 + 280, sy0 + 106), fill=(255, 118, 36, 95), outline=(255, 186, 82, 240), width=2)
            for ox_m, oy_m in [(sx0 + 138, sy0 + 62), (sx0 + 338, sy0 + 70), (sx0 + 238, sy0 + 86)]:
                od.ellipse((ox_m - 6, oy_m - 6, ox_m + 6, oy_m + 6), fill=(168, 228, 255, 255))
            d.text((sx0 + 26, sy0 + 7), "地形破壊なし：40秒・♥17 オレンジ結界＋青粒子周回（混沌ダメ＋弱体2秒）", font=f_sm, fill=(255, 224, 198))
        canvas.alpha_composite(ov)

    for out in (PREV_BUILD, PREV_ART):
        canvas.save(out / "astral_weapons_preview.png")
    print(f"Saved astral_weapons_preview.png to {PREV_BUILD}")


def render_vega_ritual_preview() -> None:
    """High-res concept & geometry preview for Vega's counter-rotating sky magic circle & 3-phase ritual."""
    W, H = 1480, 760
    canvas = Image.new("RGBA", (W, H), (6, 9, 20, 255))
    d = ImageDraw.Draw(canvas)
    for gx in range(0, W, 38):
        d.line((gx, 0, gx, H), fill=(12, 18, 36))
    for gy in range(0, H, 38):
        d.line((0, gy, W, gy), fill=(12, 18, 36))

    f_title = load_font(22)
    f_sec = load_font(16)
    f_sm = load_font(12)

    d.rectangle((0, 0, W, 56), fill=(10, 16, 36))
    d.line((0, 56, W, 56), fill=(58, 166, 255), width=2)
    d.text((20, 14), "ベガの星槌：超大規模魔法陣（vega_grand_sigil / 青・紺・白・逆回転層）＆ 巨大恒星降下演出プレビュー", font=f_title, fill=(236, 248, 255))

    # --- LEFT PANEL: Top-down exact geometry of vega_grand_sigil + inner Vega aperture ---
    lx, ly, lw, lh = 22, 74, 620, 662
    d.rounded_rectangle((lx, ly, lx + lw, ly + lh), radius=10, fill=(8, 12, 26), outline=(58, 166, 255), width=2)
    d.text((lx + 16, ly + 12), "上面図：vega_grand_sigil（外径 ≒ 31B ／ ベガ直径 ≒ 7.2B）", font=f_sec, fill=(224, 244, 255))
    d.text((lx + 16, ly + 36), "全4層を交互に逆回転・内側半径 ≥ 5.58B を空けて恒星ベガを遮らない設計", font=f_sm, fill=(134, 221, 255))

    cx, cy = lx + lw // 2, ly + 328
    R = 232.0  # represents 1.0 normalized radius (15.5 blocks)
    ov = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    od = ImageDraw.Draw(ov, "RGBA")

    def circle_r(rad_norm: float, col: tuple[int, int, int, int], width: int = 2) -> None:
        rr = R * rad_norm
        od.ellipse((cx - rr, cy - rr, cx + rr, cy + rr), outline=col, width=width)

    def poly_star(rad_norm: float, count: int, skip: int, phase_deg: float, col: tuple[int, int, int, int], width: int = 2) -> None:
        rr = R * rad_norm
        pts = []
        for i in range(count):
            a = math.radians(phase_deg) + math.tau * (i * skip) / count
            pts.append((cx + rr * math.sin(a), cy - rr * math.cos(a)))
        for i in range(count):
            od.line((pts[i], pts[(i + 1) % count]), fill=col, width=width)

    # Layer 1 (CW - Bright Blue + White)
    circle_r(1.00, (58, 166, 255, 225), 3)
    circle_r(0.94, (23, 66, 168, 225), 2)
    circle_r(0.88, (244, 251, 255, 200), 2)
    for i in range(48):
        a = math.tau * i / 48.0
        r0 = R * 1.00
        r1 = R * (1.06 if i % 4 == 0 else 1.03)
        od.line((cx + r0 * math.sin(a), cy - r0 * math.cos(a), cx + r1 * math.sin(a), cy - r1 * math.cos(a)),
                fill=(134, 221, 255, 215), width=2 if i % 4 == 0 else 1)
    for k in range(4):
        a = k * math.pi / 2.0
        sx, sy = cx + R * 0.91 * math.sin(a), cy - R * 0.91 * math.cos(a)
        sr = R * 0.11
        od.ellipse((sx - sr, sy - sr, sx + sr, sy + sr), outline=(244, 251, 255, 210), width=2)

    # Layer 2 (CCW - Deep Navy & Ice Blue)
    poly_star(0.87, 12, 5, 15, (58, 166, 255, 210), 2)
    poly_star(0.87, 12, 1, 15, (23, 66, 168, 220), 2)
    poly_star(0.72, 8, 3, 22.5, (134, 221, 255, 205), 2)

    # Layer 3 (CW - Vivid Blue + 6 satellite rings)
    circle_r(0.64, (58, 166, 255, 220), 2)
    for k in range(6):
        a = k * math.tau / 6.0
        sx, sy = cx + R * 0.64 * math.sin(a), cy - R * 0.64 * math.cos(a)
        sr = R * 0.085
        od.ellipse((sx - sr, sy - sr, sx + sr, sy + sr), outline=(134, 221, 255, 220), width=2)
    circle_r(0.50, (244, 251, 255, 205), 2)

    # Layer 4 (CCW - Crisp White + Navy inner astrolabe aperture)
    circle_r(0.43, (23, 66, 168, 235), 2)
    circle_r(0.37, (244, 251, 255, 230), 2)
    poly_star(0.43, 6, 2, 0, (134, 221, 255, 215), 2)
    poly_star(0.43, 6, 2, 30, (58, 166, 255, 175), 1)

    # Central glowing Vega Star sphere (radius = 3.6 / 15.5 = 0.232 R) — clearly framed inside r=0.37!
    rv = R * (3.6 / 15.5)
    for r_step in range(int(rv * 1.45), 1, -2):
        t = 1.0 - r_step / (rv * 1.45)
        if r_step > rv:
            col = rgba(lerp_rgb((24, 78, 198), (96, 196, 255), t), t * 130)
        elif r_step > rv * 0.62:
            col = rgba(lerp_rgb((46, 134, 255), (186, 236, 255), (t - 0.3) / 0.4), 220)
        else:
            col = rgba(lerp_rgb((196, 240, 255), (255, 255, 255), (t - 0.6) / 0.4), 250)
        od.ellipse((cx - r_step, cy - r_step, cx + r_step, cy + r_step), fill=col)

    canvas.alpha_composite(ov)
    d.text((lx + 24, ly + 602), "回転方向：層1 (CW+) ／ 層2 (CCW-) ／ 層3 (CW+) ／ 層4 (CCW-)", font=f_sm, fill=(214, 236, 255))
    d.text((lx + 24, ly + 624), "色設計：#3AA6FF（青）・#1742A8（紺）・#F4FBFF（白）・#86DDFF（氷青）", font=f_sm, fill=(134, 221, 255))

    # --- RIGHT PANEL: 3-Phase Cinematic Timeline ---
    rx, rw = 664, 794
    phases = [
        ("Phase 1：構築儀式（0〜10秒 / 200 tick）",
         "上空で4層の超大規模魔法陣が順次構築・逆回転しながら、広範囲（12〜22B）の青白い光が渦を巻いて中心へ収束し、巨大恒星「ベガ」が形成される。",
         (58, 166, 255)),
        ("Phase 2：魔法陣消散＆緩徐降下（10〜13.2秒 / 64 tick）",
         "魔法陣と恒星が完成すると魔法陣はゆっくりフェードアウト。完成した巨大な青い恒星「ベガ」は光の尾を引きながらゆっくりと地上へ降下する。",
         (134, 221, 255)),
        ("Phase 3：着弾・超大爆発（Supernova Impact）",
         "地表に到達した瞬間に白青の超新星ドーム＆多層衝撃波リング・カメラシェイクと共に大爆発。半径7.5〜10.5Bを破砕し自然属性の大ダメージを与える。",
         (244, 251, 255)),
    ]
    for idx, (ptitle, pdesc, pcol) in enumerate(phases):
        py = 74 + idx * 224
        ph_box = 208
        d.rounded_rectangle((rx, py, rx + rw, py + ph_box), radius=10, fill=(10, 14, 28), outline=pcol, width=2)
        d.text((rx + 18, py + 10), ptitle, font=f_sec, fill=pcol)
        d.text((rx + 18, py + 34), pdesc[:48], font=f_sm, fill=(214, 228, 246))
        if len(pdesc) > 48:
            d.text((rx + 18, py + 52), pdesc[48:], font=f_sm, fill=(214, 228, 246))

        sx0, sy0, sx1, sy1 = rx + 20, py + 76, rx + rw - 20, py + ph_box - 16
        d.rounded_rectangle((sx0, sy0, sx1, sy1), radius=6, fill=(6, 10, 22), outline=(44, 68, 120))
        d.rectangle((sx0 + 1, sy1 - 24, sx1 - 1, sy1 - 1), fill=(32, 38, 56))
        scx = (sx0 + sx1) // 2
        pov = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        pd = ImageDraw.Draw(pov, "RGBA")
        if idx == 0:
            # 4 tilted elliptical planes + inward spiraling light ribbons + forming star
            for li, (ry_off, rw_l, col_l) in enumerate([(-28, 230, (58, 166, 255, 220)), (-16, 196, (23, 66, 168, 220)), (-4, 152, (134, 221, 255, 210)), (8, 108, (244, 251, 255, 215))]):
                pd.ellipse((scx - rw_l, sy0 + 48 + ry_off - 14, scx + rw_l, sy0 + 48 + ry_off + 14), outline=col_l, width=2)
            for k in range(8):
                a = k * math.tau / 8.0
                pts = []
                for s in range(18):
                    u = s / 17.0
                    rad = (1.0 - u) * 290
                    ang = a + u * 2.2
                    pts.append((scx + math.cos(ang) * rad, sy0 + 42 + math.sin(ang) * 26 - (1 - u) * 20 * math.sin(k)))
                pd.line(pts, fill=(176, 232, 255, 160), width=2)
            pd.ellipse((scx - 24, sy0 + 16, scx + 24, sy0 + 64), fill=(96, 196, 255, 210), outline=(255, 255, 255, 245), width=2)
            pd.ellipse((scx - 13, sy0 + 27, scx + 13, sy0 + 53), fill=(248, 253, 255, 245))
        elif idx == 1:
            # Fading sigil overhead + descending star with comet plume
            pd.ellipse((scx - 210, sy0 + 10, scx + 210, sy0 + 30), outline=(58, 166, 255, 85), width=2)
            pd.ellipse((scx - 160, sy0 + 16, scx + 160, sy0 + 32), outline=(244, 251, 255, 70), width=1)
            pd.polygon([(scx - 22, sy0 + 56), (scx + 22, sy0 + 56), (scx + 4, sy0 + 16), (scx - 4, sy0 + 16)], fill=(120, 214, 255, 140))
            pd.ellipse((scx - 26, sy0 + 40, scx + 26, sy0 + 92), fill=(62, 162, 255, 230), outline=(255, 255, 255, 255), width=2)
            pd.ellipse((scx - 14, sy0 + 52, scx + 14, sy0 + 80), fill=(248, 253, 255, 255))
            pd.line((scx, sy0 + 94, scx, sy1 - 24), fill=(134, 221, 255, 130), width=2)
            pd.ellipse((scx - 66, sy1 - 30, scx + 66, sy1 - 18), outline=(134, 221, 255, 180), width=2)
        else:
            # Supernova dome + wide blue-white ground shockwave rings
            pd.ellipse((scx - 270, sy1 - 44, scx + 270, sy1 - 6), outline=(58, 166, 255, 225), width=4)
            pd.ellipse((scx - 200, sy1 - 38, scx + 200, sy1 - 12), outline=(244, 251, 255, 240), width=2)
            pd.ellipse((scx - 118, sy0 + 12, scx + 118, sy1 - 8), fill=(58, 166, 255, 95), outline=(134, 221, 255, 220), width=3)
            pd.ellipse((scx - 74, sy0 + 28, scx + 74, sy1 - 14), fill=(186, 236, 255, 165))
            pd.ellipse((scx - 38, sy0 + 48, scx + 38, sy1 - 20), fill=(255, 255, 255, 245))
        canvas.alpha_composite(pov)

    for out in (PREV_BUILD, PREV_ART):
        canvas.save(out / "vega_ritual_preview.png")
    print(f"Saved vega_ritual_preview.png to {PREV_BUILD}")


def render_antares_barrier_preview(antares_frame: Image.Image) -> None:
    """High-res visual preview of Antares Core's non-destructive orange barrier & orbiting blue ring."""
    W, H = 1280, 620
    canvas = Image.new("RGBA", (W, H), (8, 10, 22, 255))
    d = ImageDraw.Draw(canvas)
    for gx in range(0, W, 36):
        d.line((gx, 0, gx, H), fill=(14, 18, 36))
    for gy in range(0, H, 36):
        d.line((0, gy, W, gy), fill=(14, 18, 36))

    f_title = load_font(22)
    f_sec = load_font(16)
    f_sm = load_font(13)

    d.rectangle((0, 0, W, 56), fill=(22, 14, 24))
    d.line((0, 56, W, 56), fill=(255, 128, 46), width=2)
    d.text((20, 14), "アンタレスの星核（地形破壊なし）：オレンジ結界（40秒・♥17）＆ 周回する青い粒子（混沌ダメ＋弱体2秒）", font=f_title, fill=(255, 234, 210))

    # Left: 2D icon reference
    lx, ly, lw, lh = 26, 78, 300, 514
    d.rounded_rectangle((lx, ly, lx + lw, ly + lh), radius=10, fill=(14, 16, 30), outline=(255, 128, 46), width=2)
    d.text((lx + 22, ly + 16), "2Dアイコン（モチーフ）", font=f_sec, fill=(255, 214, 152))
    canvas.alpha_composite(antares_frame.resize((208, 208), Image.Resampling.NEAREST), (lx + 46, ly + 62))
    specs = [
        "・地形破壊：なし",
        "・結界持続：40秒（800 tick）",
        "・結界耐久：♥17（34 HP）",
        "・周回半径：2.6ブロック",
        "・接触効果：混沌属性ダメージ",
        "　＋攻撃力減少（弱体化II）2秒",
        "・消費MP：95 ／ CT：10秒",
        "・HUD：下部HP横にオレンジゲージ",
    ]
    for i, line in enumerate(specs):
        d.text((lx + 22, ly + 292 + i * 25), line, font=f_sm, fill=(230, 238, 250))

    # Right: 3rd-person manifestation diagram
    rx, ry, rw, rh = 348, 78, 906, 514
    d.rounded_rectangle((rx, ry, rx + rw, ry + rh), radius=10, fill=(10, 12, 26), outline=(72, 162, 255), width=2)
    d.text((rx + 22, ry + 16), "プレイヤー周囲への展開イメージ（三人称・他プレイヤー視点）", font=f_sec, fill=(168, 224, 255))
    d.text((rx + 22, ry + 40), "※一人称視点では視界確保のため結界外殻を非表示にし、青の周回環のみ表示", font=f_sm, fill=(182, 204, 232))

    cx, cy = rx + 410, ry + 295

    def layer():
        return Image.new("RGBA", (W, H), (0, 0, 0, 0))

    # Floor reference shadow + Back half of tilted blue Hymetius ring
    l_back = layer()
    bd = ImageDraw.Draw(l_back, "RGBA")
    bd.ellipse((cx - 210, cy + 124, cx + 210, cy + 164), fill=(6, 8, 18, 190))
    ring_rx, ring_ry = 265, 92
    bd.arc((cx - ring_rx, cy - ring_ry, cx + ring_rx, cy + ring_ry), start=180, end=360, fill=(38, 108, 240, 210), width=14)
    bd.arc((cx - ring_rx, cy - ring_ry, cx + ring_rx, cy + ring_ry), start=180, end=360, fill=(124, 212, 255, 220), width=5)
    canvas.alpha_composite(l_back)

    # Outer orange-crimson corona glow (separate layer so it alpha-blends softly!)
    for rr, al, col in [(168, 42, (235, 68, 24)), (144, 62, (255, 118, 36))]:
        lg = layer()
        ImageDraw.Draw(lg, "RGBA").ellipse((cx - rr, cy - rr * 1.12, cx + rr, cy + rr * 1.12), fill=rgba(col, al))
        canvas.alpha_composite(lg)

    # Stylized player silhouette clearly visible inside the barrier
    l_ply = layer()
    pd = ImageDraw.Draw(l_ply, "RGBA")
    pd.rectangle((cx - 20, cy - 92, cx + 20, cy - 52), fill=(224, 194, 168, 255), outline=(42, 32, 32, 255), width=2)
    pd.rectangle((cx - 12, cy - 72, cx - 5, cy - 66), fill=(36, 48, 86, 255))
    pd.rectangle((cx + 5, cy - 72, cx + 12, cy - 66), fill=(36, 48, 86, 255))
    pd.rectangle((cx - 22, cy - 52, cx + 22, cy + 14), fill=(68, 132, 214, 255), outline=(28, 38, 68, 255), width=2)
    pd.rectangle((cx - 38, cy - 50, cx - 22, cy + 10), fill=(210, 178, 152, 255))
    pd.rectangle((cx + 22, cy - 50, cx + 38, cy + 10), fill=(210, 178, 152, 255))
    pd.rectangle((cx - 20, cy + 14, cx - 2, cy + 84), fill=(52, 66, 102, 255))
    pd.rectangle((cx + 2, cy + 14, cx + 20, cy + 84), fill=(52, 66, 102, 255))
    canvas.alpha_composite(l_ply)

    # Translucent faceted orange polygonal barrier lattice (separate layer!)
    l_sh = layer()
    sd = ImageDraw.Draw(l_sh, "RGBA")
    ex, ey = 122, 142
    sd.ellipse((cx - ex, cy - ey, cx + ex, cy + ey), fill=(255, 118, 36, 56), outline=(255, 186, 82, 240), width=3)
    for dy_lat in (-78, -26, 26, 78):
        half_w = ex * math.sqrt(max(0.0, 1.0 - (dy_lat / ey) ** 2))
        sd.line((cx - half_w, cy + dy_lat, cx + half_w, cy + dy_lat), fill=(255, 186, 82, 165), width=2)
    for dx_lon in (-64, 0, 64):
        sd.arc((cx - abs(dx_lon) - 18, cy - ey, cx + abs(dx_lon) + 18, cy + ey),
               start=0, end=360, fill=(255, 152, 56, 128), width=2)
    canvas.alpha_composite(l_sh)

    # Front half of tilted blue Hymetius ring + 4 glowing orbs + enemy hit callout
    l_front = layer()
    fd = ImageDraw.Draw(l_front, "RGBA")
    fd.arc((cx - ring_rx, cy - ring_ry, cx + ring_rx, cy + ring_ry), start=0, end=180, fill=(28, 72, 210, 235), width=16)
    fd.arc((cx - ring_rx, cy - ring_ry, cx + ring_rx, cy + ring_ry), start=0, end=180, fill=(134, 224, 255, 250), width=6)
    for ang_deg in (28, 122, 208, 316):
        ar = math.radians(ang_deg)
        ox_o = cx + math.cos(ar) * ring_rx
        oy_o = cy + math.sin(ar) * ring_ry
        fd.ellipse((ox_o - 20, oy_o - 20, ox_o + 20, oy_o + 20), fill=(58, 158, 255, 130))
        fd.ellipse((ox_o - 10, oy_o - 10, ox_o + 10, oy_o + 10), fill=(214, 246, 255, 255))
    ex_m, ey_m = cx + 276, cy + 4
    fd.rectangle((ex_m - 18, ey_m - 36, ex_m + 18, ey_m + 64), fill=(92, 34, 48, 235), outline=(255, 108, 108, 230), width=2)
    fd.ellipse((ex_m - 36, ey_m - 14, ex_m + 36, ey_m + 42), outline=(112, 208, 255, 225), width=2)
    canvas.alpha_composite(l_front)

    d.text((ex_m + 46, ey_m - 24), "敵接触：", font=f_sm, fill=(168, 224, 255))
    d.text((ex_m + 46, ey_m - 4), "混沌ダメ＋弱体2秒", font=f_sm, fill=(255, 208, 148))
    d.text((rx + 28, ry + 474), "オレンジ結界（耐久♥17／40秒）", font=f_sm, fill=(255, 178, 86))
    d.text((rx + 560, ry + 474), "青い周回環（ハイメティウス粒子×4）", font=f_sm, fill=(134, 221, 255))

    for out in (PREV_BUILD, PREV_ART):
        canvas.save(out / "antares_barrier_preview.png")
    print(f"Saved antares_barrier_preview.png to {PREV_BUILD}")


def render_pocket_stars_preview() -> None:
    """Preview of the 4 astronomical stars spawned in the unreachable Pocket Space background."""
    W, H = 1360, 520
    canvas = Image.new("RGBA", (W, H), (8, 6, 22, 255))
    rng = random.Random(71822)
    bg_draw = ImageDraw.Draw(canvas)
    for y in range(H):
        t = y / max(1, H - 1)
        bg_draw.line((0, y, W, y), fill=(clamp(10 + 18 * (1 - t)), clamp(8 + 14 * (1 - t)), clamp(30 + 36 * t)))
    for _ in range(180):
        sx, sy = rng.randrange(W), rng.randrange(62, H - 30)
        br = rng.randint(130, 235)
        bg_draw.point((sx, sy), fill=(br, br, min(255, br + 20), 220))

    f_title = load_font(22)
    f_sec = load_font(16)
    f_sm = load_font(13)

    bg_draw.rectangle((0, 0, W, 56), fill=(12, 10, 34))
    bg_draw.line((0, 56, W, 56), fill=(142, 198, 255), width=2)
    bg_draw.text((20, 14), "異空間（天体観測イースターエッグ）：武器使用不可＆背景に現れる対応恒星（4種）", font=f_title, fill=(234, 244, 255))

    stars = [
        ("シリウス", "Sirius (A1V)", "青白・最も明るい一等星", 1.30, 1.00, 108, (255, 255, 255), (188, 234, 255), (88, 180, 255)),
        ("ベガ",     "Vega (A0V)",   "蒼白・澄んだ光の主系列星", 1.18, 1.00, 92,  (246, 252, 255), (124, 206, 255), (40, 114, 255)),
        ("アルタイル", "Altair (A7V)", "淡金白・高速自転の扁平星", 1.06, 0.86, 80,  (255, 254, 238), (255, 232, 160), (232, 178, 76)),
        ("アンタレス", "Antares (M1.5Iab)", "紅橙・巨大な赤色超巨星", 1.75, 1.00, 72, (255, 226, 174), (255, 112, 44),  (206, 36, 24)),
    ]

    for i, (jp, en, desc, r_mul, y_sc, spk, c_core, c_mid, c_cor) in enumerate(stars):
        cx = 178 + i * 334
        cy = 246
        px0, py0, px1, py1 = 28 + i * 334, 82, 328 + i * 334, 466
        ov = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        od = ImageDraw.Draw(ov, "RGBA")
        od.rounded_rectangle((px0, py0, px1, py1), radius=10, fill=(10, 10, 28, 110), outline=rgba(c_mid, 200), width=2)
        canvas.alpha_composite(ov)

        # Soft circular atmospheric bloom
        rad_base = 22.0 * r_mul
        bloom = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        bp = bloom.load()
        br_max = int(rad_base * 2.55)
        for dy in range(-br_max, br_max + 1):
            for dx in range(-br_max, br_max + 1):
                dd = math.hypot(dx, dy / max(0.5, y_sc))
                if dd <= br_max:
                    u = 1.0 - dd / br_max
                    bp[cx + dx, cy + dy] = rgba(lerp_rgb(c_cor, c_mid, u * u), (u ** 1.8) * 145)
        canvas.alpha_composite(bloom)

        # 4-point primary diffraction spikes + fainter diagonal rays
        sp_img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        sd = ImageDraw.Draw(sp_img, "RGBA")
        for ang_deg, slen, sw, al, col in [
            (0, spk, 5, 225, c_mid), (90, spk, 5, 225, c_mid),
            (180, spk, 5, 225, c_mid), (270, spk, 5, 225, c_mid),
            (45, spk * 0.48, 3, 145, c_cor), (135, spk * 0.48, 3, 145, c_cor),
            (225, spk * 0.48, 3, 145, c_cor), (315, spk * 0.48, 3, 145, c_cor),
        ]:
            ar = math.radians(ang_deg)
            dx, dy = math.cos(ar), math.sin(ar)
            nx, ny = -dy * sw, dx * sw
            sd.polygon([(cx + nx, cy + ny), (cx - nx, cy - ny), (cx + dx * slen, cy + dy * slen)], fill=rgba(col, al))
        canvas.alpha_composite(sp_img)

        # Multi-layer star disc
        disc = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        dd = ImageDraw.Draw(disc, "RGBA")
        ry_m = rad_base * 0.88 * y_sc
        dd.ellipse((cx - rad_base * 0.88, cy - ry_m, cx + rad_base * 0.88, cy + ry_m), fill=rgba(c_mid, 225))
        ry_c = rad_base * 0.56 * y_sc
        dd.ellipse((cx - rad_base * 0.56, cy - ry_c, cx + rad_base * 0.56, cy + ry_c), fill=rgba(c_core, 255))
        canvas.alpha_composite(disc)

        bg_draw.text((px0 + 22, py1 - 86), f"{jp}  /  {en}", font=f_sec, fill=rgba(c_core))
        bg_draw.text((px0 + 22, py1 - 58), desc, font=f_sm, fill=rgba(c_mid))
        bg_draw.text((px0 + 22, py1 - 34), "技・メッセージ・MP/CT消費なし", font=f_sm, fill=(182, 198, 224))

    bg_draw.text((28, H - 36), "※ 異空間の外（壁・天井の向こう側）へエンティティとして配置され触れられません。退出→再入場で消滅します。", font=f_sm, fill=(192, 212, 240))

    for out in (PREV_BUILD, PREV_ART):
        canvas.save(out / "pocket_stars_preview.png")
    print(f"Saved pocket_stars_preview.png to {PREV_BUILD}")


def main() -> None:
    frames = {
        "sirius_lance": make_sirius_lance(),
        "vega_breaker": make_vega_breaker(),
        "altair_cleaver": make_altair_cleaver(),
        "antares_core": make_antares_core(),
    }
    render_preview(frames)
    render_vega_ritual_preview()
    render_antares_barrier_preview(frames["antares_core"][3])
    render_pocket_stars_preview()
    print("Generated 4 animated 2D star-named weapon assets + Vega, Antares & Pocket Stars previews.")


if __name__ == "__main__":
    main()
