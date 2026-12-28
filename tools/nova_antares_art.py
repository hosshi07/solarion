#!/usr/bin/env python3
"""Generate supreme evolved 2D animated `nova_antares_core` (32x384, 12 frames interpolated),
.mcmeta, item model JSON, and a visual comparison & ability preview sheet.
"""
from __future__ import annotations

import json
import math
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


def load_font(sz: int) -> ImageFont.ImageFont:
    for fp in ("C:/Windows/Fonts/meiryo.ttc", "C:/Windows/Fonts/YuGothM.ttc", "C:/Windows/Fonts/arial.ttf"):
        if Path(fp).exists():
            try:
                return ImageFont.truetype(fp, sz)
            except OSError:
                pass
    return ImageFont.load_default()


def add_star_flare(
    img: Image.Image, cx: float, cy: float,
    arm: float, core_rgb: tuple[int, int, int], ray_rgb: tuple[int, int, int],
    diag_arm: float = 0.0, alpha_scale: float = 1.0,
) -> None:
    ov = Image.new("RGBA", img.size, (0, 0, 0, 0))
    px = ov.load()
    w, h = img.size
    max_r = max(arm, diag_arm) + 2.5
    for y in range(max(0, int(cy - max_r)), min(h, int(cy + max_r + 1))):
        for x in range(max(0, int(cx - max_r)), min(w, int(cx + max_r + 1))):
            dx, dy = abs(x - cx), abs(y - cy)
            a_val = 0.0
            col = ray_rgb
            if dx < 0.72 and dy <= arm:
                t = 1.0 - dy / max(0.5, arm)
                a_val = max(a_val, (t ** 0.72) * 245)
                col = lerp_rgb(ray_rgb, core_rgb, t)
            if dy < 0.72 and dx <= arm:
                t = 1.0 - dx / max(0.5, arm)
                a_val = max(a_val, (t ** 0.72) * 245)
                col = lerp_rgb(ray_rgb, core_rgb, t)
            if diag_arm > 0.5 and abs(dx - dy) < 0.85:
                rd = math.hypot(dx, dy)
                if rd <= diag_arm:
                    t = 1.0 - rd / diag_arm
                    a_val = max(a_val, (t ** 0.82) * 200)
                    col = lerp_rgb(ray_rgb, core_rgb, t * 0.72)
            dist = math.hypot(dx, dy)
            if dist <= 4.5:
                ht = 1.0 - dist / 4.5
                a_val = max(a_val, ht * 165)
                col = lerp_rgb(col, core_rgb, ht)
            if a_val > 8:
                px[x, y] = rgba(col, a_val * alpha_scale)
    img.alpha_composite(ov)


