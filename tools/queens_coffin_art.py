"""Generate animated 2D icon, item model, and preview sheet for solarion:queens_coffin (女王の髪飾り棺)."""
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


def save_anim(name, frames, frametime=3, interpolate=True):
    w, h = frames[0].size
    sheet = Image.new("RGBA", (w, h * len(frames)), (0, 0, 0, 0))
    for i, f in enumerate(frames):
        sheet.paste(f, (0, i * h))
    sheet.save(TEX_ITEM / f"{name}.png")
    meta = {"animation": {"frametime": frametime, "interpolate": interpolate}}
    (TEX_ITEM / f"{name}.png.mcmeta").write_text(json.dumps(meta, indent=2) + "\n", encoding="utf-8")


def gen_queens_coffin():
    """16-frame 16x16 luxurious Gothic royal coffin with antique-gold filigree, wing flourishes, crimson velvet lid & rose crest."""
    # Crisp unmistakable royal hexagonal coffin silhouette (broader shoulders & flat bottom)
    widths = {
        0: 0,
        1: 3,
        2: 4,
        3: 5,
        4: 6,
        5: 6,
        6: 6,
        7: 5,
        8: 5,
        9: 5,
        10: 4,
        11: 4,
        12: 4,
        13: 3,
        14: 3,
        15: 0,
    }
    frames = []
    total = 16
    for f in range(total):
        ph = (f / total) * math.tau
        im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        px = im.load()

        def put(x, y, c):
            if 0 <= x < 16 and 0 <= y < 16:
                px[x, y] = c + (255,)

        shimmer = 0.5 + 0.5 * math.sin(ph)
        for y in range(1, 15):
            hw = widths[y]
            for x in range(16):
                dx = abs(x - 7.5)
                if dx > hw + 0.1:
                    continue
                is_edge = (y == 1 or y == 14 or dx >= hw - 0.55)
                is_trim = (y == 2 or y == 13 or (dx >= hw - 1.35 and dx < hw - 0.55))
                if is_edge:
                    # Obsidian-ebony lacquer outer rim
                    c = lerp_rgb((22, 14, 30), (46, 26, 56), shimmer * 0.45)
                elif is_trim:
                    # Antique royal gold filigree border with sweeping gleam
                    gleam = 0.5 + 0.5 * math.sin(ph - (x + y) * 0.45)
                    c = lerp_rgb((176, 134, 48), (255, 226, 132), gleam)
                else:
                    # Rich crimson velvet tufted lid interior
                    velv = 0.5 + 0.5 * math.sin(ph * 0.5 + y * 0.4)
                    c = lerp_rgb((88, 8, 24), (154, 18, 42), velv * 0.6 + (1.0 - dx / 5.0) * 0.4)
                put(x, y, c)

        # Gold clasp brackets flanking the coffin shoulders (keeps unmistakable coffin silhouette!)
        wing_c = lerp_rgb((186, 148, 62), (255, 228, 138), shimmer)
        wing_hi = (255, 246, 198)
        for (wx, wy, hi) in [
            (0, 4, True), (1, 4, False), (0, 5, False),
            (15, 4, True), (14, 4, False), (15, 5, False),
        ]:
            put(wx, wy, wing_hi if hi else wing_c)

        # Slender ornate gilded cross down the crimson velvet lid (y=7..12)
        for y in range(7, 13):
            put(7, y, lerp_rgb((194, 152, 64), (255, 228, 138), 0.5 + 0.5 * math.sin(ph + y * 0.5)))
        for x in (6, 8):
            put(x, 9, lerp_rgb((194, 152, 64), (255, 228, 138), shimmer))

        # Signature Elisabeth crimson rose hair-ornament crest perched on the head of the coffin (y=3..6)
        rose_pulse = 0.5 + 0.5 * math.sin(ph * 2.0)
        rose_dark = (118, 6, 26)
        rose_mid = lerp_rgb((198, 18, 52), (242, 42, 78), rose_pulse)
        rose_hi = (255, 168, 188)
        for rx, ry, col in [
            (7, 3, rose_mid), (8, 3, rose_mid),
            (6, 4, rose_dark), (7, 4, rose_hi), (8, 4, rose_mid), (9, 4, rose_dark),
            (6, 5, rose_mid), (7, 5, rose_mid), (8, 5, rose_hi), (9, 5, rose_dark),
            (7, 6, rose_dark), (8, 6, rose_mid),
        ]:
            put(rx, ry, col)

        # Floating violet-crimson royal aura sparkle pips around top edge
        pip_phase = f % 4
        pip_coords = [(3, 1), (12, 1), (2, 10), (13, 10)]
        px0, py0 = pip_coords[pip_phase]
        if im.getpixel((px0, py0))[3] == 0:
            im.putpixel((px0, py0), (222, 108, 255, 220))

        frames.append(im)

    save_anim("queens_coffin", frames, frametime=3, interpolate=True)
    return frames


