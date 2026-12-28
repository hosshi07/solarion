#!/usr/bin/env python3
"""1) Thin ONLY line widths (`width` & `outline`) on large magic circles in sigils.json
      to match Judgment Bell's delicate `law_prayer_sigil` / `law_judgment_pillar` stroke weight.
   2) Add sharp white X-mark `nova_sirius_sigil` (2s charge = 40 ticks).
   3) Generate evolved 2D animated 32x384 textures + .mcmeta + handheld models for:
        - nova_sirius_lance  (新星・シリウスの星槍)
        - nova_altair_cleaver (新星・アルタイルカッター)
   4) Generate & save 2 preview PNGs to both solarion/build/ and artifact dir.
"""
from __future__ import annotations

import copy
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


# =============================================================================
# PART 1: UPDATE sigils.json (THIN LARGE CIRCLES ONLY + ADD nova_sirius_sigil)
# =============================================================================

THIN_RULES: dict[str, tuple[float, float]] = {
    "apocalypse_sky_sigil":        (0.16, 1.9),
    "vega_grand_sigil":            (0.16, 1.9),
    "red_crystal_domain":          (0.20, 1.9),
    "furnace_heart_core":          (0.32, 1.95),
    "shrine_tail_sweep_sigil":     (0.32, 1.95),
    "tzitzimitl_summon_sigil":     (0.44, 1.95),
    "queens_coffin_summon_circle": (0.44, 1.95),
    "shrine_illusion_sigil":       (0.44, 1.95),
    "shrine_seal_break_sigil":     (0.44, 1.95),
    "demon_grimoire_sigil":        (0.50, 1.95),
    "abyssal_demon_summon_circle": (0.55, 1.95),
    "forge_guardian_beast":        (0.55, 1.95),
    "forge_guardian_smith":        (0.55, 1.95),
    "guapal_summon_circle":        (0.55, 1.95),
    "agra_summon_circle":          (0.55, 1.95),
    "satarat_summon_circle":       (0.55, 1.95),
}

NOVA_SIRIUS_SIGIL: dict[str, Any] = {
    "scale": 2.3,
    "viewOffset": 0.0,
    "depth": 0.24,
    "assemble": 40.0,
    "fade": 10.0,
    "pulse": 4.0,
    "recoil": 0.03,
    "outline": 1.9,
    "shadow": "000000",
    "palette": ["FFFFFF", "E4F6FF", "A2E4FF"],
    "planes": [
        {
            "z": 0.22,
            "parts": [
                {"type": "ring", "at": 0.0, "span": 0.35, "radius": 1.00, "width": 0.0085, "tilt": 12, "spin": 18, "idleSpin": 0.42, "axis": [0, 0, 1], "alpha": 1.0},
                {"type": "ring", "at": 0.06, "span": 0.35, "radius": 0.93, "width": 0.0055, "tilt": 12, "spin": -16, "idleSpin": -0.34, "axis": [0, 0, 1], "alpha": 0.90},
                {"type": "ticks", "at": 0.12, "span": 0.38, "radius": 0.94, "count": 32, "width": 0.006, "tilt": 12, "spin": 18, "idleSpin": 0.42, "axis": [0, 0, 1], "alpha": 0.95},
                {"type": "diamonds", "at": 0.18, "span": 0.36, "radius": 1.00, "count": 4, "phase": 45, "width": 0.008, "tilt": 12, "spin": 18, "idleSpin": 0.42, "axis": [0, 0, 1], "alpha": 1.0},
            ],
        },
        {
            "z": 0.0,
            "parts": [
                # Crisp pure-white X-mark (中心に罰点) crossing the entire circle!
                {"type": "rays", "at": 0.08, "span": 0.34, "radius": 0.90, "count": 4, "phase": 45, "width": 0.0095, "tilt": 0, "spin": 0, "idleSpin": 0.0, "axis": [0, 0, 1], "alpha": 1.0},
                {"type": "star", "at": 0.16, "span": 0.40, "radius": 0.88, "count": 8, "skip": 3, "width": 0.0075, "tilt": -10, "spin": 24, "idleSpin": 0.55, "axis": [0, 0, 1], "alpha": 0.96},
                {"type": "polygon", "at": 0.24, "span": 0.38, "radius": 0.72, "count": 4, "phase": 0, "width": 0.007, "tilt": 10, "spin": 20, "idleSpin": 0.48, "axis": [0, 0, 1], "alpha": 0.95},
                {"type": "polygon", "at": 0.28, "span": 0.38, "radius": 0.72, "count": 4, "phase": 45, "width": 0.007, "tilt": -10, "spin": -20, "idleSpin": -0.48, "axis": [0, 0, 1], "alpha": 0.95},
            ],
        },
        {
            "z": -0.22,
            "parts": [
                {"type": "ring", "at": 0.32, "span": 0.36, "radius": 0.34, "width": 0.0075, "tilt": 8, "spin": -30, "idleSpin": -0.78, "axis": [0, 0, 1], "alpha": 0.98},
                {"type": "polygon", "at": 0.36, "span": 0.36, "radius": 0.34, "count": 4, "phase": 45, "width": 0.007, "tilt": 8, "spin": 32, "idleSpin": 0.85, "axis": [0, 0, 1], "alpha": 0.98},
                {"type": "point", "at": 0.0, "span": 0.16, "radius": 0.09, "width": 0.011, "idleSpin": 0.65, "axis": [0, 0, 1], "alpha": 1.0},
            ],
        },
    ],
}