def make_nova_antares_core() -> list[Image.Image]:
    """Blazing crimson-orange Antares core w/ black-hole gilded singularity ring & 4 orbiting planets!"""
    planet_cols = [
        (255, 106, 50),   # Crimson-Orange (AoE)
        (82, 226, 255),   # Cyan-Blue (Barrier Heal)
        (255, 226, 104),  # Gold (Buff)
        (172, 138, 255),  # Violet (Star Volley)
    ]
    frames: list[Image.Image] = []
    n = 12
    for fi in range(n):
        ph = fi * math.tau / n
        pulse = 0.5 + 0.5 * math.sin(ph)
        fr = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        d = ImageDraw.Draw(fr)

        # Back half of diagonal gilded-obsidian singularity ring
        d.ellipse((3, 9, 29, 23), outline=rgba((42, 22, 72), 210), width=3)
        d.arc((3, 9, 29, 23), 180, 360, fill=rgba((244, 198, 92), 220), width=1)
        d.ellipse((5, 5, 27, 27), outline=rgba((142, 52, 24), 120), width=1)

        # Back-side orbiting planets (y < 16)
        for i, col in enumerate(planet_cols):
            ang = ph + i * math.pi * 0.5
            px = 16.0 + math.cos(ang) * 11.2
            py = 16.0 + math.sin(ang) * 5.2
            if math.sin(ang) < 0:
                d.ellipse((px - 2.3, py - 2.3, px + 2.3, py + 2.3), fill=rgba(lerp_rgb(col, (16, 12, 28), 0.3)))
                d.ellipse((px - 1.3, py - 1.3, px + 1.3, py + 1.3), fill=rgba(col))
                d.point((clamp(px, 0, 31), clamp(py, 0, 31)), fill=rgba((255, 255, 255)))

        # Supreme crimson-orange blazing Antares supergiant core
        d.ellipse((8, 8, 24, 24), fill=rgba((132, 22, 18)))
        d.ellipse((9, 9, 23, 23), fill=rgba((218, 62, 24)))
        d.ellipse((11, 11, 21, 21), fill=rgba((255, 134, 42)))
        d.ellipse((13, 13, 19, 19), fill=rgba((255, 218, 112)))
        d.ellipse((14, 14, 18, 18), fill=rgba((255, 252, 228)))

        # Front half of diagonal gilded-obsidian singularity ring
        d.arc((3, 9, 29, 23), 0, 180, fill=rgba((62, 32, 108), 235), width=2)
        d.arc((3, 9, 29, 23), 0, 180, fill=rgba((255, 228, 124), 240), width=1)

        # Fiery white-gold breathing 8-point flare at core
        add_star_flare(fr, 16.0, 16.0, arm=8.2 + pulse * 2.4,
                       core_rgb=(255, 252, 232), ray_rgb=(255, 122, 42),
                       diag_arm=4.8 + pulse * 1.4, alpha_scale=0.92)

        # Front-side orbiting planets (drawn over ring & flare for crisp 3D depth!)
        for i, col in enumerate(planet_cols):
            ang = ph + i * math.pi * 0.5
            px = 16.0 + math.cos(ang) * 11.2
            py = 16.0 + math.sin(ang) * 5.2
            if math.sin(ang) >= 0:
                d.ellipse((px - 2.6, py - 2.6, px + 2.6, py + 2.6), fill=rgba((24, 16, 36)))
                d.ellipse((px - 1.9, py - 1.9, px + 1.9, py + 1.9), fill=rgba(col))
                d.point((clamp(px - 0.5, 0, 31), clamp(py - 0.5, 0, 31)), fill=rgba((255, 255, 255)))

        frames.append(fr)

    sheet = Image.new("RGBA", (32, 32 * len(frames)), (0, 0, 0, 0))
    for i, fr in enumerate(frames):
        sheet.paste(fr, (0, i * 32))
    sheet.save(TEX_ITEM / "nova_antares_core.png")
    (TEX_ITEM / "nova_antares_core.png.mcmeta").write_text(
        json.dumps({"animation": {"frametime": 2, "interpolate": True}}, indent=2) + "\n",
        encoding="utf-8",
    )
    (MOD_ITEM / "nova_antares_core.json").write_text(
        json.dumps({"parent": "minecraft:item/generated", "textures": {"layer0": "solarion:item/nova_antares_core"}}, indent=2) + "\n",
        encoding="utf-8",
    )
    return frames


