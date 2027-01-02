"""Generate bespoke pixel-art Boss Health Bar textures for 「ザ・アビス」
(solarion:deep_sea_whale) matching exact BossBarsTest / BossHud.java dimensions:
  - deep_sea/flukes.png : 80x40 RGBA (left [0..40], right [40..80] -> 14x14 on screen)
  - deep_sea/crown.png  : 28x13 RGBA (bottom center crest -> 12x5 on screen)
  - deep_sea/abyss.png  : 192x10 RGBA (paired 2-row banded gauge -> span x 5 on screen)

Also renders a 3-state HUD preview sheet into the conversation artifact directory:
  deep_sea_whale_boss_bar_preview.png

Run from repo root: python tools/deep_sea_whale_boss_bar_art.py
"""
from __future__ import annotations

import json
import math
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
OUT_DIR = ROOT / "src/main/resources/assets/solarion/textures/gui/boss/deep_sea"
BOSS_JSON = ROOT / "src/main/resources/solarion-boss-bars.json"
ARTIFACT_DIR = Path(
    r"C:\Users\tossh\.gemini\antigravity\brain\29beaf00-80b7-43be-a113-d901612868be"
)
OUT_DIR.mkdir(parents=True, exist_ok=True)
ARTIFACT_DIR.mkdir(parents=True, exist_ok=True)


def hx(s: str, a: int = 255) -> tuple[int, int, int, int]:
    s = s.lstrip("#")
    return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), a)


def lerp_rgb(c1, c2, t: float) -> tuple[int, int, int]:
    t = max(0.0, min(1.0, t))
    return tuple(int(round(c1[i] + (c2[i] - c1[i]) * t)) for i in range(3))


# Matched strictly to ザ・アビス's deep navy belly + spiky royal-purple armor + cyan eyes/magenta tips
OUTLINE   = hx("#080614")
NAVY_0    = hx("#091533")
NAVY_1    = hx("#122b63")
NAVY_2    = hx("#1f4694")
NAVY_3    = hx("#336bc4")

PUR_0     = hx("#1e0e38")
PUR_1     = hx("#3a1b69")
PUR_2     = hx("#5e2f9e")
PUR_3     = hx("#8d4de0")
PUR_4     = hx("#ba7ef5")

RIM_LAV   = hx("#9e66e8")
EYE_CYAN  = hx("#7cf6ff")
EYE_WHITE = hx("#f2ffff")
GLOW_MAG  = hx("#ff6ce8")


