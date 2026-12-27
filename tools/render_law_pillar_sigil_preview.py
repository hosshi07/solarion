"""Render preview of Sacred Judgment Pillar aerial origin (law_judgment_pillar) and ground base (law_judgment_pillar_base) sigils."""
from pathlib import Path
import json
import math
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
SIGILS = ROOT / "src/main/resources/assets/solarion/vfx/sigils.json"
ART_OUT = Path(r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc\law_temple_previews")
BUILD_OUT = ROOT / "build/law_temple_previews"
ART_OUT.mkdir(parents=True, exist_ok=True)
BUILD_OUT.mkdir(parents=True, exist_ok=True)

def load_font(sz):
    for p in [r"C:\Windows\Fonts\meiryo.ttc", r"C:\Windows\Fonts\msgothic.ttc", r"C:\Windows\Fonts\YuGothM.ttc"]:
        if Path(p).exists():
            return ImageFont.truetype(p, sz)
    return ImageFont.load_default()

def hex_rgb(s):
    return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16))

def draw_planes(d, style, proj, base_alpha=242):
    pal = [hex_rgb(c) for c in style["palette"]]
    planes = style["planes"]
    for pi, plane in reversed(list(enumerate(planes))):
        pz = plane["z"]
        col = pal[pi % len(pal)]
        for part in plane["parts"]:
            t = part["type"]
            r = part["radius"]
            ox = part.get("x", 0.0)
            oy = part.get("y", 0.0)
            lw = max(2, int(round(part.get("width", 0.01) * 260)))
            if t == "ring":
                segs = 72
                pts = [proj(ox + math.cos(i * math.tau / segs) * r,
                            oy + math.sin(i * math.tau / segs) * r, pz)
                       for i in range(segs + 1)]
                d.line(pts, fill=col + (base_alpha,), width=lw)
            elif t == "polygon":
                n = part["count"]
                ph = math.radians(part.get("phase", 0.0))
                pts = [proj(ox + math.cos(ph + i * math.tau / n) * r,
                            oy + math.sin(ph + i * math.tau / n) * r, pz)
                       for i in range(n + 1)]
                d.line(pts, fill=col + (min(255, base_alpha + 8),), width=lw)

def bg_panel(size):
    w, h = size
    im = Image.new("RGBA", (w, h), (16, 20, 34, 255))
    d = ImageDraw.Draw(im, "RGBA")
    for y in range(h):
        t = y / max(1, h - 1)
        d.line([(0, y), (w, y)], fill=(int(14 + 16 * t), int(18 + 20 * t), int(34 + 28 * t), 255))
    return im, d

def draw_top(style, size):
    im, d = bg_panel(size)
    w, h = size
    sc = min(w, h) * 0.36
    draw_planes(d, style, lambda x, y, z: (w * 0.5 + x * sc, h * 0.52 - y * sc))
    return im

def draw_iso(top_style, base_style, size):
    im, d = bg_panel(size)
    w, h = size
    cx = w * 0.5
    top_y = h * 0.32
    bot_y = h * 0.82
    base_sc = min(w, h) * 0.31
    top_sc = min(w, h) * 0.28

    # Foot sigil rendered underneath the descending column
    base_depth = base_style.get("depth", 0.22)
    draw_planes(d, base_style,
                lambda x, y, z: (cx + x * base_sc, bot_y - y * base_sc * 0.34 - z * base_depth * base_sc * 0.9),
                base_alpha=245)

    # Translucent descending golden pillar
    pw = w * 0.13
    for step in range(3):
        mul = [1.0, 0.55, 0.26][step]
        col = [(248, 214, 108, 65), (255, 248, 204, 108), (255, 255, 244, 165)][step]
        d.rectangle([cx - pw * mul, top_y, cx + pw * mul, bot_y], fill=col)

    # Aerial 3-layer origin sigil stacked above the column
    top_depth = top_style.get("depth", 0.68)
    draw_planes(d, top_style,
                lambda x, y, z: (cx + x * top_sc, top_y - y * top_sc * 0.34 - z * top_depth * top_sc * 1.1),
                base_alpha=242)
    return im

def main():
    raw = json.loads(SIGILS.read_text(encoding="utf-8"))
    top_style = raw["styles"]["law_judgment_pillar"]
    base_style = raw["styles"]["law_judgment_pillar_base"]

    sheet = Image.new("RGBA", (1420, 500), (12, 15, 24, 255))
    sd = ImageDraw.Draw(sheet)
    f_t, f_l = load_font(22), load_font(16)
    sd.text((24, 14), "聖裁の光柱 — 上空発生源（3層）＋ 足元魔法陣（2層・円形＋三角形のみ）", font=f_t, fill=(255, 240, 190, 255))

    p_top = draw_top(top_style, (430, 410))
    p_base = draw_top(base_style, (430, 410))
    p_iso = draw_iso(top_style, base_style, (490, 410))
    for im, px, py, lbl in [
        (p_top, 24, 62, "発生源 上空3層（law_judgment_pillar）"),
        (p_base, 466, 62, "足元 接地2層（law_judgment_pillar_base）"),
        (p_iso, 908, 62, "全体図（上空3層 → 光柱 → 足元2層）"),
    ]:
        sheet.paste(im, (px, py))
        sd.rectangle([px, py, px + im.width, py + im.height], outline=(224, 190, 92, 220), width=2)
        sd.text((px + 12, py + 10), lbl, font=f_l, fill=(255, 246, 212, 255))

    name = "law_judgment_pillar_sigil_preview.png"
    sheet.save(ART_OUT / name)
    sheet.save(BUILD_OUT / name)
    print("Saved", ART_OUT / name)

if __name__ == "__main__":
    main()