#!/usr/bin/env python3
"""1) Add bespoke original 7-layer sparse slow-rotating ultra-thin `nova_vega_grand_sigil`
      (blue / navy / white) to assets/solarion/vfx/sigils.json.
   2) Generate evolved 2D animated `nova_vega_breaker` (32x384, 12 frames interpolated) + .mcmeta + model.
   3) Render & save 2 preview PNGs to both solarion/build/ and artifact dir.
"""
from __future__ import annotations

import json
import math
from pathlib import Path
from typing import Any

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/solarion"
SIGILS_PATH = ASSETS / "vfx/sigils.json"
TEX_ITEM = ASSETS / "textures/item"
MOD_ITEM = ASSETS / "models/item"

BUILD_ROOT = ROOT / "build"
ART_ROOT = Path(r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc")
for d in (BUILD_ROOT / "vfx_previews", BUILD_ROOT / "astral_cavern_previews",
          ART_ROOT / "vfx_previews", ART_ROOT / "astral_cavern_previews"):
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


# Brand-new 7-layer sparse, slow-rotating, razor-thin cosmic blue/navy/white grand sigil!
def sat_rings(radius: float, count: int, small_r: float, at: float, width: float) -> list[dict[str, Any]]:
    out = []
    for i in range(count):
        ang = i * math.tau / count
        out.append({
            "type": "ring",
            "at": round(at + i * 0.012, 3),
            "span": 0.28,
            "radius": small_r,
            "x": round(math.sin(ang) * radius, 3),
            "y": round(math.cos(ang) * radius, 3),
            "width": width,
            "tilt": 4,
            "spin": -10,
            "idleSpin": -0.16,
            "axis": [0, 0, 1],
            "alpha": 0.92,
        })
    return out


NOVA_VEGA_GRAND_SIGIL: dict[str, Any] = {
    "scale": 42.0,
    "viewOffset": 0.0,
    "depth": 0.36,
    "assemble": 220.0,
    "fade": 48.0,
    "pulse": 12.0,
    "recoil": 0.01,
    "outline": 1.9,
    "shadow": "000000",
    "palette": ["F6FCFF", "183E9C", "42AEFF", "D6F2FF", "1F52C8", "6AD2FF", "FFFFFF"],
    "planes": [
        {
            "z": 0.66,
            "parts": [
                {"type": "ring", "at": 0.0, "span": 0.26, "radius": 1.00, "width": 0.0009, "tilt": 4, "spin": 6, "idleSpin": 0.12, "axis": [0, 0, 1], "alpha": 0.96},
                {"type": "ticks", "at": 0.08, "span": 0.24, "radius": 0.97, "count": 12, "width": 0.0008, "tilt": 4, "spin": 6, "idleSpin": 0.12, "axis": [0, 0, 1], "alpha": 0.90},
            ],
        },
        {
            "z": 0.44,
            "parts": [
                {"type": "polygon", "at": 0.10, "span": 0.28, "radius": 0.92, "count": 7, "width": 0.0009, "tilt": -5, "spin": -7, "idleSpin": -0.14, "axis": [0, 0, 1], "alpha": 0.92},
                {"type": "diamonds", "at": 0.18, "span": 0.24, "radius": 0.96, "count": 7, "width": 0.0008, "tilt": -5, "spin": -7, "idleSpin": -0.14, "axis": [0, 0, 1], "alpha": 0.94},
            ],
        },
        {
            "z": 0.22,
            "parts": [
                {"type": "runes", "at": 0.20, "span": 0.28, "radius": 0.84, "count": 14, "width": 0.0008, "size": 0.068, "tilt": 3, "spin": 5, "idleSpin": 0.11, "axis": [0, 0, 1], "alpha": 0.90},
                {"type": "ring", "at": 0.26, "span": 0.24, "radius": 0.80, "width": 0.0007, "tilt": 3, "spin": 5, "idleSpin": 0.11, "axis": [0, 0, 1], "alpha": 0.88},
            ],
        },
        {
            "z": 0.0,
            "parts": [
                {"type": "star", "at": 0.30, "span": 0.28, "radius": 0.76, "count": 7, "skip": 3, "width": 0.0010, "tilt": -4, "spin": -6, "idleSpin": -0.09, "axis": [0, 0, 1], "alpha": 0.96},
                {"type": "rays", "at": 0.36, "span": 0.26, "radius": 0.76, "count": 4, "phase": 0, "width": 0.0008, "tilt": -4, "spin": -6, "idleSpin": -0.09, "axis": [0, 0, 1], "alpha": 0.88},
            ],
        },
        {
            "z": -0.22,
            "parts": [
                {"type": "polygon", "at": 0.42, "span": 0.26, "radius": 0.62, "count": 5, "phase": 0, "width": 0.0009, "tilt": 5, "spin": 8, "idleSpin": 0.15, "axis": [0, 0, 1], "alpha": 0.92},
                {"type": "polygon", "at": 0.48, "span": 0.26, "radius": 0.62, "count": 5, "phase": 36, "width": 0.0008, "tilt": 5, "spin": 8, "idleSpin": 0.15, "axis": [0, 0, 1], "alpha": 0.90},
            ],
        },
        {
            "z": -0.44,
            "parts": [
                {"type": "ring", "at": 0.54, "span": 0.26, "radius": 0.48, "width": 0.0009, "tilt": -4, "spin": -9, "idleSpin": -0.16, "axis": [0, 0, 1], "alpha": 0.94},
                *sat_rings(0.48, 6, 0.055, 0.56, 0.0007),
            ],
        },
        {
            "z": -0.66,
            "parts": [
                {"type": "polygon", "at": 0.66, "span": 0.26, "radius": 0.34, "count": 4, "phase": 45, "width": 0.0010, "tilt": 4, "spin": 10, "idleSpin": 0.18, "axis": [0, 0, 1], "alpha": 0.96},
                {"type": "ring", "at": 0.70, "span": 0.24, "radius": 0.34, "width": 0.0008, "tilt": 4, "spin": 10, "idleSpin": 0.18, "axis": [0, 0, 1], "alpha": 0.94},
            ],
        },
    ],
}


def update_sigils_json() -> None:
    data = json.loads(SIGILS_PATH.read_text(encoding="utf-8"))
    data["styles"]["nova_vega_grand_sigil"] = NOVA_VEGA_GRAND_SIGIL
    SIGILS_PATH.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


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
                a_val = max(a_val, (t ** 0.72) * 250)
                col = lerp_rgb(ray_rgb, core_rgb, t)
            if dy < 0.72 and dx <= arm:
                t = 1.0 - dx / max(0.5, arm)
                a_val = max(a_val, (t ** 0.72) * 250)
                col = lerp_rgb(ray_rgb, core_rgb, t)
            if diag_arm > 0.5 and abs(dx - dy) < 0.85:
                rd = math.hypot(dx, dy)
                if rd <= diag_arm:
                    t = 1.0 - rd / diag_arm
                    a_val = max(a_val, (t ** 0.82) * 215)
                    col = lerp_rgb(ray_rgb, core_rgb, t * 0.75)
            dist = math.hypot(dx, dy)
            if dist <= 5.0:
                ht = 1.0 - dist / 5.0
                a_val = max(a_val, ht * 185)
                col = lerp_rgb(col, core_rgb, ht)
            if a_val > 8:
                px[x, y] = rgba(col, a_val * alpha_scale)
    img.alpha_composite(ov)


def make_nova_vega_breaker() -> list[Image.Image]:
    """Supreme evolved maul infused with Pseudo-Black Hole: ominous barbed void-obsidian shaft + claw cradle + blazing Vega star + accretion ring."""
    frames: list[Image.Image] = []
    n = 12
    for fi in range(n):
        ph = fi * math.tau / n
        pulse = 0.5 + 0.5 * math.sin(ph)
        fr = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        d = ImageDraw.Draw(fr)

        # Ominous barbed obsidian-void shaft matching Base Vega's silhouette (evolved w/ violet-gold seams!)
        d.line((2, 29, 17, 14), fill=rgba((10, 6, 22)), width=4)
        d.line((3, 28, 16, 15), fill=rgba((48, 28, 86)), width=2)
        d.line((4, 27, 15, 16), fill=rgba((198, 158, 255)), width=1)
        # Sharp obsidian thorns / barbs jutting down the shaft!
        for bx, by in ((6, 25), (9, 22), (12, 19)):
            d.polygon([(bx - 2, by - 3), (bx + 1, by - 1), (bx - 1, by + 1)], fill=rgba((18, 12, 36)), outline=rgba((168, 124, 255)))
            d.polygon([(bx + 3, by + 2), (bx + 1, by - 1), (bx - 1, by + 1)], fill=rgba((18, 12, 36)), outline=rgba((168, 124, 255)))
        # Gilded black-hole pommel spike
        d.polygon([(1, 30), (2, 26), (5, 29)], fill=rgba((255, 218, 108)))

        # Wide crescent claw-hammer cradle & gilded singularity collar gripping the star
        d.polygon([(9, 10), (14, 9), (16, 14), (13, 17), (10, 14)], fill=rgba((24, 18, 48)))
        d.polygon([(14, 17), (19, 16), (22, 22), (18, 23), (15, 19)], fill=rgba((24, 18, 48)))
        d.line((9, 10, 13, 6), fill=rgba((255, 226, 124)), width=2)
        d.line((21, 22, 25, 18), fill=rgba((255, 226, 124)), width=2)
        d.polygon([(12, 13), (16, 17), (18, 15), (14, 11)], fill=rgba((255, 218, 104)))

        # Swept diagonal black-hole accretion ring around the blazing star head (NOT a round magnifying glass rim!)
        d.line((10, 20, 30, 1), fill=rgba((255, 228, 132), 185), width=2)
        d.arc((12, 2, 30, 18), 160 + fi * 12, 340 + fi * 12, fill=rgba((172, 232, 255), int(155 + 60 * pulse)), width=1)
        d.arc((13, 3, 29, 17), 340 + fi * 12, 520 + fi * 12, fill=rgba((255, 238, 164), 210), width=1)

        # Blazing sapphire-white Vega stellar core
        d.ellipse((15, 4, 27, 16), fill=rgba((24, 72, 198)))
        d.ellipse((16, 5, 26, 15), fill=rgba((62, 168, 255)))
        d.ellipse((18, 7, 24, 13), fill=rgba((198, 240, 255)))
        d.ellipse((19, 8, 23, 12), fill=rgba((255, 255, 255)))

        # Violent inward-pulled light sparks spiraling into the star
        for k in (0.0, math.pi * 0.66, math.pi * 1.33):
            dist = 9.2 - ((fi / n + k / math.tau) % 1.0) * 4.2
            ox = 21 + math.cos(ph * 2 + k) * dist
            oy = 10 + math.sin(ph * 2 + k) * dist
            d.point((clamp(ox, 0, 31), clamp(oy, 0, 31)), fill=rgba((244, 252, 255), 240))

        add_star_flare(fr, 21.0, 10.0, arm=8.0 + pulse * 2.2,
                       core_rgb=(255, 255, 255), ray_rgb=(104, 206, 255),
                       diag_arm=5.0 + pulse * 1.6, alpha_scale=0.96)
        frames.append(fr)

    sheet = Image.new("RGBA", (32, 32 * len(frames)), (0, 0, 0, 0))
    for i, fr in enumerate(frames):
        sheet.paste(fr, (0, i * 32))
    sheet.save(TEX_ITEM / "nova_vega_breaker.png")
    (TEX_ITEM / "nova_vega_breaker.png.mcmeta").write_text(
        json.dumps({"animation": {"frametime": 2, "interpolate": True}}, indent=2) + "\n",
        encoding="utf-8",
    )
    (MOD_ITEM / "nova_vega_breaker.json").write_text(
        json.dumps({"parent": "minecraft:item/handheld", "textures": {"layer0": "solarion:item/nova_vega_breaker"}}, indent=2) + "\n",
        encoding="utf-8",
    )
    return frames


def draw_sigil_layers(canvas: Image.Image, box: tuple[int, int, int, int],
                      style: dict[str, Any], only_layer: int | None, title: str, subtitle: str) -> None:
    d = ImageDraw.Draw(canvas, "RGBA")
    x0, y0, x1, y1 = box
    d.rectangle(box, fill=(11, 14, 24, 255), outline=(66, 92, 146, 255))
    fs, fx = load_font(12), load_font(10)
    d.text((x0 + 8, y0 + 6), title, fill=(224, 238, 255), font=fs)
    if subtitle:
        d.text((x0 + 8, y0 + 22), subtitle, fill=(148, 184, 232), font=fx)
    cx = (x0 + x1) * 0.5
    cy = y0 + (40 if subtitle else 26) + (y1 - y0 - (46 if subtitle else 32)) * 0.5
    R = min(x1 - x0, y1 - y0 - (48 if subtitle else 34)) * 0.44
    pal = [tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) for h in style["palette"]]

    def stroke(p1, p2, col, w_px=1):
        d.line([p1, p2], fill=col + (90,), width=max(2, w_px + 1))
        d.line([p1, p2], fill=col + (235,), width=w_px)

    layers = enumerate(style["planes"]) if only_layer is None else [(only_layer, style["planes"][only_layer])]
    for li, plane in layers:
        col = pal[li % len(pal)]
        for part in plane["parts"]:
            pt = part["type"]
            rad = part.get("radius", 1.0) * R
            px0 = cx + part.get("x", 0.0) * R
            py0 = cy + part.get("y", 0.0) * R
            ph = math.radians(part.get("phase", 0.0))
            if pt == "ring":
                segs = 48
                for i in range(segs):
                    a0 = i * math.tau / segs
                    a1 = (i + 1) * math.tau / segs
                    stroke((px0 + math.sin(a0) * rad, py0 - math.cos(a0) * rad),
                           (px0 + math.sin(a1) * rad, py0 - math.cos(a1) * rad), col)
            elif pt in ("polygon", "star"):
                cnt = part.get("count", 6)
                skip = part.get("skip", 1)
                for i in range(cnt):
                    a0 = ph + i * skip * math.tau / cnt
                    a1 = ph + (i + 1) * skip * math.tau / cnt
                    stroke((px0 + math.sin(a0) * rad, py0 - math.cos(a0) * rad),
                           (px0 + math.sin(a1) * rad, py0 - math.cos(a1) * rad), col)
            elif pt == "rays":
                cnt = part.get("count", 4)
                for i in range(cnt):
                    a = ph + i * math.tau / cnt
                    stroke((px0 + math.sin(a) * R * 0.05, py0 - math.cos(a) * R * 0.05),
                           (px0 + math.sin(a) * rad, py0 - math.cos(a) * rad), col)
            elif pt == "ticks":
                cnt = part.get("count", 12)
                for i in range(cnt):
                    a = ph + i * math.tau / cnt
                    stroke((px0 + math.sin(a) * rad, py0 - math.cos(a) * rad),
                           (px0 + math.sin(a) * (rad + R * 0.05), py0 - math.cos(a) * (rad + R * 0.05)), col)
            elif pt == "diamonds":
                cnt = part.get("count", 7)
                for i in range(cnt):
                    a = ph + i * math.tau / cnt
                    p_in = (px0 + math.sin(a) * (rad - R * 0.06), py0 - math.cos(a) * (rad - R * 0.06))
                    p_out = (px0 + math.sin(a) * (rad + R * 0.08), py0 - math.cos(a) * (rad + R * 0.08))
                    dx, dy = math.cos(a) * R * 0.036, math.sin(a) * R * 0.036
                    p_l = (px0 + math.sin(a) * rad - dx, py0 - math.cos(a) * rad - dy)
                    p_r = (px0 + math.sin(a) * rad + dx, py0 - math.cos(a) * rad + dy)
                    for q0, q1 in ((p_in, p_l), (p_l, p_out), (p_out, p_r), (p_r, p_in)):
                        stroke(q0, q1, col)
            elif pt == "runes":
                cnt = part.get("count", 14)
                for i in range(cnt):
                    a = ph + i * math.tau / cnt
                    rx, ry = px0 + math.sin(a) * rad, py0 - math.cos(a) * rad
                    d.rectangle((rx - 2, ry - 3, rx + 2, ry + 3), outline=col + (220,))