def make_preview(frames: list[Image.Image]) -> None:
    W, H = 1220, 560
    canvas = Image.new("RGBA", (W, H), (16, 17, 26, 255))
    d = ImageDraw.Draw(canvas)
    d.text((22, 14), "Nova Antares Core (新星・アンタレスの星核) — Pseudo-Black Hole + Antares Core",
           fill=(255, 198, 134), font=load_font(20))

    base_im = Image.open(TEX_ITEM / "antares_core.png").convert("RGBA").crop((0, 0, 32, 32)).resize((120, 120), Image.NEAREST)
    d.rectangle((30, 68, 166, 204), fill=(36, 36, 48), outline=(124, 96, 86))
    canvas.paste(base_im, (38, 76), base_im)
    d.text((54, 212), "Base Antares", fill=(214, 196, 184), font=load_font(12))
    d.text((186, 118), "→", fill=(255, 168, 86), font=load_font(28))

    for idx, fi in enumerate((0, 3, 6, 9)):
        fx0 = 236 + idx * 148
        big = frames[fi].resize((124, 124), Image.NEAREST)
        d.rectangle((fx0, 66, fx0 + 136, 202), fill=(26, 24, 38), outline=(255, 148, 66) if idx == 0 else (104, 86, 112))
        canvas.paste(big, (fx0 + 6, 72), big)
        d.text((fx0 + 56, 210), f"f{fi}", fill=(242, 224, 206), font=load_font(12))

    # Inventory scale
    inv_b = base_im.resize((32, 32), Image.NEAREST)
    inv_n = frames[3].resize((32, 32), Image.NEAREST)
    d.rectangle((860, 82, 912, 134), fill=(68, 72, 84), outline=(146, 152, 168))
    canvas.paste(inv_b, (870, 92), inv_b)
    d.rectangle((932, 82, 984, 134), fill=(68, 72, 84), outline=(255, 148, 66))
    canvas.paste(inv_n, (942, 92), inv_n)
    d.text((854, 144), "Inventory Scale (Base / Nova)", fill=(214, 214, 232), font=load_font(12))

    # Bottom schematic of the ♥43 barrier + 4 orbiting Tzitzimitl planets & skills
    d.rectangle((22, 256, 1198, 536), fill=(20, 20, 32), outline=(218, 124, 58), width=2)
    d.text((38, 270), "Barrier ♥43 (86 HP) • 40s (800t) • Zero Terrain Break • 4 Auto-Orbiting Tzitzimitl Planets",
           fill=(255, 224, 156), font=load_font(15))

    cx, cy = 280, 412
    d.ellipse((cx - 128, cy - 52, cx + 128, cy + 52), outline=(124, 156, 224), width=2)
    d.ellipse((cx - 56, cy - 56, cx + 56, cy + 56), fill=(255, 122, 42, 85), outline=(255, 198, 96), width=3)
    d.text((cx - 28, cy - 10), "Player", fill=(255, 252, 232), font=load_font(14))
    p_info = [
        (cx - 128, cy, (255, 106, 50), "AoE"),
        (cx, cy - 52,  (82, 226, 255), "Heal♥7"),
        (cx + 128, cy, (255, 226, 104), "Buff"),
        (cx, cy + 52,  (172, 138, 255), "Volley"),
    ]
    for px, py, col, lbl in p_info:
        d.ellipse((px - 14, py - 14, px + 14, py + 14), fill=col, outline=(255, 255, 255), width=2)
        d.text((px - 18, py + 18), lbl, fill=col, font=load_font(11))

    specs = [
        ("■ Recipe (Shapeless):", "Pseudo-Black Hole ×1 + Antares Core ×1", (246, 228, 162)),
        ("■ Durability / Time:", "♥43 (86.0 HP)  |  40s (800t)  |  MP 135  |  CD 12s", (255, 186, 118)),
        ("■ Red-Orange Planet:", "Random AoE shockwave (r=6.5, dmg 26 Chaos + KB)", (255, 118, 68)),
        ("■ Blue Planet:", "Restores +♥7 (14 HP) barrier durability up to max ♥43!", (92, 228, 255)),
        ("■ Gold Planet:", "Grants Speed I + Strength I + 1.35× planet dmg (6s)", (255, 228, 112)),
        ("■ Violet Planet:", "Fires 3 slowing Chaos star bolts at nearby hostiles (r=18)", (186, 152, 255)),
        ("■ Lifecycle:", "All 4 planets vanish instantly when barrier breaks or expires", (214, 226, 246)),
    ]
    for i, (k, v, c) in enumerate(specs):
        d.text((488, 306 + i * 31), f"{k}  {v}", fill=c, font=load_font(13))

    canvas.save(PREV_BUILD / "nova_antares_core_preview.png")
    canvas.save(PREV_ART / "nova_antares_core_preview.png")


def main() -> None:
    print("Generating evolved 2D animated nova_antares_core...")
    frames = make_nova_antares_core()
    print("Rendering preview...")
    make_preview(frames)
    print("DONE!")


if __name__ == "__main__":
    main()
