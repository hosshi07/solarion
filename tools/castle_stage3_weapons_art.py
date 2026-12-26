"""Generate animated 2D textures, separate-transform item models, and preview sheets for:
  - kurenai     (紅: swirling blood GUI vortex, asymmetric liquid twin blades, morphed blood greatbow)
  - red_crystal (レッドクリスタル: raw uncut crimson crystal with shifting light reflections)

Run from solarion root: python tools/castle_stage3_weapons_art.py
"""
from pathlib import Path
import json
import math
import sys
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/solarion"
TEX_ITEM = ASSETS / "textures/item"
MODELS_ITEM = ASSETS / "models/item"
VFX_DIR = ASSETS / "vfx"
OUT_DIRS = [
    ROOT / "build/weapon_previews",
    Path(r"C:/Users/hosshi/.gemini/antigravity/brain/9d24963a-da7b-4077-93d2-353cf25f61cc/weapon_previews"),
]
for d in (TEX_ITEM, MODELS_ITEM, *OUT_DIRS):
    d.mkdir(parents=True, exist_ok=True)


def clamp(v):
    return max(0, min(255, int(round(v))))


def mix(c1, c2, t):
    t = max(0.0, min(1.0, t))
    return tuple(clamp(c1[i] * (1 - t) + c2[i] * t) for i in range(4))


# Pure blood palette (zero metal/wood!)
BLOOD_DARK = (56, 4, 14, 255)
BLOOD_DEEP = (108, 8, 24, 255)
BLOOD_MID = (168, 14, 38, 255)
BLOOD_VIVID = (224, 26, 56, 255)
BLOOD_BRIGHT = (255, 76, 102, 255)
BLOOD_SPEC = (255, 178, 192, 255)


def write_anim(path: Path, frames: list[Image.Image], frametime: int = 3):
    w, h = frames[0].size
    strip = Image.new("RGBA", (w, h * len(frames)), (0, 0, 0, 0))
    for i, fr in enumerate(frames):
        strip.paste(fr, (0, i * h))
    strip.save(path)
    meta = {"animation": {"frametime": frametime, "interpolate": False}}
    Path(str(path) + ".mcmeta").write_text(json.dumps(meta, indent=2) + "\n", encoding="utf-8")


def write_json(path: Path, obj: dict):
    path.write_text(json.dumps(obj, indent=2) + "\n", encoding="utf-8")


def make_kurenai_gui_frames(n: int = 8):
    frames = []
    for f in range(n):
        phase = f / n * math.tau
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        px = img.load()
        for y in range(16):
            for x in range(16):
                dx, dy = (x - 7.5), (y - 7.5)
                r = math.hypot(dx, dy)
                ang = math.atan2(dy, dx)
                # Logarithmic double-arm swirling blood vortex
                spiral = math.sin(ang * 2.0 - r * 0.95 - phase)
                rim = r + 0.55 * math.sin(ang * 3.0 + phase)
                if rim > 6.8:
                    continue
                if r < 1.9:
                    c = BLOOD_BRIGHT if spiral > 0 else BLOOD_VIVID
                elif r < 5.2:
                    if spiral > 0.52:
                        c = BLOOD_BRIGHT if r < 3.6 else BLOOD_VIVID
                    elif spiral > -0.1:
                        c = BLOOD_MID
                    elif spiral > -0.58:
                        c = BLOOD_DEEP
                    else:
                        c = BLOOD_DARK
                else:
                    c = BLOOD_VIVID if spiral > 0.4 else (BLOOD_DEEP if spiral > -0.3 else BLOOD_DARK)
                # Specular glint swirling near inner arm
                if 1.8 < r < 3.6 and spiral > 0.86:
                    c = BLOOD_SPEC
                px[x, y] = c
        # 2 orbiting tiny floating blood droplets
        for k in range(2):
            a = phase + k * math.pi + 0.4
            dx = int(round(7.5 + math.cos(a) * 6.4))
            dy = int(round(7.5 + math.sin(a) * 6.4))
            if 0 <= dx < 16 and 0 <= dy < 16 and px[dx, dy][3] == 0:
                px[dx, dy] = BLOOD_VIVID if k == 0 else BLOOD_BRIGHT
        frames.append(img)
    return frames


