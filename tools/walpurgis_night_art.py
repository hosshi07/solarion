"""Generate 2D animated textures, item models, and previews for nosferatu_pure_blood and walpurgis_night."""
from pathlib import Path
import json
import math
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/solarion"
TEX_ITEM = ASSETS / "textures/item"
IM_DIR = ASSETS / "models/item"
SIGILS = ASSETS / "vfx/sigils.json"

ART_OUT = Path(r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc\weapon_previews")
BUILD_OUT = ROOT / "build/weapon_previews"
for d in (TEX_ITEM, IM_DIR, ART_OUT, BUILD_OUT):
    d.mkdir(parents=True, exist_ok=True)


def clamp(v, lo=0, hi=255):
    return max(lo, min(hi, int(round(v))))


def lerp(a, b, t):
    return a + (b - a) * t


def lerp_rgb(c1, c2, t):
    t = max(0.0, min(1.0, t))
    return (clamp(lerp(c1[0], c2[0], t)),
            clamp(lerp(c1[1], c2[1], t)),
            clamp(lerp(c1[2], c2[2], t)))


def save_anim(name, frames, frametime=2, interpolate=True):
    w, h = frames[0].size
    sheet = Image.new("RGBA", (w, h * len(frames)), (0, 0, 0, 0))
    for i, f in enumerate(frames):
        sheet.paste(f, (0, i * h))
    sheet.save(TEX_ITEM / f"{name}.png")
    meta = {"animation": {"frametime": frametime, "interpolate": interpolate}}
    (TEX_ITEM / f"{name}.png.mcmeta").write_text(json.dumps(meta, indent=2) + "\n", encoding="utf-8")


def gen_nosferatu_pure_blood():
    """16-frame animated writhing crimson blood orb."""
    frames = []
    total = 16
    cx, cy = 7.5, 7.5
    for f in range(total):
        ph = (f / total) * math.tau
        im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        px = im.load()
        for y in range(16):
            for x in range(16):
                dx = x - cx
                dy = y - cy
                d = math.hypot(dx, dy)
                ang = math.atan2(dy, dx)
                # Animated organic writhing lobes on the outer contour
                wobble = (
                    0.72 * math.sin(3.0 * ang + ph)
                    + 0.45 * math.cos(5.0 * ang - 2.0 * ph)
                    + 0.28 * math.sin(2.0 * ang - ph)
                )
                radius = 5.45 + wobble * 0.58
                if d > radius + 0.35:
                    # Occasional detached blood droplet hovering around orb
                    for k in range(3):
                        da = ph + k * math.tau / 3.0
                        dr = 6.45 + 0.45 * math.sin(ph * 2.0 + k * 2.1)
                        bx = cx + math.cos(da) * dr
                        by = cy + math.sin(da) * dr
                        if math.hypot(x - bx, y - by) < 0.72:
                            px[x, y] = (182, 16, 40, 225)
                    continue
                if d > radius - 0.55:
                    # Dark abyssal-crimson liquid rim
                    rim = 0.5 + 0.5 * math.sin(ang * 2.0 + ph)
                    px[x, y] = lerp_rgb((52, 4, 14), (112, 10, 26), rim) + (255,)
                    continue
                # Swirling arterial currents inside the blood sphere
                nd = d / max(0.1, radius)
                swirl_ang = ang + nd * 3.4 - ph
                swirl = 0.5 + 0.5 * math.sin(swirl_ang * 2.0 + math.cos(nd * 5.0 + ph))
                swirl2 = 0.5 + 0.5 * math.cos(ang * 3.0 - nd * 4.2 + ph)
                c = lerp_rgb((74, 5, 18), (196, 18, 44), swirl * 0.72 + (1.0 - nd) * 0.28)
                if swirl2 > 0.62:
                    c = lerp_rgb(c, (242, 54, 72), (swirl2 - 0.62) * 1.9)
                # Core pulsing ruby heart
                if nd < 0.40:
                    pulse = 0.5 + 0.5 * math.sin(ph * 2.0)
                    c = lerp_rgb(c, (255, 106, 124), (0.40 - nd) * (1.2 + 0.8 * pulse))
                # Glossy curved upper-left highlight
                hd = math.hypot(dx + 2.0, dy + 2.1)
                if hd < 1.35:
                    c = lerp_rgb(c, (255, 228, 232), (1.35 - hd) * 0.68)
                px[x, y] = c + (255,)
        frames.append(im)
    save_anim("nosferatu_pure_blood", frames, frametime=2, interpolate=True)
    return frames


def gen_walpurgis_night():
    """16-frame animated Gothic necklace with 4 retainer gemstones (Demon flame, Guapal purple, Agra crimson, Satarat gold)."""
    frames = []
    total = 16
    # Base static silver-obsidian chain & Gothic setting
    base = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = base.load()

    def put(x, y, c):
        if 0 <= x < 16 and 0 <= y < 16:
            px[x, y] = c + (255,)

    # Curved upper chain (silver & dark steel links)
    chain = [
        (3, 2), (2, 3), (2, 4), (3, 5), (4, 6), (5, 7),
        (12, 2), (13, 3), (13, 4), (12, 5), (11, 6), (10, 7),
        (4, 1), (5, 1), (10, 1), (11, 1), (6, 1), (7, 1), (8, 1), (9, 1),
    ]
    for i, (cx, cy) in enumerate(chain):
        col = (198, 206, 222) if i % 2 == 0 else (112, 118, 140)
        if cy == 1:
            col = (162, 168, 190) if cx in (5, 7, 9, 11) else (92, 96, 118)
        put(cx, cy, col)

    # Central Gothic obsidian filigree frame & cross cradle
    frame_dark = (34, 24, 46)
    frame_gold = (206, 168, 86)
    frame_hi = (244, 224, 146)
    for y in range(6, 14):
        for x in range(4, 12):
            dist = abs(x - 7.5) + abs(y - 9.8)
            if dist <= 4.3:
                put(x, y, frame_dark)
    # Gold bevel prongs around the 4 gems
    for gx, gy in [(6, 7), (9, 7), (6, 12), (9, 12), (7, 6), (8, 6), (7, 13), (8, 13), (4, 9), (11, 9), (4, 10), (11, 10)]:
        put(gx, gy, frame_gold)
    put(7, 9, frame_hi)
    put(8, 9, frame_hi)
    put(7, 10, frame_gold)
    put(8, 10, frame_gold)
    # Lower tear drop finial
    put(7, 14, frame_gold)
    put(8, 14, frame_gold)
    put(7, 15, frame_dark)
    put(8, 15, frame_dark)

    # 4 retainer gemstones positioned in diamond symmetry:
    # Top = Abyssal Demon (Infernal Flame Red-Orange)
    # Right = Guapal (Spectral Violet)
    # Bottom = Agra (Deep Witch Crimson)
    # Left = Satarat (Luminous Cat-Eye Gold)
    gems = [
        ("demon", [(7, 7), (8, 7), (7, 8), (8, 8)], (255, 62, 24), (255, 198, 96), (132, 18, 12)),
        ("guapal", [(10, 9), (11, 9), (10, 10), (11, 10)], (178, 66, 255), (240, 196, 255), (78, 16, 148)),
        ("agra", [(7, 11), (8, 11), (7, 12), (8, 12)], (232, 22, 68), (255, 158, 182), (108, 8, 28)),
        ("satarat", [(4, 9), (5, 9), (4, 10), (5, 10)], (255, 212, 48), (255, 250, 198), (156, 108, 14)),
    ]

    for f in range(total):
        ph = (f / total) * math.tau
        im = base.copy()
        ipx = im.load()
        for gi, (_, coords, mid_col, hi_col, lo_col) in enumerate(gems):
            # Sequential gleam wave sweeping clockwise around the 4 gems
            wave = 0.5 + 0.5 * math.sin(ph - gi * math.pi * 0.5)
            shimmer = wave ** 2.0
            for idx, (gx, gy) in enumerate(coords):
                if idx == 0:
                    c = lerp_rgb(mid_col, hi_col, 0.35 + 0.65 * shimmer)
                elif idx == 3:
                    c = lerp_rgb(lo_col, mid_col, 0.45 + 0.45 * shimmer)
                else:
                    c = lerp_rgb(mid_col, hi_col, 0.15 + 0.40 * shimmer)
                ipx[gx, gy] = c + (255,)
            # Subtle center sparkle when gem peaks
            if shimmer > 0.78:
                gx, gy = coords[0]
                ipx[gx, gy] = (255, 255, 252, 255)
        frames.append(im)

    save_anim("walpurgis_night", frames, frametime=3, interpolate=True)
    return frames


def write_models():
    for name in ("nosferatu_pure_blood", "walpurgis_night"):
        (IM_DIR / f"{name}.json").write_text(json.dumps({
            "parent": "minecraft:item/generated",
            "textures": {"layer0": f"solarion:item/{name}"}
        }, indent=2) + "\n", encoding="utf-8")


def load_font(sz):
    for p in [r"C:\Windows\Fonts\meiryo.ttc", r"C:\Windows\Fonts\msgothic.ttc", r"C:\Windows\Fonts\YuGothM.ttc"]:
        if Path(p).exists():
            return ImageFont.truetype(p, sz)
    return ImageFont.load_default()


def hex_rgb(s):
    return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16))


