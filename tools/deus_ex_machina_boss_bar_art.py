"""Generate bespoke pixel-art Boss Health Bar textures for 「デウス・エクス・マキナ」
(solarion:library_deus_ex_machina) matching exact BossBarsTest / BossHud.java dimensions:
  - deus/wings.png  : 80x40 RGBA (left [0..40], right [40..80] -> 14x14 on screen)
  - deus/gear.png   : 28x13 RGBA (bottom center crest -> 12x5 on screen)
  - deus/aether.png : 192x10 RGBA (paired 2-row banded gauge -> span x 5 on screen)

Also renders a 3-state HUD preview sheet into the artifact directory:
  deus_ex_machina_boss_bar_preview.png

Run from repo root: python tools/deus_ex_machina_boss_bar_art.py
"""
from __future__ import annotations

import json
import math
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
OUT_DIR = ROOT / "src/main/resources/assets/solarion/textures/gui/boss/deus"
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


OUTLINE = hx("#090b14")
OBS_0   = hx("#121626")
OBS_1   = hx("#1f2640")
OBS_2   = hx("#313a5c")
GOLD_0  = hx("#8c641b")
GOLD_1  = hx("#c79734")
GOLD_2  = hx("#e8be5a")
GOLD_3  = hx("#ffe596")
CYAN_0  = hx("#2ea8d6")
CYAN_1  = hx("#74ecff")
CYAN_W  = hx("#f2ffff")


def build_wings() -> Image.Image:
    """80x40 RGBA: mirrored black-and-gold clockwork wing-crescent & cyan core gem."""
    left = Image.new("RGBA", (40, 40), (0, 0, 0, 0))
    px = left.load()
    filled: dict[tuple[int, int], tuple[int, int, int, int]] = {}

    # Upper sleek mechanical wing blade
    for x in range(2, 39):
        t = (x - 2) / 36.0
        yc = 15.0 - 7.5 * (1.0 - t)
        hh = 2.0 + 4.8 * (t ** 0.8)
        for y in range(max(2, int(round(yc - hh))), min(22, int(round(yc + hh)))):
            rel = (y - (yc - hh)) / max(1.0, hh * 2.0)
            if rel < 0.28:
                col = GOLD_3 if x % 3 == 0 else GOLD_2
            elif rel < 0.55:
                col = OBS_1
            else:
                col = GOLD_1 if rel > 0.82 else OBS_2
            filled[(x, y)] = col

    # Lower secondary blade feather
    for x in range(9, 39):
        t = (x - 9) / 29.0
        yc = 24.5 + 5.5 * (1.0 - t)
        hh = 1.6 + 3.6 * (t ** 0.85)
        for y in range(max(18, int(round(yc - hh))), min(37, int(round(yc + hh)))):
            rel = (y - (yc - hh)) / max(1.0, hh * 2.0)
            filled[(x, y)] = CYAN_1 if (x < 16 and 0.3 < rel < 0.7) else (GOLD_2 if rel < 0.32 else OBS_0)

    # Vertical gold mounting collar
    for y in range(11, 30):
        for x in range(32, 39):
            filled[(x, y)] = GOLD_3 if (x >= 37 and y in (12, 13, 27, 28)) else (GOLD_2 if x >= 36 else OBS_1)

    for (x, y) in filled:
        for ox, oy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            nb = (x + ox, y + oy)
            if nb not in filled and 0 <= nb[0] < 40 and 0 <= nb[1] < 40:
                px[nb[0], nb[1]] = OUTLINE
    for (x, y), col in filled.items():
        px[x, y] = col

    # Crisp ice-cyan core gem at inner mount
    cx, cy = 28.0, 20.0
    for y in range(14, 27):
        for x in range(22, 35):
            d = abs(x - cx) * 0.9 + abs(y - cy) * 1.05
            if d <= 5.4:
                px[x, y] = CYAN_W if d <= 2.1 else (CYAN_1 if d <= 3.9 else OUTLINE)

    out = Image.new("RGBA", (80, 40), (0, 0, 0, 0))
    out.paste(left, (0, 0))
    out.paste(left.transpose(Image.FLIP_LEFT_RIGHT), (40, 0))
    return out


