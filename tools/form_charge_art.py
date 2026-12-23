"""Animated full-charge glints for the original star mantle item."""
from pathlib import Path
from PIL import Image, ImageDraw

path = Path("src/main/resources/assets/solarion/textures/item/star_mantle_charge.png")
sheet = Image.new("RGBA", (16, 16 * 4))
for index in range(4):
    frame = Image.new("RGBA", (16, 16))
    draw = ImageDraw.Draw(frame)
    for x, y, strength in [(7, 5, 3), (3, 8, 1), (12, 9, 1)]:
        intensity = (index + x) % 4
        tint = (255, 238, 155, 120 + intensity * 38)
        draw.point((x, y), (255, 255, 230, 255))
        if strength > 1 or intensity >= 2:
            draw.line((x-1, y, x+1, y), fill=tint)
            draw.line((x, y-1, x, y+1), fill=tint)
            draw.point((x, y), (255, 255, 230, 255))
    sheet.paste(frame, (0, index * 16))
sheet.save(path)