def write_model():
    (IM_DIR / "queens_coffin.json").write_text(json.dumps({
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "solarion:item/queens_coffin"}
    }, indent=2) + "\n", encoding="utf-8")


def load_font(sz):
    for p in [r"C:\Windows\Fonts\meiryo.ttc", r"C:\Windows\Fonts\msgothic.ttc", r"C:\Windows\Fonts\YuGothM.ttc"]:
        if Path(p).exists():
            return ImageFont.truetype(p, sz)
    return ImageFont.load_default()


def hex_rgb(s):
    return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16))


def draw_sigil_and_rift(style, size):
    w, h = size
    im = Image.new("RGBA", (w, h), (12, 10, 22, 255))
    d = ImageDraw.Draw(im, "RGBA")
    pal = [hex_rgb(c) for c in style["palette"]]

    def proj(x, y, z):
        sc = min(w, h) * 0.34
        return (w * 0.5 + x * sc, h * 0.28 - y * sc * 0.34 - z * 0.24 * sc * 1.1)

    # 1) Spatial rift glowing crack hanging vertically under the sky sigil
    cx, cy = w * 0.5, h * 0.56
    overlay = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    od = ImageDraw.Draw(overlay, "RGBA")
    od.ellipse([cx - 64, cy - 10, cx + 64, cy + 10], fill=(182, 58, 255, 85))
    od.polygon([(cx, cy - 86), (cx + 28, cy), (cx, cy + 92), (cx - 28, cy)], fill=(196, 72, 255, 200))
    od.polygon([(cx, cy - 78), (cx + 18, cy), (cx, cy + 82), (cx - 18, cy)], fill=(255, 28, 72, 235))
    od.polygon([(cx, cy - 66), (cx + 10, cy), (cx, cy + 70), (cx - 10, cy)], fill=(18, 4, 30, 255))
    # Jagged crack sparks
    od.line([(cx - 16, cy - 22), (cx - 56, cy - 38)], fill=(255, 165, 224, 210), width=3)
    od.line([(cx + 16, cy + 20), (cx + 58, cy + 36)], fill=(255, 165, 224, 210), width=3)
    od.line([(cx - 14, cy + 26), (cx - 48, cy + 44)], fill=(196, 72, 255, 200), width=2)
    od.line([(cx + 14, cy - 24), (cx + 52, cy - 42)], fill=(196, 72, 255, 200), width=2)
    im.alpha_composite(overlay)

    # 2) Sky magic circle rendered overhead
    d = ImageDraw.Draw(im, "RGBA")
    idx = 0
    for plane in reversed(style["planes"]):
        pz = plane["z"]
        for part in plane["parts"]:
            col = pal[idx % len(pal)]
            idx += 1
            t = part["type"]
            r = part["radius"]
            lw = max(2, int(round(part.get("width", 0.012) * 230)))
            ph = math.radians(part.get("phase", 0.0))
            if t == "ring":
                pts = [proj(math.cos(i * math.tau / 64) * r, math.sin(i * math.tau / 64) * r, pz) for i in range(65)]
                d.line(pts, fill=col + (242,), width=lw)
            elif t == "polygon":
                n = part["count"]
                pts = [proj(math.cos(ph + i * math.tau / n) * r, math.sin(ph + i * math.tau / n) * r, pz) for i in range(n + 1)]
                d.line(pts, fill=col + (245,), width=lw)
            elif t == "star":
                n = part["count"]
                sk = part.get("skip", 3)
                for i in range(n):
                    a1, a2 = ph + i * math.tau / n, ph + ((i + sk) % n) * math.tau / n
                    d.line([proj(math.cos(a1) * r, math.sin(a1) * r, pz), proj(math.cos(a2) * r, math.sin(a2) * r, pz)], fill=col + (245,), width=lw)
            elif t == "bloom":
                n = part["count"]
                for i in range(n):
                    a = ph + i * math.tau / n
                    d.line([proj(math.cos(a + 0.2) * r * 0.72, math.sin(a + 0.2) * r * 0.72, pz),
                            proj(math.cos(a) * r, math.sin(a) * r, pz),
                            proj(math.cos(a - 0.2) * r * 0.72, math.sin(a - 0.2) * r * 0.72, pz)], fill=col + (235,), width=lw)
            elif t == "ticks":
                n = part["count"]
                for i in range(n):
                    a = ph + i * math.tau / n
                    d.line([proj(math.cos(a) * r * 0.9, math.sin(a) * r * 0.9, pz), proj(math.cos(a) * r, math.sin(a) * r, pz)], fill=col + (225,), width=2)
    return im


