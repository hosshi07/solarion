#!/usr/bin/env python3
"""Generate overhead schematic floorplan preview of the rebuilt Grand Ruined Shrine (~76x86)."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
PREV_BUILD = ROOT / "build/shrine_previews"
PREV_ART = Path(r"C:\Users\hosshi\.gemini\antigravity\brain\9d24963a-da7b-4077-93d2-353cf25f61cc\shrine_previews")
PREV_BUILD.mkdir(parents=True, exist_ok=True)
PREV_ART.mkdir(parents=True, exist_ok=True)


def load_font(sz: int):
    for fp in ("C:/Windows/Fonts/meiryo.ttc", "C:/Windows/Fonts/YuGothM.ttc", "C:/Windows/Fonts/arial.ttf"):
        if Path(fp).exists():
            try:
                return ImageFont.truetype(fp, sz)
            except OSError:
                pass
    return ImageFont.load_default()


def main():
    # World coordinates x ∈ [-38..+38] (77 wide), z ∈ [-26..+46] (73 deep)
    sc = 9
    ox, oz = 42, 32
    W, H = 980, 760
    img = Image.new("RGBA", (W, H), (14, 16, 26, 255))
    d = ImageDraw.Draw(img)
    ft = load_font(22)
    fs = load_font(13)
    fl = load_font(14)

    def px(x, z):
        return (int((x + ox) * sc), int((z + oz) * sc) + 56)

    def rect(x0, z0, x1, z1, fill, outline=None, w=1):
        a = px(x0, z0); b = px(x1, z1)
        d.rectangle([a[0], a[1], b[0], b[1]], fill=fill, outline=outline, width=w)

    d.text((22, 16), "荒れ果てた大社 — 全体配置図 (~76×86 / 穴ゼロ・大本殿完全密閉)", fill=(252, 236, 196, 255), font=ft)
    d.line([22, 48, W - 22, 48], fill=(192, 52, 52, 220), width=2)

    # Outer embankments / arenas
    rect(-36, -12, -14, 6, (72, 74, 78, 255), (120, 124, 128, 255))   # Oni wing
    rect(14, -12, 36, 6, (72, 74, 78, 255), (120, 124, 128, 255))     # Tengu wing
    rect(-20, -10, 20, 10, (98, 96, 94, 255), (132, 134, 138, 255))   # Inner raked gravel court
    rect(-18, -10, 18, 9, (112, 108, 104, 255))                       # Gravel fill
    rect(-3, -10, 3, 9, (76, 80, 86, 255))                            # Central stone axis
    rect(-18, -5, 18, -1, (76, 80, 86, 255))                          # Cross stone axis

    # Sacred Pond & Bridge (Kappa Sanctum)
    a, b = px(-15, 10), px(15, 20)
    d.ellipse([a[0], a[1], b[0], b[1]], fill=(38, 108, 148, 255), outline=(92, 120, 84, 255), width=3)
    rect(-2, 10, 2, 20, (82, 86, 92, 255), (168, 52, 48, 255))        # Stone bridge
    ka, kb = px(-3, 12), px(3, 18)
    d.ellipse([ka[0], ka[1], kb[0], kb[1]], fill=(88, 92, 98, 255), outline=(146, 178, 118, 255), width=2)

    # Grand Processional Avenue
    rect(-8, 21, 8, 43, (112, 108, 104, 255), (82, 84, 88, 255))
    rect(-2, 21, 2, 43, (78, 82, 88, 255))

    # Grand Main Hall (大本殿)
    rect(-11, -24, 11, -11, (38, 44, 62, 255), (168, 184, 212, 255), 2)
    rect(-4, -19, 4, -11, (82, 54, 38, 255), (206, 52, 46, 255), 2)   # Enclosed inner sanctum
    rect(-1, -11, 1, -11, (224, 48, 86, 255))                          # Framed 3x3 seal barrier

    # Side Halls (Oni / Tengu)
    rect(-26, -7, -20, 1, (44, 48, 66, 255), (204, 58, 48, 255), 2)
    rect(20, -7, 26, 1, (44, 48, 66, 255), (204, 58, 48, 255), 2)

    # Temizuya & Bell/Ema Hall
    rect(-19, 30, -11, 36, (44, 58, 78, 255), (128, 198, 232, 255), 2)
    rect(11, 30, 19, 36, (62, 48, 42, 255), (232, 188, 82, 255), 2)

    # Romon Gatehouse & Great First Torii
    rect(-9, 20, 9, 28, (46, 42, 62, 255), (208, 48, 42, 255), 2)
    rect(-2, 21, 2, 27, (92, 96, 102, 255))
    rect(-8, 41, 8, 43, (196, 42, 36, 255), (238, 196, 86, 255), 2)

    # Ruined Cloisters (4 corner brackets)
    for sx in (-16, 16):
        rect(sx - 1, -9, sx + 1, -6, (156, 38, 36, 220))
        rect(sx - 1, 2, sx + 1, 8, (156, 38, 36, 220))

    # Key Anchor Pins
    pins = [
        (0, -15, (255, 224, 78), "御宝函 (chest)"),
        (0, -7,  (255, 92, 112), "九尾の狐 (boss)"),
        (-15, -3, (238, 92, 72), "鬼"),
        (15, -3,  (124, 212, 255), "天狗"),
        (0, 15,   (98, 232, 168), "河童"),
        (-8, 5,   (248, 202, 98), "提灯"),
        (8, 5,    (248, 128, 148), "唐傘"),
        (0, 1,    (204, 208, 248), "一つ目"),
    ]
    for x, z, col, lbl in pins:
        cxp, czp = px(x, z)
        d.ellipse([cxp - 6, czp - 6, cxp + 6, czp + 6], fill=col + (255,), outline=(14, 14, 20, 255))
        d.text((cxp + 9, czp - 8), lbl, fill=(248, 242, 228, 255), font=fs)

    # Structure labels & legend on right
    d.text((px(-5, -26)[0], px(-5, -26)[1]), "大本殿 (17高・千木/鰹木)", fill=(252, 228, 178, 255), font=fl)
    d.text((px(-32, -10)[0], px(-32, -10)[1]), "鬼門社", fill=(252, 202, 188, 255), font=fl)
    d.text((px(21, -10)[0], px(21, -10)[1]), "風神堂", fill=(188, 232, 255, 255), font=fl)
    d.text((px(-6, 44)[0], px(-6, 44)[1]), "一の鳥居 (15幅×14高)", fill=(252, 208, 158, 255), font=fl)
    d.text((px(-19, 37)[0], px(-19, 37)[1]), "大手水舎", fill=(172, 228, 250, 255), font=fs)
    d.text((px(11, 37)[0], px(11, 37)[1]), "鐘楼・絵馬殿", fill=(248, 218, 138, 255), font=fs)
    d.text((px(10, 23)[0], px(10, 23)[1]), "二層楼門", fill=(248, 186, 178, 255), font=fs)

    img.save(PREV_BUILD / "shrine_grand_layout_preview.png")
    img.save(PREV_ART / "shrine_grand_layout_preview.png")
    print("Grand shrine layout preview generated.")


if __name__ == "__main__":
    main()