def build_flukes() -> Image.Image:
    """80x40 RGBA: left half [0..40] is spiky whale fluke & brow-horn mount; right half mirrors it."""
    left = Image.new("RGBA", (40, 40), (0, 0, 0, 0))
    px = left.load()

    # Base solid pixel-art mask of a sweeping notched whale tail fluke + inner dorsal spike + socket collar
    filled: dict[tuple[int, int], tuple[int, int, int, int]] = {}

    # 1) Upper sweeping crescent fluke blade (royal purple armor)
    for x in range(2, 39):
        t = (x - 2) / 36.0  # 0=outer tip (left), 1=bar mount (right)
        y_center = 16.5 - 6.8 * math.sin(t * math.pi * 0.92) - 2.0 * (1.0 - t)
        half_h = 1.6 + 6.4 * (t ** 0.75)
        y0 = max(2, int(round(y_center - half_h)))
        y1 = min(22, int(round(y_center + half_h * 0.85)))
        for y in range(y0, y1 + 1):
            rel = (y - y0) / max(1, y1 - y0)
            if rel < 0.22:
                col = PUR_4 if (x % 3 != 0) else GLOW_MAG
            elif rel < 0.55:
                col = PUR_3 if ((x + y) % 5 != 0) else PUR_2
            else:
                col = PUR_2 if rel < 0.82 else PUR_1
            filled[(x, y)] = col

    # 2) Sharp dorsal armor spines jutting boldly from the top crest (reads crisply at 14x14)
    for sx, top_y, w in ((9, 3, 5), (19, 1, 6), (29, 3, 5)):
        for y in range(top_y, 14):
            u = (y - top_y) / max(1, 13 - top_y)
            hw = int(round(0.6 + u * (w * 0.6)))
            for x in range(sx - hw, sx + hw + 1):
                if 2 <= x <= 38:
                    filled[(x, y)] = GLOW_MAG if y <= top_y + 2 else (PUR_4 if y <= top_y + 4 else PUR_2)

    # 3) Lower deep-navy grooved belly fluke wing
    for x in range(5, 39):
        t = (x - 5) / 33.0
        y_center = 23.0 + 5.8 * math.sin(t * math.pi * 0.85) + 1.5 * (1.0 - t)
        half_h = 1.5 + 5.4 * (t ** 0.8)
        y0 = max(18, int(round(y_center - half_h * 0.72)))
        y1 = min(37, int(round(y_center + half_h)))
        for y in range(y0, y1 + 1):
            pleat = (y % 3)
            if pleat == 0:
                col = NAVY_0
            elif pleat == 1:
                col = NAVY_2
            else:
                col = NAVY_3 if t > 0.35 else NAVY_1
            filled[(x, y)] = col

    # 4) Vertical royal-purple & lavender-rim mount collar on the inner edge (attaches cleanly to bar)
    for y in range(11, 30):
        for x in range(31, 39):
            if x >= 37:
                filled[(x, y)] = PUR_4 if (y in (12, 13, 27, 28)) else RIM_LAV
            elif y in (11, 12, 28, 29):
                filled[(x, y)] = PUR_4
            else:
                filled[(x, y)] = PUR_1 if x % 2 == 0 else NAVY_1

    # 5) Crisp 1-2px dark outline so silhouette stays razor sharp when scaled down to 14x14
    outlined: dict[tuple[int, int], tuple[int, int, int, int]] = {}
    for (x, y) in filled:
        for ox, oy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            nb = (x + ox, y + oy)
            if nb not in filled and 0 <= nb[0] < 40 and 0 <= nb[1] < 40:
                outlined[nb] = OUTLINE

    for (x, y), col in outlined.items():
        px[x, y] = col
    for (x, y), col in filled.items():
        px[x, y] = col

    # 6) Bold glowing cyan abyssal eye gem at the center-inner mount (cx=28, cy=20)
    cx, cy = 27.5, 20.0
    for y in range(14, 27):
        for x in range(21, 35):
            d = abs(x - cx) * 0.85 + abs(y - cy) * 1.1
            if d <= 5.6:
                if d <= 2.2:
                    px[x, y] = EYE_WHITE
                elif d <= 4.0:
                    px[x, y] = EYE_CYAN
                else:
                    px[x, y] = OUTLINE

    out = Image.new("RGBA", (80, 40), (0, 0, 0, 0))
    out.paste(left, (0, 0))
    out.paste(left.transpose(Image.FLIP_LEFT_RIGHT), (40, 0))
    return out


def build_crown() -> Image.Image:
    """28x13 RGBA: bottom-center spiky royal-purple dorsal crest with glowing cyan core diamond."""
    img = Image.new("RGBA", (28, 13), (0, 0, 0, 0))
    px = img.load()
    cx = 13.5

    filled: dict[tuple[int, int], tuple[int, int, int, int]] = {}
    # Horizontal mounting bar along top
    for y in range(1, 5):
        for x in range(2, 26):
            filled[(x, y)] = PUR_4 if y == 1 else (NAVY_1 if y == 4 else PUR_2)

    # Three crisp downward spikes (center tallest)
    for sx, max_y, base_hw in ((6, 9, 3), (13.5, 11, 5), (21, 9, 3)):
        for y in range(3, max_y + 1):
            t = (y - 3) / max(1, max_y - 3)
            hw = int(round(base_hw * (1.0 - t * 0.78)))
            for x in range(int(round(sx - hw)), int(round(sx + hw)) + 1):
                if 1 <= x <= 26:
                    if y >= max_y - 1:
                        filled[(x, y)] = GLOW_MAG if sx == 13.5 else PUR_4
                    elif abs(x - sx) <= 1 and sx == 13.5:
                        filled[(x, y)] = PUR_3
                    else:
                        filled[(x, y)] = PUR_1 if t > 0.55 else PUR_2

    for (x, y) in filled:
        for ox, oy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            nb = (x + ox, y + oy)
            if nb not in filled and 0 <= nb[0] < 28 and 0 <= nb[1] < 13:
                px[nb[0], nb[1]] = OUTLINE
    for (x, y), col in filled.items():
        px[x, y] = col

    # Cyan abyssal core gem in the center spike
    for y in range(2, 10):
        for x in range(10, 18):
            d = abs(x - cx) * 0.9 + abs(y - 5.5) * 1.1
            if d <= 2.9:
                px[x, y] = EYE_WHITE if d <= 1.2 else EYE_CYAN
    return img