def make_blade_frames(base_rows: list[str], n: int = 8, seed_phase: float = 0.0):
    pal = {
        "K": BLOOD_DARK,
        "D": BLOOD_DEEP,
        "M": BLOOD_MID,
        "V": BLOOD_VIVID,
        "B": BLOOD_BRIGHT,
        "S": BLOOD_SPEC,
    }
    frames = []
    for f in range(n):
        phase = f / n * math.tau + seed_phase
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        px = img.load()
        for y in range(16):
            for x in range(16):
                ch = base_rows[y][x]
                if ch == ".":
                    continue
                c = pal[ch]
                # Undulating liquid shimmer flowing from hilt (bottom-left) to tip (top-right)
                wave = math.sin((x + (15 - y)) * 0.55 - phase)
                if ch in ("V", "B"):
                    if wave > 0.65:
                        c = BLOOD_SPEC
                    elif wave > 0.15:
                        c = BLOOD_BRIGHT
                    elif wave < -0.55:
                        c = BLOOD_MID
                elif ch == "M":
                    if wave > 0.6:
                        c = BLOOD_VIVID
                    elif wave < -0.55:
                        c = BLOOD_DEEP
                px[x, y] = c
        # Slight wobbling blood droplet shimmering off the blade edge
        off = int(round(math.sin(phase) * 0.8))
        for dx, dy in ((11 + off, 9), (5, 4 + off)):
            if 0 <= dx < 16 and 0 <= dy < 16 and px[dx, dy][3] == 0:
                px[dx, dy] = BLOOD_VIVID
        frames.append(img)
    return frames


def _blend_px(img: Image.Image, x: int, y: int, rgba: tuple[int, int, int, int]):
    w, h = img.size
    if not (0 <= x < w and 0 <= y < h):
        return
    sr, sg, sb, sa = rgba
    if sa <= 0:
        return
    dr, dg, db, da = img.getpixel((x, y))
    if sa >= 255 or da == 0:
        img.putpixel((x, y), (sr, sg, sb, sa))
        return
    a_s = sa / 255.0
    a_d = da / 255.0
    out_a = a_s + a_d * (1.0 - a_s)
    r = clamp((sr * a_s + dr * a_d * (1.0 - a_s)) / out_a)
    g = clamp((sg * a_s + dg * a_d * (1.0 - a_s)) / out_a)
    b = clamp((sb * a_s + db * a_d * (1.0 - a_s)) / out_a)
    img.putpixel((x, y), (r, g, b, clamp(out_a * 255.0)))


def _add_glow_px(img: Image.Image, x: int, y: int, rgb: tuple[int, int, int], alpha: int):
    w, h = img.size
    if not (0 <= x < w and 0 <= y < h) or alpha <= 0:
        return
    dr, dg, db, da = img.getpixel((x, y))
    if da == 0:
        img.putpixel((x, y), (rgb[0], rgb[1], rgb[2], clamp(alpha)))
    else:
        t = min(1.0, alpha / 255.0)
        img.putpixel((x, y), (
            clamp(dr + (rgb[0] - dr) * t + rgb[0] * t * 0.25),
            clamp(dg + (rgb[1] - dg) * t + rgb[1] * t * 0.25),
            clamp(db + (rgb[2] - db) * t + rgb[2] * t * 0.25),
            max(da, clamp(alpha)),
        ))