def draw_sigil_top(style, size):
    w, h = size
    im = Image.new("RGBA", (w, h), (14, 15, 26, 255))
    d = ImageDraw.Draw(im, "RGBA")
    pal = [hex_rgb(c) for c in style["palette"]]
    sc = min(w, h) * 0.36
    def proj(x, y): return (w * 0.5 + x * sc, h * 0.54 - y * sc)

    piece_idx = 0
    for plane in reversed(style["planes"]):
        for part in plane["parts"]:
            col = pal[piece_idx % len(pal)]
            piece_idx += 1
            t = part["type"]
            r = part["radius"]
            ox = part.get("x", 0.0)
            oy = part.get("y", 0.0)
            lw = max(2, int(round(part.get("width", 0.012) * 240)))
            ph = math.radians(part.get("phase", 0.0))
            if t == "ring":
                pts = [proj(ox + math.cos(i * math.tau / 64) * r, oy + math.sin(i * math.tau / 64) * r) for i in range(65)]
                d.line(pts, fill=col + (242,), width=lw)
            elif t == "polygon":
                n = part["count"]
                pts = [proj(ox + math.cos(ph + i * math.tau / n) * r, oy + math.sin(ph + i * math.tau / n) * r) for i in range(n + 1)]
                d.line(pts, fill=col + (245,), width=lw)
            elif t == "star":
                n = part["count"]
                sk = part.get("skip", 2)
                for i in range(n):
                    a1 = ph + i * math.tau / n
                    a2 = ph + ((i + sk) % n) * math.tau / n
                    d.line([proj(math.cos(a1) * r, math.sin(a1) * r), proj(math.cos(a2) * r, math.sin(a2) * r)], fill=col + (245,), width=lw)
            elif t == "rays":
                n = part["count"]
                for i in range(n):
                    a = ph + i * math.tau / n
                    d.line([proj(math.cos(a) * 0.25, math.sin(a) * 0.25), proj(math.cos(a) * r, math.sin(a) * r)], fill=col + (220,), width=lw)
            elif t == "ticks":
                n = part["count"]
                for i in range(n):
                    a = ph + i * math.tau / n
                    d.line([proj(math.cos(a) * r * 0.90, math.sin(a) * r * 0.90), proj(math.cos(a) * r, math.sin(a) * r)], fill=col + (225,), width=max(1, lw - 1))
            elif t == "diamonds":
                n = part["count"]
                for i in range(n):
                    a = ph + i * math.tau / n
                    cx, cy = math.cos(a) * r, math.sin(a) * r
                    dr = 0.055
                    pts = [proj(cx, cy + dr), proj(cx + dr, cy), proj(cx, cy - dr), proj(cx - dr, cy), proj(cx, cy + dr)]
                    d.line(pts, fill=col + (245,), width=max(2, lw - 1))
            elif t in ("runes", "symbols"):
                n = part["count"]
                sz = part.get("size", 0.11) * 0.45
                for i in range(n):
                    a = ph + i * math.tau / n
                    cx, cy = math.cos(a) * r, math.sin(a) * r
                    d.line([proj(cx - sz, cy - sz * 0.5), proj(cx + sz, cy + sz * 0.5)], fill=col + (235,), width=2)
                    d.line([proj(cx, cy - sz), proj(cx, cy + sz)], fill=col + (235,), width=2)
            elif t == "bloom":
                n = part["count"]
                for i in range(n):
                    a = ph + i * math.tau / n
                    tx, ty = math.cos(a) * r, math.sin(a) * r
                    lx, ly = math.cos(a + 0.18) * r * 0.72, math.sin(a + 0.18) * r * 0.72
                    rx, ry = math.cos(a - 0.18) * r * 0.72, math.sin(a - 0.18) * r * 0.72
                    d.line([proj(lx, ly), proj(tx, ty), proj(rx, ry)], fill=col + (238,), width=lw)
            elif t == "point":
                cx, cy = proj(0, 0)
                rr = int(r * sc * 0.6)
                d.ellipse([cx - rr, cy - rr, cx + rr, cy + rr], fill=(255, 255, 255, 240))
    return im