def build_abyss_fill() -> Image.Image:
    """192x10 RGBA: paired 2-row banded abyssal HP fill (renders crisply at span x 5 with zero moire)."""
    w, h = 192, 10
    img = Image.new("RGBA", (w, h), (0, 0, 0, 255))
    px = img.load()

    # Horizontal sweep: deep navy -> rich royal purple -> bright amethyst-cyan ridge
    stops = [
        (0.00, (12, 32, 82)),
        (0.32, (28, 72, 152)),
        (0.62, (92, 42, 158)),
        (0.88, (148, 74, 224)),
        (1.00, (182, 120, 245)),
    ]

    def sample(t: float) -> tuple[int, int, int]:
        for i in range(len(stops) - 1):
            t0, c0 = stops[i]
            t1, c1 = stops[i + 1]
            if t0 <= t <= t1:
                return lerp_rgb(c0, c1, (t - t0) / max(1e-6, t1 - t0))
        return stops[-1][1]

    for x in range(w):
        t = x / float(w - 1)
        base = sample(t)
        for pair in range(5):  # 5 paired rows = exact 5px HUD height!
            if pair == 0:
                rgb = lerp_rgb(base, (226, 246, 255), 0.50)
            elif pair == 1:
                rgb = lerp_rgb(base, (124, 246, 255), 0.25 if (x // 6) % 2 == 0 else 0.12)
            elif pair == 2:
                rgb = base
            elif pair == 3:
                rgb = lerp_rgb(base, (10, 14, 38), 0.28)
            else:
                rgb = lerp_rgb(base, (6, 8, 24), 0.55)
            # Subtle discrete vertical armor plate ticks (every 16px) — paired rows avoid moire
            if x % 16 == 0 and pair in (1, 2, 3):
                rgb = lerp_rgb(rgb, (14, 8, 32), 0.35)
            # Crisp cyan/magenta bioluminescent flecks along row 1/2
            if pair == 1 and (x % 24 in (10, 11)):
                rgb = (124, 246, 255)
            elif pair == 3 and (x % 24 in (20, 21)):
                rgb = (255, 108, 232)
            px[x, pair * 2] = (*rgb, 255)
            px[x, pair * 2 + 1] = (*rgb, 255)
    return img


def load_font(size: int):
    for candidate in (
        r"C:\Windows\Fonts\meiryob.ttc",
        r"C:\Windows\Fonts\YuGothB.ttc",
        r"C:\Windows\Fonts\msgothic.ttc",
    ):
        if Path(candidate).exists():
            try:
                return ImageFont.truetype(candidate, size)
            except OSError:
                pass
    return ImageFont.load_default()


def render_preview(flukes: Image.Image, crown: Image.Image, abyss: Image.Image) -> Image.Image:
    cfg = json.loads(BOSS_JSON.read_text(encoding="utf-8"))
    theme = cfg["themes"]["solarion:deep_sea_whale"]
    tip = 14
    span = cfg["width"] - 2 * tip  # 204
    bar_h = cfg["height"]          # 5
    rim = hx(theme["rim"])
    track = hx(theme["track"])
    trail_c = hx(theme["trail"])
    shimmer_c = hx(theme["shimmer"])
    name_c = hx(theme["name"])

    scale = 3
    w_gui = 280
    row_h = 34
    sheet = Image.new("RGBA", (w_gui * scale, (row_h * 3 + 22) * scale), (8, 13, 30, 255))
    font = load_font(9 * scale)
    label_font = load_font(7 * scale)

    states = [
        ("100% HP", 1.00, 1.00, 0.2),
        ("62% HP (ダメージ残像)", 0.62, 0.80, 0.5),
        ("18% HP (低体力パルス)", 0.18, 0.26, 0.8),
    ]

    end_l = flukes.crop((0, 0, 40, 40)).resize((tip * scale, tip * scale), Image.Resampling.NEAREST)
    end_r = flukes.crop((40, 0, 80, 40)).resize((tip * scale, tip * scale), Image.Resampling.NEAREST)
    crest = crown.resize((12 * scale, 5 * scale), Image.Resampling.NEAREST)

    draw = ImageDraw.Draw(sheet, "RGBA")
    for idx, (tag, hp, trail, phase) in enumerate(states):
        y = 10 + idx * row_h
        cx = w_gui // 2
        left = cx - span // 2
        right = left + span
        top = y + 12 + (tip - bar_h) // 2
        mid = top + bar_h // 2

        draw.text((8 * scale, (y + 1) * scale), tag, fill=(146, 178, 224, 255), font=label_font)
        # Boss name centered with subtle shadow
        title = "ザ・アビス"
        bbox = draw.textbbox((0, 0), title, font=font)
        tw = bbox[2] - bbox[0]
        tx = cx * scale - tw // 2
        draw.text((tx + scale, y * scale + scale), title, fill=(0, 0, 0, 210), font=font)
        draw.text((tx, y * scale), title, fill=name_c, font=font)

        # Rim + Track
        draw.rectangle([(left - 1) * scale, (top - 1) * scale, (right + 1) * scale - 1, (top + bar_h + 1) * scale - 1], fill=rim)
        draw.rectangle([left * scale, top * scale, right * scale - 1, (top + bar_h) * scale - 1], fill=track)

        end_px = round(span * hp)
        tail_px = round(span * trail)
        if tail_px > end_px:
            draw.rectangle([(left + end_px) * scale, top * scale, (left + tail_px) * scale - 1, (top + bar_h) * scale - 1], fill=trail_c)

        if end_px > 0:
            crop_w = max(1, round(192 * hp))
            fill_part = abyss.crop((0, 0, crop_w, 10)).resize((end_px * scale, bar_h * scale), Image.Resampling.NEAREST)
            sheet.alpha_composite(fill_part, (left * scale, top * scale))
            shimmer_layer = Image.new("RGBA", sheet.size, (0, 0, 0, 0))
            sdraw = ImageDraw.Draw(shimmer_layer)
            strength = 0.23 + (0.35 if hp <= cfg["lowHealth"] else 0.0)
            for i in range(0, end_px, 4):
                wave = 0.5 + 0.5 * math.cos((i * theme["waves"] / float(span) - phase) * math.tau)
                alpha = int(round(255 * cfg["glowAlpha"] * strength * wave * wave))
                if alpha > 0:
                    x0 = (left + i) * scale
                    x1 = (left + min(end_px, i + 4)) * scale - 1
                    sdraw.rectangle([x0, top * scale, x1, (top + bar_h) * scale - 1], fill=(*shimmer_c[:3], alpha))
            sheet = Image.alpha_composite(sheet, shimmer_layer)
            draw = ImageDraw.Draw(sheet, "RGBA")

        sheet.alpha_composite(end_l, ((left - tip + 2) * scale, (mid - tip // 2) * scale))
        sheet.alpha_composite(end_r, ((right - 2) * scale, (mid - tip // 2) * scale))
        sheet.alpha_composite(crest, ((cx - 6) * scale, (top + bar_h - 1) * scale))

    return sheet.convert("RGB")


def main() -> None:
    flukes = build_flukes()
    crown = build_crown()
    abyss = build_abyss_fill()
    flukes.save(OUT_DIR / "flukes.png")
    crown.save(OUT_DIR / "crown.png")
    abyss.save(OUT_DIR / "abyss.png")
    preview = render_preview(flukes, crown, abyss)
    preview.save(ARTIFACT_DIR / "deep_sea_whale_boss_bar_preview.png")
    print("Wrote deep_sea/{flukes,crown,abyss}.png and boss bar preview!")


if __name__ == "__main__":
    main()