def make_kurenai_bow_frames(stage: int, n: int = 8):
    """High-resolution 32x32 animated pure-blood recurve greatbow.
    Orientation matches vanilla MC bows:
      - Forward axis F = (+1/sqrt2, -1/sqrt2) pointing UP-RIGHT
      - Span axis    T = (+1/sqrt2, +1/sqrt2) running TOP-LEFT to BOTTOM-RIGHT
    Features:
      - Deeply curved recurve blood limbs that visibly flex backward as draw increases (stage 0->1->2)
      - Delicate 1px semi-transparent pale-crimson bowstring
      - Distinct crimson blood arrow (V-fletching, slender shaft, barbed spearhead) with white-hot glowing tip
    """
    S = 32
    inv = 1.0 / math.sqrt(2.0)
    fx, fy = inv, -inv     # Forward (UP-RIGHT)
    tx, ty = inv, inv      # Span (TOP-LEFT -> BOTTOM-RIGHT)
    ox, oy = 14.5, 17.5    # Reference grip origin near center

    def to_xy(f_pos: float, t_pos: float) -> tuple[float, float]:
        return (ox + f_pos * fx + t_pos * tx, oy + f_pos * fy + t_pos * ty)

    # Flex parameters for stages 0 (idle/start), 1 (half draw), 2 (full draw)
    flex = (0.0, 1.35, 2.75)[stage]
    span_half = (13.4, 12.7, 11.9)[stage]
    # Nock position along F (pulls backward down-left as stage increases)
    nock_f = (-2.8, -5.8, -8.8)[stage]
    # Constant arrow length long enough that barbed arrowhead ALWAYS clears the bow belly!
    arrow_len = 22.8
    tip_f = nock_f + arrow_len
    glow_strength = (0.58, 0.85, 1.12)[stage]

    # True deep rounded recurve greatbow profile:
    #   - Smooth rounded circular/elliptical arch curving gracefully from grip toward tips
    #   - Subtle central handle notch + proud sculpted shoulders + flared recurve wing tips
    def limb_curve(s: float) -> tuple[float, float]:
        a = abs(s)
        t_pos = s * span_half
        # Rounded elliptical curve (NOT a linear V!): rises flat near grip, then curves steeply back
        circle_drop = 1.0 - math.sqrt(max(0.0, 1.0 - (a * 0.94) ** 2))
        belly = 4.6 - 0.50 * math.exp(-((a / 0.12) ** 2))
        arch = -11.8 * circle_drop
        # Graceful outward recurve flare at the final 24% of each limb tip
        recurve_u = max(0.0, (a - 0.74) / 0.26)
        recurve = 2.65 * (recurve_u ** 1.65)
        # Dynamic bend when pulling string back
        bend = -flex * (a ** 1.7)
        f_pos = belly + arch + recurve + bend
        return (f_pos, t_pos)

    def limb_half_width(s: float) -> float:
        a = abs(s)
        grip = 1.55 * math.exp(-((a / 0.16) ** 2))
        body = 1.32 * (1.0 - 0.46 * (a ** 1.3))
        horn = 0.28 * math.exp(-(((a - 0.92) / 0.08) ** 2))
        return max(0.68, grip * 0.48 + body + horn)

    # Exact string endpoints at the flared recurve tip notches
    tip_top_xy = to_xy(*limb_curve(-0.97))
    tip_bot_xy = to_xy(*limb_curve(0.97))
    nock_xy = to_xy(nock_f, 0.0)

    frames = []
    for f in range(n):
        phase = f / n * math.tau
        img = Image.new("RGBA", (S, S), (0, 0, 0, 0))

        # ------------------------------------------------------------------
        # 1) Delicate thin bowstring (1px crisp, semi-transparent pale rose)
        # ------------------------------------------------------------------
        string_pts = set()
        for tip_xy in (tip_top_xy, tip_bot_xy):
            steps = 56
            for k in range(steps + 1):
                u = k / steps
                sx = tip_xy[0] * (1.0 - u) + nock_xy[0] * u
                sy = tip_xy[1] * (1.0 - u) + nock_xy[1] * u
                ix, iy = int(round(sx)), int(round(sy))
                if (ix, iy) in string_pts:
                    continue
                string_pts.add((ix, iy))
                if 0 <= ix < S and 0 <= iy < S:
                    pulse = 0.90 + 0.10 * math.sin(u * 10.0 - phase)
                    alpha = int(round((112 + 52 * u) * pulse))
                    col = (
                        clamp(245 + 10 * u),
                        clamp(158 + 58 * u),
                        clamp(178 + 50 * u),
                        clamp(alpha),
                    )
                    img.putpixel((ix, iy), col)

        # ------------------------------------------------------------------
        # 2) Deeply curved pure-blood recurve limbs (opaque, sculpted bevel)
        # ------------------------------------------------------------------
        limb_mask: dict[tuple[int, int], tuple[float, float, float]] = {}
        samples = 300
        for i in range(samples + 1):
            s = -1.0 + 2.0 * i / samples
            fc, tc = limb_curve(s)
            hw = limb_half_width(s)
            cx, cy = to_xy(fc, tc)
            r_box = int(math.ceil(hw + 0.8))
            for dy in range(-r_box, r_box + 1):
                for dx in range(-r_box, r_box + 1):
                    px_i, py_i = int(round(cx)) + dx, int(round(cy)) + dy
                    if not (0 <= px_i < S and 0 <= py_i < S):
                        continue
                    dist = math.hypot(px_i - cx, py_i - cy)
                    if dist <= hw:
                        fwd_bias = ((px_i - cx) * fx + (py_i - cy) * fy) / max(0.001, hw)
                        prev = limb_mask.get((px_i, py_i))
                        if prev is None or dist < prev[0]:
                            limb_mask[(px_i, py_i)] = (dist, s, fwd_bias)

        # 1px dark blood border around bow limbs (only on empty pixels so string stays delicate)
        for (px_i, py_i) in list(limb_mask.keys()):
            for ox_d, oy_d in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = px_i + ox_d, py_i + oy_d
                if 0 <= nx < S and 0 <= ny < S and (nx, ny) not in limb_mask:
                    if img.getpixel((nx, ny))[3] == 0:
                        img.putpixel((nx, ny), BLOOD_DARK)

        # Flowing liquid blood shading along the deeply curved limbs
        for (px_i, py_i), (dist, s, fwd_bias) in limb_mask.items():
            a = abs(s)
            wave = math.sin(a * 7.5 - phase)
            if a < 0.08:
                c = BLOOD_SPEC if (fwd_bias > 0.35 and wave > 0.1) else (BLOOD_BRIGHT if fwd_bias > 0.1 else BLOOD_DEEP)
            elif fwd_bias > 0.42:
                c = BLOOD_SPEC if wave > 0.62 else (BLOOD_BRIGHT if wave > -0.2 else BLOOD_VIVID)
            elif fwd_bias > -0.15:
                c = BLOOD_VIVID if wave > 0.1 else BLOOD_MID
            elif fwd_bias > -0.58:
                c = BLOOD_MID if wave > 0.4 else BLOOD_DEEP
            else:
                c = BLOOD_DARK
            if a > 0.87 and fwd_bias > -0.1:
                c = BLOOD_BRIGHT if wave < 0.35 else BLOOD_SPEC
            img.putpixel((px_i, py_i), c)

        # Small floating animated blood droplets around curved limbs
        for k, (ds, df_off) in enumerate(((-0.48, 2.35), (0.55, 2.2))):
            fc, tc = limb_curve(ds)
            wobble = math.sin(phase + k * 2.7) * 0.45
            dx_f, dy_f = to_xy(fc + df_off + wobble, tc)
            dxi, dyi = int(round(dx_f)), int(round(dy_f))
            if 0 <= dxi < S and 0 <= dyi < S and img.getpixel((dxi, dyi))[3] == 0:
                img.putpixel((dxi, dyi), (224, 28, 58, 200))

        # ------------------------------------------------------------------
        # 3) Well-shaped Blood Arrow + Barbed Head + Luminous Glowing Tip
        # ------------------------------------------------------------------
        # 3a) V-shaped swept crimson fletching clearly flanking the nock
        for side in (-1.0, 1.0):
            for k in range(20):
                u = k / 19.0
                ff = nock_f + 3.6 * (1.0 - u)
                tt = side * (0.45 + 2.15 * u)
                fx_i, fy_i = to_xy(ff, tt)
                ix, iy = int(round(fx_i)), int(round(fy_i))
                col = BLOOD_BRIGHT if u < 0.32 else (BLOOD_VIVID if u < 0.72 else BLOOD_DEEP)
                _blend_px(img, ix, iy, col)
                if 0.25 < u < 0.88:
                    fx_j, fy_j = to_xy(ff - 0.65, tt * 0.82)
                    _blend_px(img, int(round(fx_j)), int(round(fy_j)), BLOOD_MID)

        # 3b) Straight solid blood shaft from nock to arrowhead base
        shaft_end_f = tip_f - 4.6
        shaft_steps = 92
        for k in range(shaft_steps + 1):
            u = k / shaft_steps
            ff = nock_f + (shaft_end_f - nock_f) * u
            pulse = math.sin(u * 6.0 - phase)
            cx, cy = to_xy(ff, 0.0)
            for side in (-0.82, 0.82):
                bx, by = to_xy(ff, side)
                bxi, byi = int(round(bx)), int(round(by))
                if 0 <= bxi < S and 0 <= byi < S and img.getpixel((bxi, byi))[3] < 200:
                    img.putpixel((bxi, byi), (64, 5, 16, 255))
            c = BLOOD_SPEC if (u > 0.72 and pulse > 0.3) else (BLOOD_BRIGHT if u > 0.45 or pulse > 0.45 else BLOOD_VIVID)
            _blend_px(img, int(round(cx)), int(round(cy)), c)

        # 3c) Soft radiant glow aura centered on the glowing arrowhead tip
        tip_cx, tip_cy = to_xy(tip_f - 1.3, 0.0)
        glow_pulse = 0.86 + 0.14 * math.sin(phase)
        glow_r = (3.4 + 0.85 * stage) * glow_pulse
        for gy in range(max(0, int(tip_cy - glow_r - 1)), min(S, int(tip_cy + glow_r + 2))):
            for gx in range(max(0, int(tip_cx - glow_r - 1)), min(S, int(tip_cx + glow_r + 2))):
                d = math.hypot(gx - tip_cx, gy - tip_cy)
                if d <= glow_r:
                    fall = (1.0 - d / glow_r) ** 2.0
                    alpha = int(round(fall * 145 * glow_strength))
                    rgb = (255, clamp(52 + 148 * fall), clamp(82 + 128 * fall))
                    _add_glow_px(img, gx, gy, rgb, alpha)

        # 3d) Crisp barbed diamond/spearhead arrowhead silhouette
        head_start_f = tip_f - 5.4
        head_mask: dict[tuple[int, int], tuple[float, float]] = {}
        for k_f in range(30):
            u = k_f / 29.0
            ff = head_start_f + (tip_f - head_start_f) * u
            if u < 0.28:
                half_w = 0.9 + (u / 0.28) * 1.9
            else:
                half_w = 2.8 * ((1.0 - u) / 0.72) ** 0.95
            for s_t in range(-12, 13):
                t_off = (s_t / 12.0) * half_w
                if abs(t_off) <= half_w:
                    hx, hy = to_xy(ff, t_off)
                    ix, iy = int(round(hx)), int(round(hy))
                    if 0 <= ix < S and 0 <= iy < S:
                        prev = head_mask.get((ix, iy))
                        if prev is None or u > prev[0]:
                            head_mask[(ix, iy)] = (u, abs(t_off) / max(0.01, half_w))

        for (ix, iy), (u, edge_r) in head_mask.items():
            if u > 0.72 or (u > 0.42 and edge_r < 0.36):
                c = (255, 252, 252, 255)      # white-hot luminous spear tip
            elif u > 0.44 or edge_r < 0.56:
                c = (255, 168, 186, 255)      # radiant rose-white bevel
            elif edge_r > 0.78:
                c = (255, 86, 114, 255)       # crisp crimson razor edge
            else:
                c = (224, 26, 56, 255)        # vivid blood body
            img.putpixel((ix, iy), c)

        # Crisp 4-point star flare at arrowhead tip
        tip_ix, tip_iy = int(round(to_xy(tip_f, 0.0)[0])), int(round(to_xy(tip_f, 0.0)[1]))
        if 0 <= tip_ix < S and 0 <= tip_iy < S:
            img.putpixel((tip_ix, tip_iy), (255, 255, 255, 255))
        flare_len = (1, 2, 3)[stage]
        for ox_s, oy_s in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            for step in range(1, flare_len + 1):
                fa = int(round((190 if step == 1 else (115 if step == 2 else 68)) * glow_pulse * (0.65 + 0.18 * stage)))
                _add_glow_px(img, tip_ix + ox_s * step, tip_iy + oy_s * step, (255, 218, 228), fa)

        frames.append(img)
    return frames