def update_sigils_json() -> tuple[dict[str, Any], dict[str, Any]]:
    data = json.loads(SIGILS_PATH.read_text(encoding="utf-8"))
    styles = data["styles"]
    before_snap: dict[str, Any] = {}
    after_snap: dict[str, Any] = {}

    # Preserve original snapshot before thinning (idempotent if re-run via width guard)
    for name, (mult, new_outline) in THIN_RULES.items():
        if name not in styles:
            continue
        st = styles[name]
        before_snap[name] = copy.deepcopy(st)
        # Only thin if not already thinned in a previous run
        already_thin = st.get("outline", 3.0) <= new_outline + 0.001
        if not already_thin:
            st["outline"] = new_outline
            for plane in st["planes"]:
                for part in plane["parts"]:
                    if "width" in part:
                        part["width"] = round(max(0.0014, part["width"] * mult), 4)
        after_snap[name] = copy.deepcopy(st)

    styles["nova_sirius_sigil"] = NOVA_SIRIUS_SIGIL
    after_snap["nova_sirius_sigil"] = copy.deepcopy(NOVA_SIRIUS_SIGIL)
    after_snap["law_prayer_sigil"] = copy.deepcopy(styles["law_prayer_sigil"])
    SIGILS_PATH.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    return before_snap, after_snap


# =============================================================================
# PART 2: EVOLVED 2D ANIMATED WEAPON ART (32x384, 12 frames interpolated)
# =============================================================================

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
                    a_val = max(a_val, (t ** 0.82) * 210)
                    col = lerp_rgb(ray_rgb, core_rgb, t * 0.75)
            dist = math.hypot(dx, dy)
            if dist <= 4.0:
                ht = 1.0 - dist / 4.0
                a_val = max(a_val, ht * 175)
                col = lerp_rgb(col, core_rgb, ht)
            if a_val > 8:
                px[x, y] = rgba(col, a_val * alpha_scale)
    img.alpha_composite(ov)


def save_anim_item(name: str, frames: list[Image.Image], parent: str = "minecraft:item/handheld") -> None:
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


