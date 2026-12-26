"""Generate lightweight, anti-crush decorative Boss Health Bar textures (100% original)
matching the updated docs/20-boss-health-bar.md & BossHud.java:
  - Top bar: borderless boss name + slim 5px HP bar (width 232, height 5)
  - Small crisp end ornaments (80x40 -> 14x14) & center crest (28x13 -> 12x5)
  - Paired 2-row banded gauges (192x10 -> span x 5) with zero moire
  - Post-scan boss-side display: traditional HP bar + current/max HP numbers only

Exact BossBarsTest dimensions:
  bloom/wings.png, queen/wings.png : 80x40 RGBA
  bloom/flower.png, queen/moon.png : 28x13 RGBA
  bloom/sap.png, queen/blood.png   : 192x10 RGBA
"""
from __future__ import annotations

import json
import math
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
GUI_BOSS = ROOT / "src/main/resources/assets/solarion/textures/gui/boss"
ARTIFACT_PREVIEWS = Path(r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc\previews")
BUILD_BAR_PREVIEWS = ROOT / "build/boss_bar_previews"
BOSS_JSON = ROOT / "src/main/resources/solarion-boss-bars.json"

for d in (GUI_BOSS / "bloom", GUI_BOSS / "queen", ARTIFACT_PREVIEWS, BUILD_BAR_PREVIEWS):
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


def hex_rgb(s: str):
    return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16))


def paint_bold_blossom(img: Image.Image, cx: float, cy: float, r: float,
                       c_out, c_edge, c_mid, c_hi, c_core, c_core_hi):
    """Bold, thick-stroke 5-petal blossom designed to stay crisp even when downsampled to 14x14."""
    w, h = img.size
    mask = {}
    rad = int(math.ceil(r + 2))
    for dy in range(-rad, rad + 1):
        for dx in range(-rad, rad + 1):
            x, y = int(round(cx + dx)), int(round(cy + dy))
            if not (0 <= x < w and 0 <= y < h):
                continue
            d = math.hypot(dx, dy)
            ang = math.atan2(dy, dx)
            lobe = 0.68 + 0.32 * max(0.0, math.cos(5.0 * ang - math.pi / 2))
            lim = r * lobe
            if d <= lim:
                if d <= r * 0.36:
                    col = c_core_hi if (dx + dy <= 0) else c_core
                elif d >= lim - 1.6:
                    col = c_edge
                elif dy < 2 and d < lim * 0.72:
                    col = c_hi
                else:
                    col = c_mid
                mask[(x, y)] = rgba(col, 255)
    # Thick 1.5-2px dark outline so edges never wash out on downscale
    for (x, y) in list(mask.keys()):
        for ox, oy in ((-1, 0), (1, 0), (0, -1), (0, 1), (-1, -1), (1, 1)):
            nb = (x + ox, y + oy)
            if nb not in mask and 0 <= nb[0] < w and 0 <= nb[1] < h:
                img.putpixel(nb, rgba(c_out, 255))
    for (x, y), col in mask.items():
        img.putpixel((x, y), col)


def paint_bold_rose(img: Image.Image, cx: float, cy: float, r: float,
                    c_out, c_dk, c_mid, c_hi, c_spec):
    """High-contrast layered crimson rose reading clearly at 14x14."""
    w, h = img.size
    mask = {}
    rad = int(math.ceil(r + 2))
    for dy in range(-rad, rad + 1):
        for dx in range(-rad, rad + 1):
            x, y = int(round(cx + dx)), int(round(cy + dy))
            if not (0 <= x < w and 0 <= y < h):
                continue
            d = math.hypot(dx, dy)
            ang = math.atan2(dy, dx)
            env = r * (0.86 + 0.14 * math.cos(5.0 * ang - 0.6))
            if d <= env:
                ring = math.sin(d * 0.95 + ang * 1.4)
                if d <= r * 0.28:
                    col = c_spec if (dx <= 0 and dy <= 0) else c_hi
                elif d >= env - 1.5:
                    col = c_dk
                elif ring > 0.25 and dy <= 2:
                    col = c_hi
                elif ring < -0.35:
                    col = c_dk
                else:
                    col = c_mid
                mask[(x, y)] = rgba(col, 255)
    for (x, y) in list(mask.keys()):
        for ox, oy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            nb = (x + ox, y + oy)
            if nb not in mask and 0 <= nb[0] < w and 0 <= nb[1] < h:
                img.putpixel(nb, rgba(c_out, 255))
    for (x, y), col in mask.items():
        img.putpixel((x, y), col)


