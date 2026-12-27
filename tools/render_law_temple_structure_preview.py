"""Render multi-angle preview sheet from the exact exported TempleLayout voxel map.

Input:
  solarion/build/law_temple_structure.json
Output:
  law_temple_structure_preview.png (copied to both artifact dir & solarion/build/law_temple_previews/)
"""
from pathlib import Path
import json
import math
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
DATA_PATH = ROOT / "build" / "law_temple_structure.json"
ART_OUT = Path(r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc\law_temple_previews")
BUILD_OUT = ROOT / "build" / "law_temple_previews"
ART_OUT.mkdir(parents=True, exist_ok=True)
BUILD_OUT.mkdir(parents=True, exist_ok=True)

PALETTE = {
    "chalk_stone": (222, 220, 212),
    "chalk_ashlar": (236, 234, 226),
    "chalk_pillar": (244, 242, 236),
    "temple_floor": (230, 228, 222),
    "gold_trim": (232, 190, 74),
    "carved_relief": (208, 198, 174),
    "tablet": (162, 226, 248),
    "sanctum_lantern": (255, 246, 178),
    "gate": (122, 206, 242),
    "warp_crystal": (110, 245, 255),
}

def load_font(sz):
    for p in [r"C:\Windows\Fonts\meiryo.ttc", r"C:\Windows\Fonts\msgothic.ttc", r"C:\Windows\Fonts\YuGothM.ttc"]:
        if Path(p).exists():
            return ImageFont.truetype(p, sz)
    return ImageFont.load_default()

def shade(col, f):
    return tuple(max(0, min(255, int(c * f))) for c in col)

def render_ortho(blocks, size, view):
    """Render orthographic overhead, front (south), side (east), or back (north) projection."""
    w, h = size
    im = Image.new("RGBA", (w, h), (18, 24, 38, 255))
    d = ImageDraw.Draw(im)
    # Soft celestial sky gradient
    for y in range(h):
        t = y / max(1, h - 1)
        bg = (int(22 + 24 * t), int(32 + 34 * t), int(56 + 44 * t), 255)
        d.line([(0, y), (w, y)], fill=bg)
    if view == "top":
        pts = [(x, z, y, mat) for x, y, z, mat in blocks]
        ux_min, ux_max = -40, 40
        uy_min, uy_max = -40, 40
        # Sort by elevation ascending so highest blocks draw on top
        pts.sort(key=lambda t: (t[2], t[3] != "sanctum_lantern"))
        scale = min((w - 24) / (ux_max - ux_min), (h - 24) / (uy_max - uy_min))
        for u, v, depth, mat in pts:
            col = PALETTE.get(mat, (220, 220, 220))
            f = 0.72 + max(0.0, min(0.45, (depth + 10) / 36.0))
            c = shade(col, f)
            px = w * 0.5 + u * scale
            py = h * 0.5 + v * scale
            r = max(1, scale * 0.56)
            d.rectangle([px - r, py - r, px + r, py + r], fill=c + (255,))
    else:
        if view == "front":   # looking north from south (+Z near)
            pts = [(x, -y, z, mat) for x, y, z, mat in blocks]
        elif view == "back":  # looking south from north (-Z near)
            pts = [(-x, -y, -z, mat) for x, y, z, mat in blocks]
        else:                 # side: looking west from east (+X near)
            pts = [(-z, -y, x, mat) for x, y, z, mat in blocks]
        pts.sort(key=lambda t: t[2])  # back-to-front
        scale = min((w - 24) / 80.0, (h - 24) / 38.0)
        for u, v, depth, mat in pts:
            col = PALETTE.get(mat, (220, 220, 220))
            f = 0.76 + max(0.0, min(0.32, (depth + 38) / 80.0))
            if mat in ("sanctum_lantern", "warp_crystal", "tablet"):
                f = 1.05
            c = shade(col, f)
            px = w * 0.5 + u * scale
            py = h * 0.56 + v * scale
            r = max(1.2, scale * 0.58)
            d.rectangle([px - r, py - r, px + r, py + r], fill=c + (255,))
    return im

def render_iso(blocks, center_xz, radius, size, yaw_deg=35, pitch_deg=26, scale_px=11.0):
    w, h = size
    im = Image.new("RGBA", (w, h), (22, 30, 48, 255))
    d = ImageDraw.Draw(im)
    for y in range(h):
        t = y / max(1, h - 1)
        d.line([(0, y), (w, y)], fill=(int(24 + 28 * t), int(34 + 38 * t), int(58 + 46 * t), 255))

    cx0, cz0 = center_xz
    sub = [(x - cx0, y, z - cz0, mat) for x, y, z, mat in blocks
           if abs(x - cx0) <= radius and abs(z - cz0) <= radius]
    yaw = math.radians(yaw_deg)
    pitch = math.radians(pitch_deg)
    cy_w, sy_w = math.cos(yaw), math.sin(yaw)
    cp_w, sp_w = math.cos(pitch), math.sin(pitch)

    # Painter sort by camera depth
    proj_list = []
    for x, y, z, mat in sub:
        rx = x * cy_w - z * sy_w
        rz = x * sy_w + z * cy_w
        ry = y * cp_w - rz * sp_w
        depth = y * sp_w + rz * cp_w
        proj_list.append((depth, rx, ry, mat))
    proj_list.sort(key=lambda t: t[0])

    s = scale_px
    hw = s * 0.56
    hh = s * 0.34
    vh = s * 0.52
    for _, rx, ry, mat in proj_list:
        col = PALETTE.get(mat, (220, 220, 220))
        top_c = shade(col, 1.08) if mat in ("sanctum_lantern", "warp_crystal") else shade(col, 1.04)
        l_c = shade(col, 0.84)
        r_c = shade(col, 0.68)
        px = w * 0.5 + rx * s
        py = h * 0.58 - ry * s
        # Simple 3-face isometric voxel prism
        d.polygon([(px, py - vh), (px + hw, py - vh + hh), (px, py - vh + hh * 2), (px - hw, py - vh + hh)], fill=top_c + (255,))
        d.polygon([(px - hw, py - vh + hh), (px, py - vh + hh * 2), (px, py + hh * 2), (px - hw, py + hh)], fill=l_c + (255,))
        d.polygon([(px + hw, py - vh + hh), (px, py - vh + hh * 2), (px, py + hh * 2), (px + hw, py + hh)], fill=r_c + (255,))
    return im

def main():
    raw = json.loads(DATA_PATH.read_text(encoding="utf-8"))
    blocks = raw["blocks"]
    s = raw["spacing"]
    canvas = Image.new("RGBA", (1800, 980), (14, 18, 28, 255))
    cd = ImageDraw.Draw(canvas)
    f_title = load_font(26)
    f_label = load_font(18)

    cd.text((32, 18), f"法の神殿 構造プレビュー（実TempleLayout出力 / {raw['blockCount']}ブロック / 範囲±{raw['extent']}）",
            font=f_title, fill=(255, 240, 190, 255))

    panels = [
        (render_ortho(blocks, (420, 420), "top"), (30, 72), "俯瞰 (Overhead / North↑)"),
        (render_ortho(blocks, (420, 200), "front"), (470, 72), "正面 (South → North)"),
        (render_ortho(blocks, (420, 200), "back"), (470, 292), "背面 (North → South)"),
        (render_ortho(blocks, (420, 200), "side"), (910, 72), "側面 (East → West)"),
        (render_iso(blocks, (0, 0), 14, (420, 260), 32, 24, 6.4), (910, 292), "中心神殿 (Central Sanctum)"),
        (render_iso(blocks, (0, s), 9, (340, 280), 28, 26, 9.6), (30, 560), "入口の島 (Entry & Warp)"),
        (render_iso(blocks, (-s, 0), 10, (340, 280), 38, 25, 9.4), (390, 560), "西：審判の島 (Combat)"),
        (render_iso(blocks, (0, -s), 10, (340, 280), 32, 28, 8.8), (750, 560), "北：浄化の島 (Mechanism)"),
        (render_iso(blocks, (s, 0), 10, (340, 280), -35, 25, 9.4), (1110, 560), "東：守護の島 (Guardian)"),
        (render_iso(blocks, (0, 0), 38, (400, 420), 35, 30, 4.1), (1360, 72), "全体斜め俯瞰 (Full Isometric)"),
    ]
    for img, (px, py), label in panels:
        canvas.paste(img, (px, py))
        cd.rectangle([px, py, px + img.width, py + img.height], outline=(204, 174, 92, 220), width=2)
        cd.rectangle([px + 6, py + 6, px + min(img.width - 6, len(label) * 18 + 20), py + 34], fill=(10, 14, 24, 200))
        cd.text((px + 12, py + 9), label, font=f_label, fill=(255, 244, 204, 255))

    # Color legend strip
    ly = 890
    cd.text((32, ly - 32), "建材凡例 (LawTemple Materials)", font=f_label, fill=(255, 232, 168, 255))
    lx = 32
    for key, col in PALETTE.items():
        cd.rectangle([lx, ly, lx + 28, ly + 28], fill=col + (255,), outline=(255, 255, 255, 160))
        cd.text((lx + 34, ly + 4), key, font=f_label, fill=(230, 234, 242, 255))
        lx += 210
        if lx > 1580:
            lx = 32
            ly += 42

    out_name = "law_temple_structure_preview.png"
    canvas.save(ART_OUT / out_name)
    canvas.save(BUILD_OUT / out_name)
    print("Saved", ART_OUT / out_name)

if __name__ == "__main__":
    main()