def make_nova_sirius_lance() -> list[Image.Image]:
    """Evolved pure-white / ice-sapphire astral nova lance with double-crescent wings & 8-pt flare."""
    frames: list[Image.Image] = []
    n = 12
    for fi in range(n):
        ph = fi * math.tau / n
        pulse = 0.5 + 0.5 * math.sin(ph)
        fr = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        d = ImageDraw.Draw(fr)
        # Ornate silver-ivory & midnight sapphire shaft
        d.line((3, 28, 19, 12), fill=rgba((24, 42, 92)), width=4)
        d.line((4, 27, 19, 12), fill=rgba((172, 214, 248)), width=2)
        d.line((5, 26, 17, 14), fill=rgba((244, 250, 255)), width=1)
        # Gold-white pommel star finial
        d.polygon([(2, 29), (5, 26), (6, 29), (3, 30)], fill=rgba((230, 244, 255)))
        d.point((3, 28), fill=rgba((255, 255, 255)))
        # Double-crescent winged astral crossguard
        d.polygon([(11, 13), (15, 11), (19, 16), (17, 20), (13, 17)], fill=rgba((62, 134, 224)))
        d.polygon([(8, 10), (13, 11), (17, 16), (15, 18)], fill=rgba((214, 242, 255)))
        d.polygon([(14, 15), (16, 19), (21, 23), (19, 18)], fill=rgba((214, 242, 255)))
        d.line((9, 11, 14, 16), fill=rgba((255, 255, 255)), width=1)
        d.line((15, 16, 20, 21), fill=rgba((255, 255, 255)), width=1)
        # Elongated razor-sharp pure-white/sapphire nova lance blade
        d.polygon([(15, 15), (29, 2), (17, 12)], fill=rgba((104, 186, 255)))
        d.polygon([(16, 16), (29, 2), (19, 14)], fill=rgba((172, 228, 255)))
        d.line((16, 15, 29, 2), fill=rgba((255, 255, 255)), width=2)
        d.line((17, 14, 28, 3), fill=rgba((255, 255, 255)), width=1)
        # Subtle white ring halo accent behind guard
        d.arc((11, 9, 23, 21), 0, 360, fill=rgba((186, 232, 255), int(115 + 75 * pulse)), width=1)
        # Twin orbiting starlight sparks
        for k in (0.0, math.pi):
            ox = 21 + math.cos(ph + k) * 6.2
            oy = 11 + math.sin(ph + k) * 6.2
            d.ellipse((ox - 1, oy - 1, ox + 1, oy + 1), fill=rgba((230, 248, 255), 240))
            fr.putpixel((clamp(ox, 0, 31), clamp(oy, 0, 31)), rgba((255, 255, 255)))
        # Crisp bright white 8-point Sirius diffraction flare near tip & core
        add_star_flare(fr, 24.5, 6.5, arm=6.5 + pulse * 2.2,
                       core_rgb=(255, 255, 255), ray_rgb=(156, 224, 255),
                       diag_arm=3.8 + pulse * 1.6, alpha_scale=0.95)
        add_star_flare(fr, 16.0, 15.0, arm=3.5 + pulse * 1.0,
                       core_rgb=(255, 255, 255), ray_rgb=(112, 198, 255),
                       diag_arm=2.0, alpha_scale=0.80)
        frames.append(fr)
    save_anim_item("nova_sirius_lance", frames)
    return frames


def make_nova_altair_cleaver() -> list[Image.Image]:
    """Evolved wide double-edged celestial-gold & ivory-white nova cleaver with orbiting sparks."""
    frames: list[Image.Image] = []
    n = 12
    for fi in range(n):
        ph = fi * math.tau / n
        pulse = 0.5 + 0.5 * math.sin(ph)
        fr = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        d = ImageDraw.Draw(fr)
        # Reinforced indigo-gold grip & winged pommel
        d.line((3, 28, 12, 19), fill=rgba((32, 26, 62)), width=4)
        d.line((4, 27, 11, 20), fill=rgba((244, 198, 76)), width=2)
        d.polygon([(1, 27), (4, 25), (6, 28), (3, 30)], fill=rgba((255, 228, 128)))
        # Star-wing golden guard
        d.polygon([(7, 17), (12, 16), (16, 21), (13, 24), (9, 21)], fill=rgba((214, 152, 42)))
        d.polygon([(6, 15), (11, 16), (15, 21), (12, 22)], fill=rgba((255, 232, 134)))
        d.line((10, 17, 14, 21), fill=rgba((255, 254, 230)), width=1)
        # Wide double-edged luminous white-gold nova cleaver blade!
        d.polygon([(11, 18), (22, 3), (30, 3), (28, 11), (14, 21)], fill=rgba((188, 124, 34)))
        d.polygon([(12, 18), (23, 4), (29, 4), (27, 11), (15, 20)], fill=rgba((250, 206, 86)))
        d.polygon([(14, 17), (24, 6), (28, 5), (26, 10), (16, 18)], fill=rgba((255, 244, 192)))
        # Luminous pure-white outer crescent edges
        d.line((12, 17, 23, 4), fill=rgba((255, 255, 242)), width=1)
        d.line((23, 4, 29, 4), fill=rgba((255, 255, 255)), width=1)
        d.line((29, 4, 27, 11), fill=rgba((255, 255, 242)), width=1)
        # Glowing astral fuller groove along blade core
        d.line((14, 17, 26, 6), fill=rgba((255, 255, 255)), width=1)
        # Subtle golden orbital arc accent
        d.arc((6, 6, 28, 28), 210 + fi * 12, 330 + fi * 12,
              fill=rgba((255, 236, 144), int(130 + 60 * pulse)), width=1)
        # Orbiting golden-white blade sparks
        for k in (0.0, math.pi):
            ox = 19 + math.cos(ph + k) * 7.5
            oy = 12 + math.sin(ph + k) * 7.5
            d.ellipse((ox - 1, oy - 1, ox + 1, oy + 1), fill=rgba((255, 244, 184), 240))
            fr.putpixel((clamp(ox, 0, 31), clamp(oy, 0, 31)), rgba((255, 255, 255)))
        add_star_flare(fr, 23.0, 9.0, arm=5.8 + pulse * 2.0,
                       core_rgb=(255, 255, 248), ray_rgb=(255, 206, 86),
                       diag_arm=3.4 + pulse * 1.4, alpha_scale=0.92)
        frames.append(fr)
    save_anim_item("nova_altair_cleaver", frames)
    return frames