def build_bloom_assets():
    """Flower Guardian: emerald jade, antique gold, pale blossom — clean bold silhouettes for 14x14 & 12x5."""
    OUT = (10, 32, 22)
    LEAF_DK = (20, 88, 56)
    LEAF_MID = (44, 152, 98)
    LEAF_HI = (118, 232, 168)

    GOLD_OUT = (46, 28, 8)
    GOLD_MID = (212, 162, 58)
    GOLD_HI = (252, 226, 128)
    GOLD_SPEC = (255, 250, 212)

    PETAL_DK = (224, 134, 164)
    PETAL_MID = (252, 198, 214)
    PETAL_HI = (255, 240, 244)

    # 1. wings.png (80x40 -> rendered at 14x14 each end)
    wl = Image.new("RGBA", (40, 40), (0, 0, 0, 0))
    d = ImageDraw.Draw(wl)

    # Clean thick upper sweeping leaf curving gracefully left-upward
    upper_leaf = [(35, 19), (26, 11), (13, 6), (4, 5), (9, 14), (20, 20)]
    d.polygon(upper_leaf, fill=rgba(LEAF_MID), outline=rgba(OUT))
    d.polygon([(33, 18), (24, 12), (12, 8), (6, 6), (11, 13), (22, 18)], fill=rgba(LEAF_HI))
    d.line([(34, 18), (10, 7)], fill=rgba(GOLD_HI), width=2)

    # Clean curved lower vine & leaf
    lower_leaf = [(34, 21), (24, 24), (11, 29), (5, 34), (16, 33), (28, 27)]
    d.polygon(lower_leaf, fill=rgba(LEAF_DK), outline=rgba(OUT))
    d.polygon([(32, 22), (22, 26), (11, 30), (16, 31), (27, 26)], fill=rgba(LEAF_MID))
    d.line([(34, 21), (10, 32)], fill=rgba(GOLD_MID), width=2)

    # Thick golden mounting bar clasp on right edge connecting cleanly to 5px bar rim
    d.rounded_rectangle([32, 14, 39, 26], radius=2, fill=rgba(GOLD_MID), outline=rgba(GOLD_OUT), width=2)
    d.line([(34, 16), (37, 16)], fill=rgba(GOLD_SPEC), width=2)

    # Bold central pale-blossom 5-petal flower dominating the 14x14 silhouette
    paint_bold_blossom(wl, 22, 20, 10.5, OUT, PETAL_DK, PETAL_MID, PETAL_HI, GOLD_MID, GOLD_SPEC)

    wings = Image.new("RGBA", (80, 40), (0, 0, 0, 0))
    wings.paste(wl, (0, 0))
    wings.paste(wl.transpose(Image.FLIP_LEFT_RIGHT), (40, 0))
    wings.save(GUI_BOSS / "bloom/wings.png")

    # 2. flower.png (28x13 -> rendered at 12x5 under bottom center of slim bar)
    fc = Image.new("RGBA", (28, 13), (0, 0, 0, 0))
    fd = ImageDraw.Draw(fc)
    # Bold emerald leaves sweeping cleanly left/right
    fd.polygon([(1, 1), (12, 1), (10, 8), (3, 5)], fill=rgba(LEAF_MID), outline=rgba(GOLD_HI), width=1)
    fd.polygon([(26, 1), (15, 1), (17, 8), (24, 5)], fill=rgba(LEAF_MID), outline=rgba(GOLD_HI), width=1)
    fd.line([(3, 3), (9, 6)], fill=rgba(LEAF_HI), width=2)
    fd.line([(24, 3), (18, 6)], fill=rgba(LEAF_HI), width=2)
    # Bold central pale-blossom diamond gem framed in bright gold (reads razor crisp at 12x5!)
    fd.polygon([(14, 0), (20, 6), (14, 12), (8, 6)], fill=rgba(GOLD_HI), outline=rgba(OUT), width=1)
    fd.polygon([(14, 2), (18, 6), (14, 10), (10, 6)], fill=rgba(PETAL_MID))
    fd.polygon([(14, 3), (16, 5), (14, 7), (12, 5)], fill=rgba(PETAL_HI))
    fc.save(GUI_BOSS / "bloom/flower.png")

    # 3. sap.png (192x10 -> paired 2-row horizontal bands, zero 1px moire when scaled to 5px!)
    sap = Image.new("RGBA", (192, 10), (0, 0, 0, 0))
    bands = [
        (146, 250, 198),  # rows 0-1: crisp mint specular top
        (68, 212, 148),   # rows 2-3: vivid emerald nectar
        (36, 174, 118),   # rows 4-5: rich jade body
        (22, 128, 86),    # rows 6-7: deep forest shadow
        (14, 82, 56),     # rows 8-9: grounded dark base
    ]
    for y in range(10):
        base = bands[y // 2]
        for x in range(192):
            u = x / 191.0
            # Gentle organic pale-blossom & gold shimmer wave (smooth horizontal gradient, no thin diagonals!)
            sw = 0.5 + 0.5 * math.sin(u * math.pi * 6.0)
            col = lerp_rgb(base, (226, 255, 232), sw * (0.28 if y < 4 else 0.10))
            if u > 0.84:
                col = lerp_rgb(col, (255, 232, 168), ((u - 0.84) / 0.16) * 0.42)
            sap.putpixel((x, y), rgba(col, 255))
    sap.save(GUI_BOSS / "bloom/sap.png")


def build_queen_assets():
    """Queen Elisabeth: obsidian, burnished gold, deep crimson, rose & bat wings — razor-sharp at 14x14 & 12x5."""
    OUT = (16, 4, 12)
    CRIM_DK = (98, 8, 28)
    CRIM_MID = (196, 20, 52)
    CRIM_HI = (255, 76, 104)
    CRIM_SPEC = (255, 224, 232)

    GOLD_OUT = (38, 18, 8)
    GOLD_MID = (206, 146, 52)
    GOLD_HI = (252, 218, 124)
    GOLD_SPEC = (255, 248, 214)

    # 1. wings.png (80x40 -> rendered at 14x14 each end)
    wl = Image.new("RGBA", (40, 40), (0, 0, 0, 0))
    d = ImageDraw.Draw(wl)

    # Bold, clean Gothic bat wing silhouette curving outward & upward with scalloped base
    bat_pts = [
        (35, 20), (31, 11), (18, 5), (3, 4),
        (7, 13), (3, 21), (11, 21), (15, 29),
        (22, 24), (29, 32), (34, 25),
    ]
    d.polygon(bat_pts, fill=rgba(CRIM_DK), outline=rgba(OUT))
    # Bright vivid crimson inner membrane bay so wing never turns black at 14x14
    d.polygon([(32, 19), (28, 12), (17, 7), (7, 7), (10, 14), (8, 19), (14, 19), (17, 24), (24, 21), (28, 26)],
              fill=rgba(CRIM_MID))
    d.line([(33, 18), (18, 6), (5, 5)], fill=rgba(GOLD_HI), width=3)
    d.line([(33, 19), (11, 18)], fill=rgba(CRIM_HI), width=2)

    # Crisp gold rim clasp on right edge connecting cleanly to 5px bar rim
    d.rounded_rectangle([32, 14, 39, 26], radius=2, fill=rgba(GOLD_MID), outline=rgba(GOLD_OUT), width=2)
    d.line([(34, 16), (37, 16)], fill=rgba(GOLD_SPEC), width=2)

    # Bold crimson rose anchored at wing shoulder
    paint_bold_rose(wl, 24, 21, 9.2, OUT, CRIM_DK, CRIM_MID, CRIM_HI, CRIM_SPEC)

    wings = Image.new("RGBA", (80, 40), (0, 0, 0, 0))
    wings.paste(wl, (0, 0))
    wings.paste(wl.transpose(Image.FLIP_LEFT_RIGHT), (40, 0))
    wings.save(GUI_BOSS / "queen/wings.png")

    # 2. moon.png (28x13 -> rendered at 12x5 under bottom center of slim bar)
    mc = Image.new("RGBA", (28, 13), (0, 0, 0, 0))
    md = ImageDraw.Draw(mc)
    # Mini gold-edged obsidian-crimson bat wing finials
    md.polygon([(1, 1), (12, 1), (9, 8), (3, 5)], fill=rgba(CRIM_DK), outline=rgba(GOLD_HI), width=1)
    md.polygon([(26, 1), (15, 1), (18, 8), (24, 5)], fill=rgba(CRIM_DK), outline=rgba(GOLD_HI), width=1)
    md.line([(3, 3), (8, 6)], fill=rgba(CRIM_HI), width=2)
    md.line([(24, 3), (19, 6)], fill=rgba(CRIM_HI), width=2)
    # Crisp central golden crescent cradling a vivid glowing ruby blood-moon!
    md.ellipse([8, 0, 20, 12], fill=rgba(GOLD_HI), outline=rgba(OUT), width=1)
    md.ellipse([10, 1, 20, 10], fill=rgba(CRIM_DK))
    md.polygon([(15, 2), (19, 6), (15, 10), (11, 6)], fill=rgba(CRIM_HI))
    md.point((14, 5), fill=rgba(CRIM_SPEC))
    mc.save(GUI_BOSS / "queen/moon.png")

    # 3. blood.png (192x10 -> paired 2-row horizontal bands, zero moire when scaled to 5px!)
    blood = Image.new("RGBA", (192, 10), (0, 0, 0, 0))
    bands = [
        (255, 118, 142),  # rows 0-1: glossy rose highlight
        (228, 36, 68),    # rows 2-3: vivid scarlet liquid
        (178, 14, 42),    # rows 4-5: royal crimson body
        (118, 8, 28),     # rows 6-7: deep velvet wine shadow
        (68, 4, 18),      # rows 8-9: obsidian-blood base
    ]
    for y in range(10):
        base = bands[y // 2]
        for x in range(192):
            u = x / 191.0
            sw = 0.5 + 0.5 * math.sin(u * math.pi * 8.0)
            col = lerp_rgb(base, (255, 152, 168), sw * (0.28 if y < 4 else 0.12))
            if u > 0.85:
                col = lerp_rgb(col, (255, 212, 134), ((u - 0.85) / 0.15) * 0.42)
            blood.putpixel((x, y), rgba(col, 255))
    blood.save(GUI_BOSS / "queen/blood.png")


def _load_font(size: int):
    for p in (r"C:\Windows\Fonts\meiryob.ttc", r"C:\Windows\Fonts\msgothic.ttc", r"C:\Windows\Fonts\arialbd.ttf"):
        if Path(p).exists():
            return ImageFont.truetype(p, size)
    return ImageFont.load_default()


def draw_hud_bar(cfg: dict, theme_id: str, boss_name: str,
                 hp: float, trail: float, age: float,
                 scale: float = 2.0, width_override: int | None = None,
                 resample=Image.Resampling.LANCZOS) -> Image.Image:
    """Render top boss bar matching the EXACT BossHud.java layout & shimmer math."""
    theme = cfg["themes"][theme_id]
    ends_img = Image.open(GUI_BOSS / (theme["ends"] + ".png")).convert("RGBA")
    center_img = Image.open(GUI_BOSS / (theme["center"] + ".png")).convert("RGBA")
    fill_img = Image.open(GUI_BOSS / (theme["fill"] + ".png")).convert("RGBA")

    TIP = 14
    GAUGE = 192
    w_total = width_override if width_override is not None else cfg["width"]
    span = max(24, w_total - 2 * TIP)
    h = cfg["height"]
    low_hp = cfg["lowHealth"]
    pulse_ticks = cfg["pulseTicks"]
    glow_alpha = cfg["glowAlpha"]

    # Logical GUI canvas (1x)
    gui_w = span + 2 * TIP + 20
    gui_h = 34
    base = Image.new("RGBA", (gui_w, gui_h), (0, 0, 0, 0))
    d = ImageDraw.Draw(base)

    cx = gui_w // 2
    left = cx - span // 2
    right = left + span
    line_h = 9
    top = 3 + line_h + 3 + max(0, (TIP - h) // 2)
    mid = top + h // 2

    # 1px rim + track
    d.rectangle([left - 1, top - 1, right, top + h], fill=rgba(hex_rgb(theme["rim"])))
    d.rectangle([left, top, right - 1, top + h - 1], fill=rgba(hex_rgb(theme["track"])))

    end_px = int(round(span * hp))
    tail_px = int(round(span * trail))
    if tail_px > end_px:
        d.rectangle([left + end_px, top, left + tail_px - 1, top + h - 1], fill=rgba(hex_rgb(theme["trail"])))

    if end_px > 0:
        crop_w = max(1, int(round(GAUGE * hp)))
        gauge_strip = fill_img.crop((0, 0, crop_w, 10)).resize((end_px, h), resample)
        base.alpha_composite(gauge_strip, (left, top))
        # Shimmer waves matching BossHud.shimmer()
        phase = (age % theme["waveTicks"]) / theme["waveTicks"]
        strength = 0.23
        if hp <= low_hp and pulse_ticks > 0:
            strength += 0.25 * (1.0 + math.cos((age % pulse_ticks) * math.tau / pulse_ticks))
        shim_rgb = hex_rgb(theme["shimmer"])
        overlay = Image.new("RGBA", (end_px, h), (0, 0, 0, 0))
        od = ImageDraw.Draw(overlay)
        for i in range(0, end_px, 4):
            wave = 0.5 + 0.5 * math.cos((i * theme["waves"] / float(span) - phase) * math.tau)
            a = int(round(255 * glow_alpha * strength * wave * wave))
            if a > 0:
                od.rectangle([i, 0, min(end_px, i + 4) - 1, h - 1], fill=rgba(shim_rgb, a))
        base.alpha_composite(overlay, (left, top))

    # Downsampled lightweight ends (14x14) & center crest (12x5)
    l_end = ends_img.crop((0, 0, 40, 40)).resize((TIP, TIP), resample)
    r_end = ends_img.crop((40, 0, 80, 40)).resize((TIP, TIP), resample)
    c_img = center_img.resize((12, 5), resample)
    base.alpha_composite(l_end, (left - TIP + 2, mid - TIP // 2))
    base.alpha_composite(r_end, (right - 2, mid - TIP // 2))
    base.alpha_composite(c_img, (cx - 6, top + h - 1))

    # Upscale cleanly for studio inspection & stamp crisp borderless boss name
    out = base.resize((int(round(gui_w * scale)), int(round(gui_h * scale))), Image.NEAREST)
    od = ImageDraw.Draw(out)
    font = _load_font(max(9, int(round(9 * scale))))
    name_y = int(round(2 * scale))
    od.text((out.width // 2 + 1, name_y + 1), boss_name, fill=(0, 0, 0, 220), font=font, anchor="mt")
    od.text((out.width // 2, name_y), boss_name, fill=rgba(hex_rgb(theme["name"])), font=font, anchor="mt")
    return out


def draw_boss_side_scan(hp: float, max_hp: int, name_label: str) -> Image.Image:
    """Traditional boss-side HP bar & current/max numbers ONLY (no name or drop preview on boss side!)."""
    w, h = 196, 46
    im = Image.new("RGBA", (w, h), (22, 18, 30, 180))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle([1, 1, w - 2, h - 2], radius=6, outline=(88, 76, 104, 180))
    f_sm = _load_font(11)
    f_num = _load_font(12)
    d.text((w // 2, 6), "ボス側表示 (スキャン後)", fill=(182, 174, 200), font=f_sm, anchor="mt")
    # Traditional simple HP bar + number only
    bx0, bx1, by0, by1 = 22, w - 22, 24, 34
    d.rectangle([bx0 - 1, by0 - 1, bx1 + 1, by1 + 1], fill=(16, 12, 20, 240))
    fill_w = int(round((bx1 - bx0) * hp))
    if fill_w > 0:
        d.rectangle([bx0, by0, bx0 + fill_w, by1], fill=(224, 48, 72, 255) if "エリザベート" in name_label else (68, 212, 128, 255))
    cur = int(round(max_hp * hp))
    d.text((w // 2, 29), f"{cur} / {max_hp}", fill=(255, 255, 255, 255), font=f_num, anchor="mm")
    return im


def render_preview():
    cfg = json.loads(BOSS_JSON.read_text("utf-8"))
    W, H = 1380, 820
    sheet = Image.new("RGBA", (W, H), (14, 11, 20, 255))
    d = ImageDraw.Draw(sheet)
    for y in range(H):
        d.line([0, y, W, y], fill=rgba(lerp_rgb((24, 18, 32), (10, 8, 16), y / H)))

    title_f = _load_font(21)
    sec_f = _load_font(15)
    lbl_f = _load_font(12)

    d.text((30, 18), "Solarion Lightweight Boss Health Bar Assets — Updated Spec Preview", fill=(255, 228, 172), font=title_f)
    d.text((30, 48), "Top: borderless boss name + slim 5px bar (232×5) | Boss-side on scan: traditional HP bar & numbers only | Ends 80×40→14×14, Center 28×13→12×5",
           fill=(192, 184, 210), font=lbl_f)

    states = [
        ("1. 遭遇時 (Encounter — 上部のみ・数字なし)", 1.0, 1.0, 10.0, False),
        ("2. スキャン後 (Post-scan — 上部＋ボス側のHPバーと数字のみ)", 0.78, 0.78, 24.0, True),
        ("3. ダメージ直後 (Damage Afterimage Trail)", 0.46, 0.72, 34.0, True),
        ("4. HP低下時 (Low-HP Pulse Shimmer ≤25%)", 0.19, 0.28, 0.0, True),
    ]

    cols = [
        ("solarion:flower_guardian", "花の守護者", 450, 30),
        ("solarion:elisabeth", "吸血鬼の女王 エリザベート", 900, 706),
    ]

    for tid, bname, max_hp, ox in cols:
        col_name = hex_rgb(cfg["themes"][tid]["name"])
        d.text((ox, 82), f"◆ {bname} ({tid})", fill=rgba(col_name), font=sec_f)
        for i, (lab, hp, tr, age, scanned) in enumerate(states):
            sy = 112 + i * 116
            d.rounded_rectangle([ox - 4, sy - 4, ox + 642, sy + 102], radius=8,
                                fill=(26, 20, 34, 205), outline=(74, 58, 92, 185))
            d.text((ox + 10, sy + 2), lab, fill=(224, 216, 236), font=lbl_f)
            bar = draw_hud_bar(cfg, tid, bname, hp, tr, age, scale=2.0)
            sheet.alpha_composite(bar, (ox + 12, sy + 26))
            if scanned:
                side = draw_boss_side_scan(hp, max_hp, bname)
                sheet.alpha_composite(side, (ox + 440, sy + 48))

    # Bottom row: Small Screen test (width=176px) + Real-size (14x14 / 12x5) & 3x Zoom Anti-Crush check
    d.rounded_rectangle([26, 584, W - 26, 796], radius=10, fill=(20, 16, 28, 235), outline=(92, 72, 108))
    d.text((44, 596), "◆ 小画面視認性 (width 176px, 1× 実寸) & 縮小潰れ検証 (80×40→14×14, 28×13→12×5)",
           fill=(255, 224, 168), font=sec_f)

    for idx, (tid, bname, max_hp, _) in enumerate(cols):
        sx = 44 + idx * 336
        d.rectangle([sx, 632, sx + 312, 726], fill=(34, 40, 56) if idx == 0 else (36, 14, 24), outline=(108, 96, 126))
        sm = draw_hud_bar(cfg, tid, bname, 0.22, 0.36, 0.0, scale=1.0, width_override=176)
        sheet.alpha_composite(sm, (sx + (312 - sm.width) // 2, 644))
        side_sm = draw_boss_side_scan(0.22, max_hp, bname)
        sheet.alpha_composite(side_sm, (sx + (312 - side_sm.width) // 2, 678))
        d.text((sx + 10, 738), f"{bname}（小画面1×実寸）", fill=(198, 190, 214), font=lbl_f)

    # Anti-crush ornament closeup: native 40x40 vs downsampled 14x14 (zoomed 3x -> 42x42)
    bx = 730
    for idx, (sub, cname) in enumerate((("bloom", "flower"), ("queen", "moon"))):
        ox = bx + idx * 304
        d.rounded_rectangle([ox, 628, ox + 286, 782], radius=8, fill=(14, 10, 20), outline=(88, 66, 104))
        w_src = Image.open(GUI_BOSS / f"{sub}/wings.png").convert("RGBA").crop((0, 0, 40, 40))
        c_src = Image.open(GUI_BOSS / f"{sub}/{cname}.png").convert("RGBA")
        # Show source 2x (80x80) and actual downsampled 14x14 blown up 4x (56x56)
        sheet.alpha_composite(w_src.resize((80, 80), Image.NEAREST), (ox + 14, 662))
        w14 = w_src.resize((14, 14), Image.Resampling.LANCZOS)
        sheet.alpha_composite(w14.resize((56, 56), Image.NEAREST), (ox + 112, 674))
        c12 = c_src.resize((12, 5), Image.Resampling.LANCZOS)
        sheet.alpha_composite(c_src.resize((56, 26), Image.NEAREST), (ox + 190, 670))
        sheet.alpha_composite(c12.resize((48, 20), Image.NEAREST), (ox + 194, 712))
        d.text((ox + 14, 636), f"{sub}: 原画(左) → 実寸縮小表示(右)", fill=(224, 214, 236), font=lbl_f)
        d.text((ox + 108, 742), "14×14(4×)", fill=(182, 174, 198), font=lbl_f)
        d.text((ox + 190, 742), "12×5(4×)", fill=(182, 174, 198), font=lbl_f)

    for p in (BUILD_BAR_PREVIEWS / "boss_health_bar_preview.png",
              ARTIFACT_PREVIEWS / "boss_health_bar_preview.png"):
        sheet.save(p)
    print("Saved updated boss_health_bar_preview.png")


if __name__ == "__main__":
    build_bloom_assets()
    build_queen_assets()
    render_preview()