def make_red_crystal_frames(n: int = 8):
    # Raw uncut jagged red crystal cluster with sweeping specular facet light
    grid = [
        "................",
        ".......KK.......",
        "......KBMK......",
        ".....KBMWDK.....",
        ".....KBVMDDK.K..",
        "..K..KMVMDDKKBK.",
        ".KBK.KMVVMDKBWK.",
        ".KMVKKMVVMKMVDK.",
        "..KMVKMVVVKMDDK.",
        "..KMVMVVVVKMDDK.",
        "...KMVVVVVMMDDK.",
        "...KDMVVVVMDDK..",
        "....KDDVVDDDK...",
        ".....KDDDDDK....",
        "......KKKKK.....",
        "................",
    ]
    pal = {
        "K": (42, 4, 14, 255),
        "D": (108, 10, 26, 255),
        "M": (176, 18, 44, 255),
        "V": (232, 36, 68, 255),
        "B": (255, 96, 124, 255),
        "W": (255, 226, 232, 255),
    }
    frames = []
    for f in range(n):
        sweep = -4.0 + (f / n) * 26.0
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        px = img.load()
        for y in range(16):
            for x in range(16):
                ch = grid[y][x]
                if ch == ".":
                    continue
                c = pal[ch]
                if ch != "K":
                    band = abs((x * 1.1 + y * 0.7) - sweep)
                    if band < 1.15:
                        c = (255, 236, 240, 255)
                    elif band < 2.35:
                        c = mix(c, (255, 132, 152, 255), 0.72)
                    elif ch == "W" and f % 2 == 0:
                        c = (255, 162, 182, 255)
                px[x, y] = c
        # Alternating twinkling crystal sparkle stars
        sparkles = ((7, 2), (13, 6), (2, 5), (9, 10))
        sx, sy = sparkles[f % len(sparkles)]
        if px[sx, sy][3] > 0:
            px[sx, sy] = (255, 250, 252, 255)
        frames.append(img)
    return frames