def build_gear() -> Image.Image:
    """28x13 RGBA: golden astrolabe gear-star crest cradling cyan diamond center."""
    img = Image.new("RGBA", (28, 13), (0, 0, 0, 0))
    px = img.load()
    cx = 13.5
    filled: dict[tuple[int, int], tuple[int, int, int, int]] = {}
    for y in range(1, 5):
        for x in range(2, 26):
            filled[(x, y)] = GOLD_3 if y == 1 else (OBS_1 if y == 4 else GOLD_1)
    for sx, max_y, bw in ((6, 9, 2.5), (13.5, 11, 5.2), (21, 9, 2.5)):
        for y in range(3, max_y + 1):
            t = (y - 3) / max(1, max_y - 3)
            hw = int(round(bw * (1.0 - t * 0.72)))
            for x in range(int(round(sx - hw)), int(round(sx + hw)) + 1):
                if 1 <= x <= 26:
                    filled[(x, y)] = GOLD_3 if y <= 4 else (GOLD_2 if y <= 7 else GOLD_0)
    for (x, y) in filled:
        for ox, oy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            nb = (x + ox, y + oy)
            if nb not in filled and 0 <= nb[0] < 28 and 0 <= nb[1] < 13:
                px[nb[0], nb[1]] = OUTLINE
    for (x, y), col in filled.items():
        px[x, y] = col
    for y in range(2, 10):
        for x in range(10, 18):
            d = abs(x - cx) * 0.9 + abs(y - 5.5) * 1.1
            if d <= 2.9:
                px[x, y] = CYAN_W if d <= 1.2 else CYAN_1
    return img