def make_previews(blood_frames, walp_frames):
    f_t, f_l, f_s = load_font(22), load_font(16), load_font(14)

    # 1. Items + Animation + 3x3 Recipes preview
    sheet = Image.new("RGBA", (1180, 560), (14, 14, 24, 255))
    d = ImageDraw.Draw(sheet, "RGBA")
    d.text((24, 16), "ノスフェラトゥの純血 ＆ ワルプルギスの夜 — 2Dアニメ・レシピ", font=f_t, fill=(255, 232, 212, 255))

    cards = [
        ("ノスフェラトゥの純血 (素材)", "うねる血液のボール / 16f interpolate", blood_frames,
         [["小瓶", "小瓶", "小瓶"], ["宝石", "秩輝", "宝石"], ["小瓶", "小瓶", "小瓶"]],
         "深紅の宝石×2 / 深紅の小瓶×6 / 秩序の輝晶×1"),
        ("ワルプルギスの夜 (混沌・MP120)", "配下4体主色宝石のゴシックネックレス / 16f", walp_frames,
         [["", "純血", ""], ["翼", "鈴", "翼"], ["", "純血", ""]],
         "思い出の鈴×1 / ノスフェラトゥの純血×2 / 豪華な翼×2"),
    ]
    for i, (title, sub, frames, grid, mat_txt) in enumerate(cards):
        py = 62 + i * 240
        d.rounded_rectangle([24, py, 1156, py + 220], radius=10, fill=(24, 22, 38, 255), outline=(188, 72, 98, 200), width=2)
        d.text((42, py + 12), title, font=f_l, fill=(255, 240, 236, 255))
        d.text((42, py + 34), sub, font=f_s, fill=(214, 168, 192, 255))

        # Big 8x hero icon
        hero = frames[2].resize((128, 128), Image.Resampling.NEAREST)
        d.rectangle([42, py + 66, 174, py + 198], fill=(10, 8, 18, 255), outline=(128, 92, 122, 200))
        sheet.alpha_composite(hero, (44, py + 68))

        # 4-frame strip
        for k, fi in enumerate((0, 4, 8, 12)):
            fr = frames[fi].resize((64, 64), Image.Resampling.NEAREST)
            bx = 200 + k * 78
            by = py + 88
            d.rectangle([bx - 2, by - 2, bx + 66, by + 66], fill=(10, 8, 18, 255), outline=(96, 80, 112, 180))
            sheet.alpha_composite(fr, (bx, by))
            d.text((bx + 2, by + 68), f"f{fi}", font=f_s, fill=(176, 168, 198, 255))

        # 3x3 crafting grid
        gx0, gy0 = 560, py + 62
        cs = 44
        for r in range(3):
            for c in range(3):
                rx = gx0 + c * (cs + 4)
                ry = gy0 + r * (cs + 4)
                lbl = grid[r][c]
                fill = (48, 36, 56, 255) if lbl else (18, 16, 28, 255)
                d.rectangle([rx, ry, rx + cs, ry + cs], fill=fill, outline=(146, 126, 164, 210), width=1)
                if lbl:
                    d.text((rx + 7, ry + 13), lbl, font=f_s, fill=(255, 240, 224, 255))
        d.text((gx0 + 168, py + 112), "→", font=f_t, fill=(255, 220, 142, 255))
        res = frames[0].resize((56, 56), Image.Resampling.NEAREST)
        d.rectangle([gx0 + 206, py + 94, gx0 + 266, py + 154], fill=(12, 10, 22, 255), outline=(240, 196, 98, 220), width=2)
        sheet.alpha_composite(res, (gx0 + 208, py + 96))
        d.text((gx0 + 168, py + 168), mat_txt, font=f_s, fill=(214, 210, 232, 255))

    sheet.save(ART_OUT / "walpurgis_night_items_preview.png")
    sheet.save(BUILD_OUT / "walpurgis_night_items_preview.png")

    # 2. All 4 distinct summon magic circles side-by-side
    raw = json.loads(SIGILS.read_text(encoding="utf-8"))["styles"]
    csheet = Image.new("RGBA", (1420, 430), (10, 10, 20, 255))
    cd = ImageDraw.Draw(csheet, "RGBA")
    cd.text((24, 14), "ワルプルギスの夜 — 配下4体 召喚魔法陣＆出現エフェクト比較", font=f_t, fill=(255, 236, 220, 255))

    entries = [
        ("abyssal_demon_summon_circle", "アビサルデーモン", "赤い炎 / 五芒星＋双城郭陣", (255, 118, 62)),
        ("guapal_summon_circle", "グアパル", "紫のキラキラ / 九芒星＋三眼陣", (206, 134, 255)),
        ("agra_summon_circle", "アグラ", "赤いオーラ / 七芒星＋紅薔薇花弁陣", (255, 110, 138)),
        ("satarat_summon_circle", "サタラト（既存）", "黒い霧 / 思い出の鈴と同一", (255, 224, 92)),
    ]
    for i, (key, name, desc, accent) in enumerate(entries):
        px = 20 + i * 348
        py = 60
        im = draw_sigil_top(raw[key], (332, 344))
        csheet.paste(im, (px, py))
        cd.rectangle([px, py, px + 332, py + 344], outline=accent + (225,), width=2)
        cd.text((px + 12, py + 8), name, font=f_l, fill=accent + (255,))
        cd.text((px + 12, py + 29), desc, font=f_s, fill=(232, 232, 244, 255))

    csheet.save(ART_OUT / "walpurgis_night_sigils_preview.png")
    csheet.save(BUILD_OUT / "walpurgis_night_sigils_preview.png")


def main():
    blood = gen_nosferatu_pure_blood()
    walp = gen_walpurgis_night()
    write_models()
    make_previews(blood, walp)
    print("Generated Walpurgis Night art and previews in", ART_OUT)


if __name__ == "__main__":
    main()