# =============================================================================
# PART 3: VECTOR SIGIL & WEAPON COMPARISON PREVIEWS
# =============================================================================

def draw_sigil_preview_panel(canvas: Image.Image, box: tuple[int, int, int, int],
                             style: dict[str, Any], title: str, subtitle: str) -> None:
    d = ImageDraw.Draw(canvas, "RGBA")
    x0, y0, x1, y1 = box
    d.rectangle(box, fill=(14, 17, 26, 255), outline=(66, 78, 112, 255))
    f_s, f_x = load_font(13), load_font(11)
    d.text((x0 + 10, y0 + 8), title, fill=(242, 230, 178), font=f_s)
    d.text((x0 + 10, y0 + 26), subtitle, fill=(168, 192, 224), font=f_x)

    cx = (x0 + x1) * 0.5
    cy = y0 + 46 + (y1 - y0 - 54) * 0.5
    R = min(x1 - x0, y1 - y0 - 60) * 0.43
    pal = [tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) for h in style["palette"]]

    def stroke(p1, p2, col, w_px):
        w_glow = max(1, int(round(w_px * style.get("outline", 1.9))))
        w_main = max(1, int(round(w_px)))
        d.line([p1, p2], fill=col + (75,), width=w_glow)
        d.line([p1, p2], fill=col + (225,), width=w_main)
        d.line([p1, p2], fill=(255, 253, 246, 130), width=1)

    for li, plane in enumerate(style["planes"]):
        col = pal[li % len(pal)]
        for part in plane["parts"]:
            pt = part["type"]
            rad = part.get("radius", 1.0) * R
            px0 = cx + part.get("x", 0.0) * R
            py0 = cy + part.get("y", 0.0) * R
            # Visually scale pixel thickness faithfully relative to style.scale * part.width
            w_world = style["scale"] * part.get("width", 0.01)
            w_px = max(1.0, min(9.0, w_world * 38.0))
            ph = math.radians(part.get("phase", 0.0))
            if pt == "ring":
                segs = 48
                for i in range(segs):
                    a0 = i * math.tau / segs
                    a1 = (i + 1) * math.tau / segs
                    stroke((px0 + math.sin(a0) * rad, py0 - math.cos(a0) * rad),
                           (px0 + math.sin(a1) * rad, py0 - math.cos(a1) * rad), col, w_px)
            elif pt in ("polygon", "star"):
                cnt = part.get("count", 6)
                skip = part.get("skip", 1)
                for i in range(cnt):
                    a0 = ph + i * skip * math.tau / cnt
                    a1 = ph + (i + 1) * skip * math.tau / cnt
                    stroke((px0 + math.sin(a0) * rad, py0 - math.cos(a0) * rad),
                           (px0 + math.sin(a1) * rad, py0 - math.cos(a1) * rad), col, w_px)
            elif pt == "rays":
                cnt = part.get("count", 8)
                for i in range(cnt):
                    a = ph + i * math.tau / cnt
                    r1 = rad * (1.0 if i % 2 == 0 or cnt <= 4 else 0.7)
                    stroke((px0 + math.sin(a) * R * 0.04, py0 - math.cos(a) * R * 0.04),
                           (px0 + math.sin(a) * r1, py0 - math.cos(a) * r1), col, w_px)
            elif pt == "ticks":
                cnt = part.get("count", 24)
                for i in range(cnt):
                    a = ph + i * math.tau / cnt
                    ln = R * (0.08 if i % 3 == 0 else 0.037)
                    stroke((px0 + math.sin(a) * rad, py0 - math.cos(a) * rad),
                           (px0 + math.sin(a) * (rad + ln), py0 - math.cos(a) * (rad + ln)), col, w_px)
            elif pt == "diamonds":
                cnt = part.get("count", 6)
                for i in range(cnt):
                    a = ph + i * math.tau / cnt
                    p_in = (px0 + math.sin(a) * (rad - R * 0.075), py0 - math.cos(a) * (rad - R * 0.075))
                    p_out = (px0 + math.sin(a) * (rad + R * 0.10), py0 - math.cos(a) * (rad + R * 0.10))
                    dx, dy = math.cos(a) * R * 0.045, math.sin(a) * R * 0.045
                    p_l = (px0 + math.sin(a) * rad - dx, py0 - math.cos(a) * rad - dy)
                    p_r = (px0 + math.sin(a) * rad + dx, py0 - math.cos(a) * rad + dy)
                    for q0, q1 in ((p_in, p_l), (p_l, p_out), (p_out, p_r), (p_r, p_in)):
                        stroke(q0, q1, col, w_px)
            elif pt == "point":
                d.ellipse((px0 - 5, py0 - 5, px0 + 5, py0 + 5), fill=(255, 255, 255, 240))