def build_aether_fill() -> Image.Image:
    """192x10 RGBA: paired 2-row banded obsidian-gold-to-ice-cyan arcane gauge."""
    w, h = 192, 10
    img = Image.new("RGBA", (w, h), (0, 0, 0, 255))
    px = img.load()
    stops = [
        (0.00, (34, 42, 72)),
        (0.32, (88, 128, 182)),
        (0.65, (116, 232, 252)),
        (0.88, (232, 198, 106)),
        (1.00, (255, 229, 150)),
    ]

    def sample(t: float):
        for i in range(len(stops) - 1):
            t0, c0 = stops[i]; t1, c1 = stops[i + 1]
            if t0 <= t <= t1:
                return lerp_rgb(c0, c1, (t - t0) / max(1e-6, t1 - t0))
        return stops[-1][1]

    for x in range(w):
        base = sample(x / float(w - 1))
        for pair in range(5):
            if pair == 0:
                rgb = lerp_rgb(base, (248, 252, 255), 0.55)
            elif pair == 1:
                rgb = lerp_rgb(base, (255, 229, 150), 0.25 if (x // 8) % 2 == 0 else 0.10)
            elif pair == 2:
                rgb = base
            elif pair == 3:
                rgb = lerp_rgb(base, (16, 20, 38), 0.30)
            else:
                rgb = lerp_rgb(base, (10, 12, 24), 0.58)
            if x % 16 == 0 and pair in (1, 2, 3):
                rgb = lerp_rgb(rgb, (14, 16, 28), 0.42)
            if pair == 2 and (x % 24 in (11, 12)):
                rgb = (244, 252, 255)
            px[x, pair * 2] = (*rgb, 255)
            px[x, pair * 2 + 1] = (*rgb, 255)
    return img


def load_font(size: int):
    for candidate in (r"C:\Windows\Fonts\meiryob.ttc", r"C:\Windows\Fonts\YuGothB.ttc"):
        if Path(candidate).exists():
            try:
                return ImageFont.truetype(candidate, size)
            except OSError:
                pass
    return ImageFont.load_default()


def render_preview(wings: Image.Image, gear: Image.Image, fill: Image.Image) -> Image.Image:
    cfg = json.loads(BOSS_JSON.read_text(encoding="utf-8"))
    theme = cfg["themes"]["solarion:library_deus_ex_machina"]
    tip = 14
    span = cfg["width"] - 2 * tip
    bar_h = cfg["height"]
    rim = hx(theme["rim"]); track = hx(theme["track"])
    trail_c = hx(theme["trail"]); shimmer_c = hx(theme["shimmer"]); name_c = hx(theme["name"])

    scale = 3
    w_gui = 280; row_h = 34
    sheet = Image.new("RGBA", (w_gui * scale, (row_h * 3 + 22) * scale), (10, 13, 26, 255))
    font = load_font(9 * scale); label_font = load_font(7 * scale)
    end_l = wings.crop((0, 0, 40, 40)).resize((tip * scale, tip * scale), Image.Resampling.NEAREST)
    end_r = wings.crop((40, 0, 80, 40)).resize((tip * scale, tip * scale), Image.Resampling.NEAREST)
    crest = gear.resize((12 * scale, 5 * scale), Image.Resampling.NEAREST)

    for idx, (tag, hp, trail, phase) in enumerate([
        ("100% HP", 1.00, 1.00, 0.2),
        ("54% HP (ダメージ残像)", 0.54, 0.74, 0.5),
        ("20% HP (フェーズ2低体力)", 0.20, 0.30, 0.8),
    ]):
        draw = ImageDraw.Draw(sheet, "RGBA")
        y = 10 + idx * row_h; cx = w_gui // 2; left = cx - span // 2; right = left + span
        top = y + 12 + (tip - bar_h) // 2; mid = top + bar_h // 2
        draw.text((8 * scale, (y + 1) * scale), tag, fill=(176, 210, 232, 255), font=label_font)
        title = "デウス・エクス・マキナ"
        bbox = draw.textbbox((0, 0), title, font=font)
        tx = cx * scale - (bbox[2] - bbox[0]) // 2
        draw.text((tx + scale, y * scale + scale), title, fill=(0, 0, 0, 210), font=font)
        draw.text((tx, y * scale), title, fill=name_c, font=font)
        draw.rectangle([(left - 1) * scale, (top - 1) * scale, (right + 1) * scale - 1, (top + bar_h + 1) * scale - 1], fill=rim)
        draw.rectangle([left * scale, top * scale, right * scale - 1, (top + bar_h) * scale - 1], fill=track)
        end_px = round(span * hp); tail_px = round(span * trail)
        if tail_px > end_px:
            draw.rectangle([(left + end_px) * scale, top * scale, (left + tail_px) * scale - 1, (top + bar_h) * scale - 1], fill=trail_c)
        if end_px > 0:
            crop_w = max(1, round(192 * hp))
            fp = fill.crop((0, 0, crop_w, 10)).resize((end_px * scale, bar_h * scale), Image.Resampling.NEAREST)
            sheet.alpha_composite(fp, (left * scale, top * scale))
            ov = Image.new("RGBA", sheet.size, (0, 0, 0, 0)); sd = ImageDraw.Draw(ov)
            strength = 0.23 + (0.32 if hp <= cfg["lowHealth"] else 0.0)
            for i in range(0, end_px, 4):
                wave = 0.5 + 0.5 * math.cos((i * theme["waves"] / float(span) - phase) * math.tau)
                al = int(round(255 * cfg["glowAlpha"] * strength * wave * wave))
                if al > 0:
                    sd.rectangle([(left + i) * scale, top * scale, (left + min(end_px, i + 4)) * scale - 1, (top + bar_h) * scale - 1], fill=(*shimmer_c[:3], al))
            sheet = Image.alpha_composite(sheet, ov)
        sheet.alpha_composite(end_l, ((left - tip + 2) * scale, (mid - tip // 2) * scale))
        sheet.alpha_composite(end_r, ((right - 2) * scale, (mid - tip // 2) * scale))
        sheet.alpha_composite(crest, ((cx - 6) * scale, (top + bar_h - 1) * scale))
    return sheet.convert("RGB")


def main() -> None:
    wings = build_wings(); gear = build_gear(); fill = build_aether_fill()
    wings.save(OUT_DIR / "wings.png")
    gear.save(OUT_DIR / "gear.png")
    fill.save(OUT_DIR / "aether.png")
    # Write preview only if theme is already registered in solarion-boss-bars.json
    cfg = json.loads(BOSS_JSON.read_text(encoding="utf-8"))
    if "solarion:library_deus_ex_machina" in cfg["themes"]:
        render_preview(wings, gear, fill).save(ARTIFACT_DIR / "deus_ex_machina_boss_bar_preview.png")
    print("Wrote deus/{wings,gear,aether}.png!")


if __name__ == "__main__":
    main()