def make_preview(frames):
    f_t, f_l, f_s = load_font(22), load_font(16), load_font(14)
    sheet = Image.new("RGBA", (1180, 440), (14, 12, 24, 255))
    d = ImageDraw.Draw(sheet, "RGBA")
    d.text((24, 14), "女王の髪飾り棺 (solarion:queens_coffin) — 2Dアニメ・レシピ・上空魔法陣＆空間の亀裂", font=f_t, fill=(255, 232, 224, 255))

    # Left card: Hero icon + 4 frames + 3x3 recipe
    d.rounded_rectangle([24, 58, 760, 412], radius=10, fill=(24, 20, 38, 255), outline=(212, 74, 108, 210), width=2)
    d.text((42, 70), "混沌属性・消費MP150・CTなし（ボス性能そのまま・HPバー非表示）", font=f_l, fill=(255, 224, 198, 255))
    hero = frames[2].resize((144, 144), Image.Resampling.NEAREST)
    d.rectangle([42, 104, 190, 252], fill=(10, 8, 18, 255), outline=(146, 98, 126, 200))
    sheet.alpha_composite(hero, (44, 106))

    for k, fi in enumerate((0, 4, 8, 12)):
        fr = frames[fi].resize((68, 68), Image.Resampling.NEAREST)
        bx = 42 + k * 78
        by = 282
        d.rectangle([bx - 2, by - 2, bx + 70, by + 70], fill=(10, 8, 18, 255), outline=(96, 78, 112, 180))
        sheet.alpha_composite(fr, (bx, by))
        d.text((bx + 2, by + 72), f"f{fi}", font=f_s, fill=(182, 170, 202, 255))

    grid = [["", "翼", ""], ["純血", "心臓", "純血"], ["", "宝珠", ""]]
    gx0, gy0 = 408, 116
    cs = 52
    for r in range(3):
        for c in range(3):
            rx = gx0 + c * (cs + 5)
            ry = gy0 + r * (cs + 5)
            lbl = grid[r][c]
            d.rectangle([rx, ry, rx + cs, ry + cs], fill=(50, 34, 58, 255) if lbl else (18, 16, 28, 255),
                        outline=(158, 128, 168, 210))
            if lbl:
                d.text((rx + 8, ry + 17), lbl, font=f_s, fill=(255, 240, 224, 255))
    d.text((gx0 + 188, gy0 + 68), "→", font=f_t, fill=(255, 220, 142, 255))
    res = frames[0].resize((64, 64), Image.Resampling.NEAREST)
    d.rectangle([gx0 + 228, gy0 + 50, gx0 + 296, gy0 + 118], fill=(12, 10, 22, 255), outline=(244, 198, 98, 220), width=2)
    sheet.alpha_composite(res, (gx0 + 230, gy0 + 52))
    d.text((gx0 - 36, gy0 + 188), "翼×1 / 純血×2 / 心臓×1 / 宝珠×1", font=f_s, fill=(216, 206, 232, 255))

    # Right card: sky sigil + vertical spatial rift mockup
    style = json.loads(SIGILS.read_text(encoding="utf-8"))["styles"]["queens_coffin_summon_circle"]
    rig = draw_sigil_and_rift(style, (382, 354))
    sheet.paste(rig, (776, 58))
    d.rectangle([776, 58, 1158, 412], outline=(196, 98, 255, 225), width=2)
    d.text((788, 68), "上空魔法陣 → 空間の亀裂 → 降臨", font=f_l, fill=(246, 216, 255, 255))

    sheet.save(ART_OUT / "queens_coffin_preview.png")
    sheet.save(BUILD_OUT / "queens_coffin_preview.png")


def main():
    frames = gen_queens_coffin()
    write_model()
    make_preview(frames)
    print("Generated Queen's Coffin art and preview in", ART_OUT)


if __name__ == "__main__":
    main()