def make_sigil_comparison_preview(before: dict[str, Any], after: dict[str, Any]) -> None:
    W, H = 1280, 680
    canvas = Image.new("RGBA", (W, H), (11, 14, 22, 255))
    d = ImageDraw.Draw(canvas)
    ft = load_font(20)
    d.text((20, 12), "Large Magic Circle Line-Width Refinement (Ref: Judgment Bell) + New Nova Sirius X-Sigil",
           fill=(232, 240, 255), font=ft)

    def max_w(st: dict[str, Any]) -> str:
        mw = max(p.get("width", 0) for pl in st["planes"] for p in pl["parts"])
        return f"worldW={st['scale'] * mw:.3f}B  outline={st.get('outline', 0)}"

    draw_sigil_preview_panel(canvas, (20, 52, 326, 356), before["apocalypse_sky_sigil"],
                             "Apocalypse — BEFORE", max_w(before["apocalypse_sky_sigil"]))
    draw_sigil_preview_panel(canvas, (342, 52, 648, 356), after["apocalypse_sky_sigil"],
                             "Apocalypse — AFTER (×0.16)", max_w(after["apocalypse_sky_sigil"]))
    draw_sigil_preview_panel(canvas, (664, 52, 970, 356), before["vega_grand_sigil"],
                             "Vega Grand — BEFORE", max_w(before["vega_grand_sigil"]))
    draw_sigil_preview_panel(canvas, (986, 52, 1260, 356), after["vega_grand_sigil"],
                             "Vega Grand — AFTER (×0.16)", max_w(after["vega_grand_sigil"]))

    draw_sigil_preview_panel(canvas, (20, 372, 420, 660), after["law_prayer_sigil"],
                             "Reference: Judgment Bell (law_prayer_sigil)", max_w(after["law_prayer_sigil"]))
    draw_sigil_preview_panel(canvas, (440, 372, 840, 660), after["nova_sirius_sigil"],
                             "NEW: Nova Sirius X-Sigil (2s / 40t)", max_w(after["nova_sirius_sigil"]))
    draw_sigil_preview_panel(canvas, (860, 372, 1260, 660), after["red_crystal_domain"],
                             "Red Crystal Domain — AFTER (×0.20)", max_w(after["red_crystal_domain"]))

    for dst in (BUILD_ROOT / "vfx_previews/sigil_thin_lines_comparison_preview.png",
                ART_ROOT / "vfx_previews/sigil_thin_lines_comparison_preview.png"):
        canvas.save(dst)


