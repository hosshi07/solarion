"""Generate chalk-and-gold celestial boss bar textures for Archangel (solarion:archangel).

Outputs:
  src/main/resources/assets/solarion/textures/gui/boss/law/wings.png  (80x40)
  src/main/resources/assets/solarion/textures/gui/boss/law/halo.png   (28x13)
  src/main/resources/assets/solarion/textures/gui/boss/law/light.png  (192x10)
"""
from pathlib import Path
from PIL import Image, ImageDraw
import math

OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/solarion/textures/gui/boss/law"
OUT.mkdir(parents=True, exist_ok=True)

# 1. ends (80x40): left 40x40 chalk-gold wing finial, right 40x40 mirrored finial
wings = Image.new("RGBA", (80, 40), (0, 0, 0, 0))
wd = ImageDraw.Draw(wings)

def draw_left_wing(im):
    d = ImageDraw.Draw(im)
    # Outer gold filigree rim + layered chalk-white feather blades
    feathers = [
        [(39, 17), (8, 5), (2, 7), (10, 12), (39, 20)],
        [(39, 19), (12, 13), (6, 16), (16, 19), (39, 22)],
        [(39, 21), (15, 22), (10, 25), (20, 26), (39, 24)],
        [(39, 23), (20, 29), (16, 33), (26, 31), (39, 26)],
    ]
    shades = [(242, 240, 232, 255), (225, 222, 214, 255), (208, 204, 194, 255), (188, 184, 174, 255)]
    for poly, col in zip(feathers, shades):
        d.polygon(poly, fill=col, outline=(196, 152, 52, 255))
    # Inner cyan jewel crest near bar attach point
    d.polygon([(35, 16), (31, 20), (35, 24), (39, 20)], fill=(120, 225, 255, 255), outline=(250, 218, 118, 255))
    d.point((35, 19), fill=(255, 255, 255, 255))
    # Top and bottom gold frame horn
    d.line([(39, 14), (30, 11), (22, 10)], fill=(250, 214, 105, 255), width=1)
    d.line([(39, 26), (32, 30), (26, 33)], fill=(196, 152, 52, 255), width=1)

left_w = Image.new("RGBA", (40, 40), (0, 0, 0, 0))
draw_left_wing(left_w)
wings.paste(left_w, (0, 0))
wings.paste(left_w.transpose(Image.FLIP_LEFT_RIGHT), (40, 0))
wings.save(OUT / "wings.png")

# 2. center (28x13): hollow golden halo crest with radiant cyan diamond core
halo = Image.new("RGBA", (28, 13), (0, 0, 0, 0))
hd = ImageDraw.Draw(halo)
hd.ellipse([4, 0, 23, 12], outline=(245, 206, 92, 255), width=2)
hd.ellipse([6, 2, 21, 10], outline=(255, 248, 204, 255), width=1)
hd.polygon([(14, 1), (18, 6), (14, 11), (10, 6)], fill=(132, 232, 255, 255), outline=(255, 228, 122, 255))
hd.polygon([(14, 3), (16, 6), (14, 9), (12, 6)], fill=(255, 255, 255, 255))
hd.line([(0, 6), (5, 6)], fill=(245, 206, 92, 255))
hd.line([(22, 6), (27, 6)], fill=(245, 206, 92, 255))
halo.save(OUT / "halo.png")

# 3. fill (192x10): radiant gold-chalk flowing light strip
fill = Image.new("RGBA", (192, 10), (0, 0, 0, 0))
for x in range(192):
    w = 0.5 + 0.5 * math.sin(x * math.tau / 48.0)
    w2 = 0.5 + 0.5 * math.cos(x * math.tau / 24.0 + 0.8)
    for y in range(10):
        dy = abs(y - 4.5) / 4.5
        if dy < 0.35:
            r = int(252)
            g = int(244 - 22 * w2)
            b = int(196 + 48 * w)
        elif dy < 0.72:
            r = int(244 - 18 * dy + 10 * w)
            g = int(198 - 28 * dy + 24 * w)
            b = int(78 + 42 * w)
        else:
            r = int(188 + 20 * w)
            g = int(136 + 18 * w2)
            b = int(38 + 22 * w)
        fill.putpixel((x, y), (min(255, r), min(255, g), min(255, b), 255))
fill.save(OUT / "light.png")
print("Generated law boss bar textures at", OUT)