def make_previews(frames: list[Image.Image]) -> None:
    # 1. Sigil preview: Composite + 7 individual sparse layers
    W, H = 1280, 620
    sc = Image.new("RGBA", (W, H), (9, 12, 22, 255))
    d = ImageDraw.Draw(sc)
    d.text((20, 12), "NEW Original 7-Layer Nova Vega Grand Sigil (scale=42B, slow spin, ultra-thin blue/navy/white)",
           fill=(220, 238, 255), font=load_font(19))
    draw_sigil_layers(sc, (20, 52, 540, 598), NOVA_VEGA_GRAND_SIGIL, None,
                      "Composite Overhead (7 Sparse Layers)", "worldW = 0.029–0.042B  outline = 1.9  |idleSpin| = 0.09–0.18")
    names = [
        ("L1 (+0.66)", "Ring + 12 Ticks (+0.12)"),
        ("L2 (+0.44)", "Heptagon + Diamonds (-0.14)"),
        ("L3 (+0.22)", "14 Runes + Ring (+0.11)"),
        ("L4 (0.00)",  "7-Star + 4 Rays (-0.09)"),
        ("L5 (-0.22)", "Twin Pentagons (+0.15)"),
        ("L6 (-0.44)", "Ring + 6 Satellites (-0.16)"),
        ("L7 (-0.66)", "Diamond + Ring (+0.18)"),
    ]
    for i, (t1, t2) in enumerate(names):
        col = i % 3
        row = i // 3
        bx = 562 + col * 236
        by = 52 + row * 184
        draw_sigil_layers(sc, (bx, by, bx + 224, by + 174), NOVA_VEGA_GRAND_SIGIL, i, t1, t2)
    # Legend box in slot 8
    d.rectangle((1034, 420, 1258, 594), fill=(18, 24, 40), outline=(82, 126, 206))
    d.text((1048, 434), "Design Highlights:", fill=(250, 236, 174), font=load_font(13))
    for k, ln in enumerate([
        "• 7 distinct depth layers",
        "• Only 2–3 motifs per layer",
        "• Slow solemn rotation",
        "• Alternating spin polarity",
        "• Blue / Navy / White only",
        "• Original (not copied)",
    ]):
        d.text((1048, 462 + k * 20), ln, fill=(214, 230, 250), font=load_font(11))

    for dst in (BUILD_ROOT / "vfx_previews/nova_vega_sigil_preview.png",
                ART_ROOT / "vfx_previews/nova_vega_sigil_preview.png"):
        sc.save(dst)

    # 2. Weapon evolution & 3x scale comparison preview
    wc = Image.new("RGBA", (1220, 560), (14, 17, 28, 255))
    dw = ImageDraw.Draw(wc)
    dw.text((22, 14), "Nova Vega Breaker (新星・ベガの星槌) — Pseudo-Black Hole + Vega Breaker (3× Scale!)",
            fill=(172, 224, 255), font=load_font(20))

    base_im = Image.open(TEX_ITEM / "vega_breaker.png").convert("RGBA").crop((0, 0, 32, 32)).resize((120, 120), Image.NEAREST)
    dw.rectangle((30, 68, 166, 204), fill=(36, 40, 56), outline=(104, 114, 142))
    wc.paste(base_im, (38, 76), base_im)
    dw.text((62, 212), "Base Vega", fill=(182, 198, 224), font=load_font(12))
    dw.text((186, 118), "→", fill=(104, 206, 255), font=load_font(28))

    for idx, fi in enumerate((0, 3, 6, 9)):
        fx0 = 236 + idx * 148
        big = frames[fi].resize((124, 124), Image.NEAREST)
        dw.rectangle((fx0, 66, fx0 + 136, 202), fill=(26, 32, 52), outline=(86, 186, 255) if idx == 0 else (72, 92, 134))
        wc.paste(big, (fx0 + 6, 72), big)
        dw.text((fx0 + 56, 210), f"f{fi}", fill=(214, 232, 255), font=load_font(12))

    # Inventory scale
    inv_b = base_im.resize((32, 32), Image.NEAREST)
    inv_n = frames[3].resize((32, 32), Image.NEAREST)
    dw.rectangle((860, 82, 912, 134), fill=(68, 72, 84), outline=(146, 152, 168))
    wc.paste(inv_b, (870, 92), inv_b)
    dw.rectangle((932, 82, 984, 134), fill=(68, 72, 84), outline=(104, 206, 255))
    wc.paste(inv_n, (942, 92), inv_n)
    dw.text((854, 144), "Inventory Scale (Base / Nova)", fill=(196, 214, 240), font=load_font(12))

    # Bottom 3x scale visual ruler comparing Base Vega vs Nova Vega sphere & blast radius!
    dw.rectangle((22, 256, 1198, 536), fill=(18, 22, 36), outline=(72, 114, 186), width=2)
    dw.text((38, 270), "3× Scale Comparison (Star Diameter & Crater Blast Radius)", fill=(246, 228, 162), font=load_font(15))
    # Base Vega circle (r=3.6 star, r=7.5 blast)
    px_per_b = 4.2
    bcx, bcy = 240, 412
    dw.ellipse((bcx - 7.5 * px_per_b, bcy - 7.5 * px_per_b, bcx + 7.5 * px_per_b, bcy + 7.5 * px_per_b),
               outline=(104, 178, 255), fill=(32, 58, 112, 100), width=2)
    dw.ellipse((bcx - 3.6 * px_per_b, bcy - 3.6 * px_per_b, bcx + 3.6 * px_per_b, bcy + 3.6 * px_per_b),
               fill=(178, 232, 255), outline=(255, 255, 255), width=2)
    dw.text((120, 488), "Base Vega: Star Ø7.2B / Blast r=7.5B (ATK 95)", fill=(192, 216, 246), font=load_font(12))

    # Nova Vega circle (r=10.8 star, r=21.0 blast!) — EXACT 3x diameter!
    ncx, ncy = 670, 412
    dw.ellipse((ncx - 21.0 * px_per_b, ncy - 21.0 * px_per_b, ncx + 21.0 * px_per_b, ncy + 21.0 * px_per_b),
               outline=(148, 228, 255), fill=(26, 62, 148, 120), width=3)
    dw.ellipse((ncx - 10.8 * px_per_b, ncy - 10.8 * px_per_b, ncx + 10.8 * px_per_b, ncy + 10.8 * px_per_b),
               fill=(134, 218, 255), outline=(255, 255, 255), width=3)
    dw.ellipse((ncx - 6.0 * px_per_b, ncy - 6.0 * px_per_b, ncx + 6.0 * px_per_b, ncy + 6.0 * px_per_b),
               fill=(255, 255, 255))
    dw.text((505, 506), "Nova Vega (3×): Star Ø21.6B / Blast r=21–28B (ATK 280)", fill=(224, 244, 255), font=load_font(12))

    # Specs box on right
    for k, ln in enumerate([
        "■ Recipe (Shapeless):",
        "  Pseudo-Black Hole ×1 + Vega Breaker ×1",
        "■ Charge (11s / 220t):",
        "  Fierce gravitational light-suction",
        "  streams pulling particles inward!",
        "■ Descent (4.5s / 90t):",
        "  Eerie silent ominous descent",
        "■ Impact:",
        "  3× blinding supernova + pillar +",
        "  lag-free progressive shell carving",
        "■ Dedicated Stable Audio 3 SFX:",
        "  sigil / charge / descent / impact",
    ]):
        dw.text((846, 296 + k * 19), ln, fill=(214, 232, 250), font=load_font(12))

    for dst in (BUILD_ROOT / "astral_cavern_previews/nova_vega_breaker_preview.png",
                ART_ROOT / "astral_cavern_previews/nova_vega_breaker_preview.png"):
        wc.save(dst)


def main() -> None:
    print("Adding original 7-layer nova_vega_grand_sigil to sigils.json...")
    update_sigils_json()
    print("Generating evolved 2D animated nova_vega_breaker...")
    frames = make_nova_vega_breaker()
    print("Rendering previews...")
    make_previews(frames)
    print("DONE!")


if __name__ == "__main__":
    main()