def build_all():
    # 1. Kurenai (紅) — Swirling blood GUI + asymmetric twin blades + morphed large blood bow
    gui_frames = make_kurenai_gui_frames(8)
    write_anim(TEX_ITEM / "kurenai_gui.png", gui_frames, frametime=2)

    # Main-hand: long sweeping curved crimson blood saber
    right_rows = [
        ".............K..",
        "............KSV.",
        "...........KSVK.",
        "..........KBVMK.",
        ".........KBVMDK.",
        "........KMVMDK..",
        ".......KMVMDK...",
        "......KMVMDK....",
        ".....KMVMDK.....",
        "...KKBVMKK......",
        "..KVVMDK........",
        ".KBDMDK.........",
        ".KDMKDK.........",
        ".KDKK...........",
        "..K.............",
        "................",
    ]
    right_frames = make_blade_frames(right_rows, 8, seed_phase=0.0)
    write_anim(TEX_ITEM / "kurenai_blade_right.png", right_frames, frametime=3)

    # Offhand: distinct asymmetric hooked shorter blood dagger-blade with jagged spine
    left_rows = [
        "................",
        "..........KKK...",
        ".........KSVBK..",
        "........KSVMDK..",
        ".......KBVMDK...",
        "......KBVMDK....",
        ".....KMVMDK.....",
        "...KKMVMDK......",
        "..KBBMDKK.......",
        "..KVMKDK........",
        "...KDKDK........",
        "...KDK..........",
        "..KVK...........",
        "..KK............",
        "................",
        "................",
    ]
    left_frames = make_blade_frames(left_rows, 8, seed_phase=1.8)
    write_anim(TEX_ITEM / "kurenai_blade_left.png", left_frames, frametime=3)

    bow_sets = []
    for st in range(3):
        bf = make_kurenai_bow_frames(st, 8)
        write_anim(TEX_ITEM / f"kurenai_bow_{st}.png", bf, frametime=3)
        bow_sets.append(bf)

    # Separate-transforms JSON models (GUI = swirling vortex, hand = twin blades or large bow!)
    write_json(MODELS_ITEM / "kurenai_gui.json", {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "solarion:item/kurenai_gui"},
    })
    write_json(MODELS_ITEM / "kurenai_offhand.json", {
        "parent": "minecraft:item/handheld",
        "textures": {"layer0": "solarion:item/kurenai_blade_left"},
        "display": {
            "firstperson_lefthand": {"rotation": [0, 90, -22], "translation": [1.0, 2.8, 0.8], "scale": [0.78, 0.78, 0.78]},
            "firstperson_righthand": {"rotation": [0, -90, 22], "translation": [1.0, 2.8, 0.8], "scale": [0.78, 0.78, 0.78]},
            "thirdperson_lefthand": {"rotation": [0, 90, -48], "translation": [0, 3.6, 0.8], "scale": [0.82, 0.82, 0.82]},
            "thirdperson_righthand": {"rotation": [0, -90, 48], "translation": [0, 3.6, 0.8], "scale": [0.82, 0.82, 0.82]},
        },
    })
    for st in range(3):
        write_json(MODELS_ITEM / f"kurenai_bow_{st}_hand.json", {
            "parent": "minecraft:item/handheld",
            "render_type": "minecraft:translucent",
            "textures": {"layer0": f"solarion:item/kurenai_bow_{st}"},
            "display": {
                "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [0.8, 3.2, -0.5], "scale": [1.34, 1.34, 1.34]},
                "firstperson_lefthand": {"rotation": [0, 90, -25], "translation": [0.8, 3.2, -0.5], "scale": [1.34, 1.34, 1.34]},
                "thirdperson_righthand": {"rotation": [-80, 260, -40], "translation": [-1, -2, 2.5], "scale": [1.38, 1.38, 1.38]},
                "thirdperson_lefthand": {"rotation": [-80, -280, 40], "translation": [-1, -2, 2.5], "scale": [1.38, 1.38, 1.38]},
            },
        })
        write_json(MODELS_ITEM / f"kurenai_bow_{st}.json", {
            "loader": "forge:separate_transforms",
            "base": {"parent": f"solarion:item/kurenai_bow_{st}_hand"},
            "perspectives": {
                "gui": {"parent": "solarion:item/kurenai_gui"},
            },
        })
    write_json(MODELS_ITEM / "kurenai_hand.json", {
        "parent": "minecraft:item/handheld",
        "textures": {"layer0": "solarion:item/kurenai_blade_right"},
        "display": {
            "firstperson_righthand": {"rotation": [0, -90, 24], "translation": [1.2, 3.4, 0.8], "scale": [0.92, 0.92, 0.92]},
            "firstperson_lefthand": {"rotation": [0, 90, -24], "translation": [1.2, 3.4, 0.8], "scale": [0.92, 0.92, 0.92]},
            "thirdperson_righthand": {"rotation": [0, -90, 52], "translation": [0, 4.0, 0.6], "scale": [0.94, 0.94, 0.94]},
            "thirdperson_lefthand": {"rotation": [0, 90, -52], "translation": [0, 4.0, 0.6], "scale": [0.94, 0.94, 0.94]},
        },
        "overrides": [
            {"predicate": {"solarion:pulling": 1}, "model": "solarion:item/kurenai_bow_0_hand"},
            {"predicate": {"solarion:pulling": 1, "solarion:pull": 0.45}, "model": "solarion:item/kurenai_bow_1_hand"},
            {"predicate": {"solarion:pulling": 1, "solarion:pull": 0.85}, "model": "solarion:item/kurenai_bow_2_hand"},
        ],
    })
    write_json(MODELS_ITEM / "kurenai.json", {
        "loader": "forge:separate_transforms",
        "base": {"parent": "solarion:item/kurenai_hand"},
        "perspectives": {
            "gui": {"parent": "solarion:item/kurenai_gui"},
        },
    })

    # 2. Red Crystal (レッドクリスタル) — Raw uncut crimson crystal cluster
    rc_frames = make_red_crystal_frames(8)
    write_anim(TEX_ITEM / "red_crystal.png", rc_frames, frametime=3)
    write_json(MODELS_ITEM / "red_crystal.json", {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "solarion:item/red_crystal"},
    })

    # Preview sheets
    fonts = None
    for fp in ("C:/Windows/Fonts/meiryo.ttc", "C:/Windows/Fonts/YuGothM.ttc", "C:/Windows/Fonts/segoeui.ttf"):
        if Path(fp).exists():
            try:
                fonts = (ImageFont.truetype(fp, 22), ImageFont.truetype(fp, 15), ImageFont.truetype(fp, 13))
                break
            except Exception:
                pass
    if fonts is None:
        df = ImageFont.load_default()
        fonts = (df, df, df)
    f_lg, f_md, f_sm = fonts

    # Sheet 1: kurenai_preview.png
    kp = Image.new("RGBA", (1280, 620), (14, 10, 20, 255))
    dk = ImageDraw.Draw(kp)
    dk.text((22, 16), "紅 (kurenai) — 渦巻く血液GUI・非対称の血液双剣・変形血大弓 プレビュー", fill=(252, 232, 238), font=f_lg)
    # Row 1: swirling blood vortex GUI frames (0, 2, 4, 6) + 32px slot
    dk.text((22, 58), "インベントリGUI（常時渦巻きアニメ 8フレーム中4枚＋32px表示）", fill=(228, 198, 210), font=f_md)
    for i, fi in enumerate((0, 2, 4, 6)):
        x0 = 24 + i * 136
        dk.rectangle([x0, 88, x0 + 120, 208], fill=(139, 139, 139, 255), outline=(92, 62, 74, 255), width=2)
        kp.alpha_composite(gui_frames[fi].resize((112, 112), Image.Resampling.NEAREST), (x0 + 4, 92))
        dk.text((x0 + 6, 212), f"f={fi}", fill=(208, 188, 198), font=f_sm)
    dk.rectangle([580, 128, 616, 164], fill=(139, 139, 139, 255), outline=(255, 255, 255, 255), width=2)
    kp.alpha_composite(gui_frames[0].resize((32, 32), Image.Resampling.NEAREST), (582, 130))
    dk.text((580, 170), "32px", fill=(220, 210, 224), font=f_sm)
    # Row 1 Right: Asymmetric twin blades
    dk.text((680, 58), "手持ち：非対称の血液双剣（揺らめきアニメ）", fill=(228, 198, 210), font=f_md)
    for idx, (lbl, fr) in enumerate((("Main Hand (長曲剣)", right_frames[0]), ("Off Hand (鉤短刃)", left_frames[0]))):
        x0 = 680 + idx * 280
        dk.rectangle([x0, 88, x0 + 250, 280], fill=(34, 20, 30, 255), outline=(120, 48, 68, 255), width=2)
        kp.alpha_composite(fr.resize((160, 160), Image.Resampling.NEAREST), (x0 + 45, 98))
        dk.text((x0 + 14, 256), lbl, fill=(242, 220, 228), font=f_sm)
    # Row 2: Morphed Blood Greatbow 3 draw stages (32x32 crisp 7x = 224x224 nearest-neighbor)
    dk.text((22, 306), "右クリック長押し変形：32×32 高精細 血液の大弓（反り形状・薄い弦・発光する矢先）", fill=(228, 198, 210), font=f_md)
    for st, lbl in enumerate(("引き始め (pull=0)", "中引き (pull=0.45)", "最大引き (pull=0.85)")):
        x0 = 24 + st * 412
        dk.rectangle([x0, 336, x0 + 388, 600], fill=(22, 14, 24, 255), outline=(120, 48, 68, 255), width=2)
        kp.alpha_composite(bow_sets[st][0].resize((224, 224), Image.Resampling.NEAREST), (x0 + 82, 344))
        dk.text((x0 + 16, 574), lbl, fill=(242, 220, 228), font=f_md)
    for out_dir in OUT_DIRS:
        kp.save(out_dir / "kurenai_preview.png")

    # Sheet 2: red_crystal_preview.png
    import numpy as np
    sys.path.insert(0, str(ROOT / "tools"))
    import render_vfx_and_sigil_previews as rv
    sigils = json.loads((VFX_DIR / "sigils.json").read_text(encoding="utf-8"))

    rp = Image.new("RGBA", (1280, 620), (14, 10, 20, 255))
    dr = ImageDraw.Draw(rp)
    dr.text((22, 16), "レッドクリスタル (red_crystal) — 光反射アニメ・12m巨大魔法陣・3D半透明結晶拘束", fill=(252, 232, 238), font=f_lg)
    dr.text((22, 58), "2D未加工結晶アイコン（光の反射が常時変化）", fill=(228, 198, 210), font=f_md)
    for i, fi in enumerate((0, 2, 4, 6)):
        x0 = 24 + i * 136
        dr.rectangle([x0, 88, x0 + 120, 208], fill=(139, 139, 139, 255), outline=(120, 48, 68, 255), width=2)
        rp.alpha_composite(rc_frames[fi].resize((112, 112), Image.Resampling.NEAREST), (x0 + 4, 92))
        dr.text((x0 + 6, 212), f"f={fi}", fill=(208, 188, 198), font=f_sm)
    dr.rectangle([580, 128, 616, 164], fill=(139, 139, 139, 255), outline=(255, 255, 255, 255), width=2)
    rp.alpha_composite(rc_frames[0].resize((32, 32), Image.Resampling.NEAREST), (582, 130))
    dr.text((580, 170), "32px", fill=(220, 210, 224), font=f_sm)

    # 3D Translucent Red Crystal Prison Mockup
    dr.text((22, 258), "拘束演出：3D半透明赤い結晶＋赤い輝き（5秒間・防御軽減）", fill=(228, 198, 210), font=f_md)
    pr_box = Image.new("RGBA", (590, 328), (22, 14, 28, 255))
    dp = ImageDraw.Draw(pr_box, "RGBA")
    # Mob silhouette inside
    dp.rectangle([268, 136, 322, 256], fill=(90, 96, 114, 255))
    dp.rectangle([272, 92, 318, 136], fill=(124, 120, 134, 255))
    # Translucent central prism + angled satellite crystal shards
    dp.polygon([(295, 42), (240, 118), (246, 260), (295, 276), (344, 260), (350, 118)], fill=(235, 32, 68, 132), outline=(255, 176, 194, 235))
    dp.polygon([(295, 42), (240, 118), (295, 136)], fill=(255, 92, 122, 140), outline=(255, 212, 222, 240))
    dp.polygon([(200, 142), (236, 200), (262, 262), (222, 258)], fill=(220, 24, 58, 152), outline=(255, 162, 184, 235))
    dp.polygon([(392, 136), (352, 202), (328, 262), (368, 258)], fill=(220, 24, 58, 152), outline=(255, 162, 184, 235))
    dp.ellipse([200, 244, 390, 290], outline=(255, 58, 88, 220), width=4)
    rp.alpha_composite(pr_box, (24, 286))
    dr.rectangle([24, 286, 614, 614], outline=(110, 52, 74, 255), width=2)

    # 12-block Ground Magic Circle rendered directly from sigils.json
    dr.text((648, 58), "半径12ブロック 5層「red_crystal_domain」魔法陣（1秒展開）", fill=(228, 198, 210), font=f_md)
    buf = rv.make_sky_bg(608, 526, "night")
    rv.render_sigil_to_buf(buf, sigils, "red_crystal_domain", 304, 272, 232, color_idx=0, age=24.0, pulse=0.5, view_pitch=16)
    rp.paste(Image.fromarray(np.clip(buf, 0, 255).astype(np.uint8)), (648, 88))
    dr.rectangle([648, 88, 1256, 614], outline=(110, 52, 74, 255), width=2)

    for out_dir in OUT_DIRS:
        rp.save(out_dir / "red_crystal_preview.png")
    print("Generated kurenai & red_crystal animated textures, models, and preview sheets.")


if __name__ == "__main__":
    build_all()