def make_nova_weapons_preview(sirius_frames: list[Image.Image], altair_frames: list[Image.Image]) -> None:
    W, H = 1220, 640
    canvas = Image.new("RGBA", (W, H), (16, 19, 30, 255))
    d = ImageDraw.Draw(canvas)
    ft, fs, fx = load_font(20), load_font(14), load_font(12)
    d.text((22, 14), "Evolved Nova Weapons — Pseudo-Neutron Star + Base Weapon (2D Animated 32x384)",
           fill=(220, 240, 255), font=ft)

    def load_first_frame(item_name: str) -> Image.Image:
        p = TEX_ITEM / f"{item_name}.png"
        im = Image.open(p).convert("RGBA")
        return im.crop((0, 0, 32, 32))

    rows = [
        ("sirius_lance", "nova_sirius_lance", sirius_frames,
         "新星・シリウスの星槍 (Space / ATK 18)",
         "Right-Click: 2s White X-Sigil -> 1B White Star behind -> Launches carving r=2.2B (wider!) -> Small Nova Blast on max range / unbreakable",
         (148, 224, 255)),
        ("altair_cleaver", "nova_altair_cleaver", altair_frames,
         "新星・アルタイルカッター (Order / ATK 17)",
         "Right-Click: Medium Gold-White Star orbits player for 2s carving surrounding terrain (r=2.1B) -> Micro Nova Blast at 2.0s",
         (255, 224, 128)),
    ]

    for ri, (old_k, new_k, frames, title, desc, acc) in enumerate(rows):
        y0 = 58 + ri * 282
        d.rectangle((22, y0, W - 22, y0 + 264), fill=(24, 28, 44), outline=acc, width=2)
        d.text((38, y0 + 10), title, fill=acc, font=fs)
        d.text((38, y0 + 32), desc, fill=(210, 226, 246), font=fx)

        old_im = load_first_frame(old_k).resize((112, 112), Image.NEAREST)
        d.rectangle((42, y0 + 68, 166, y0 + 192), fill=(42, 46, 62), outline=(104, 114, 142))
        canvas.paste(old_im, (48, y0 + 74), old_im)
        d.text((64, y0 + 200), "Base", fill=(182, 194, 218), font=fx)

        d.text((186, y0 + 114), "→", fill=acc, font=load_font(28))

        # Evolved 4 animation frames (f0, f3, f6, f9)
        for idx, fi in enumerate((0, 3, 6, 9)):
            fx0 = 236 + idx * 146
            big = frames[fi].resize((120, 120), Image.NEAREST)
            d.rectangle((fx0, y0 + 64, fx0 + 132, y0 + 196), fill=(36, 40, 56), outline=acc if idx == 0 else (92, 104, 134))
            canvas.paste(big, (fx0 + 6, y0 + 70), big)
            d.text((fx0 + 48, y0 + 204), f"f{fi}", fill=(214, 228, 248), font=fx)

        # Inventory 16px-feel scale comparison
        inv_old = load_first_frame(old_k).resize((32, 32), Image.NEAREST)
        inv_new = frames[3].resize((32, 32), Image.NEAREST)
        d.rectangle((850, y0 + 82, 898, y0 + 130), fill=(68, 72, 84), outline=(146, 152, 168))
        canvas.paste(inv_old, (858, y0 + 90), inv_old)
        d.rectangle((918, y0 + 82, 966, y0 + 130), fill=(68, 72, 84), outline=acc)
        canvas.paste(inv_new, (926, y0 + 90), inv_new)
        d.text((848, y0 + 140), "Inv Scale (Base / Nova)", fill=(196, 212, 238), font=fx)

        # Recipe badge
        d.rectangle((846, y0 + 172, 1172, y0 + 224), fill=(32, 36, 54), outline=(92, 108, 146))
        d.text((860, y0 + 182), "Recipe (Shapeless Crafting):", fill=(242, 222, 152), font=fx)
        d.text((860, y0 + 200), f"Pseudo-Neutron Star ×1 + {old_k}", fill=(214, 232, 250), font=fx)

    for dst in (BUILD_ROOT / "astral_cavern_previews/nova_sirius_altair_preview.png",
                ART_ROOT / "astral_cavern_previews/nova_sirius_altair_preview.png"):
        canvas.save(dst)


def main() -> None:
    print("Thinning large magic circle lines in sigils.json & adding nova_sirius_sigil...")
    before, after = update_sigils_json()
    print("Generating evolved 2D animated nova_sirius_lance & nova_altair_cleaver...")
    s_frames = make_nova_sirius_lance()
    a_frames = make_nova_altair_cleaver()
    print("Rendering comparison previews...")
    make_sigil_comparison_preview(before, after)
    make_nova_weapons_preview(s_frames, a_frames)
    print("DONE!")


if __name__ == "__main__":
    main()
