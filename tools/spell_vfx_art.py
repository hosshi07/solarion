"""Original fullbright spell ribbon and star flare textures."""
from pathlib import Path
from PIL import Image
import math

path = Path("src/main/resources/assets/solarion/textures/entity")
# Smooth across ribbon thickness. Constant length prevents visible seams between mesh segments.
ribbon = Image.new("RGBA", (32, 32))
for y in range(32):
    distance = abs((y + .5) / 16 - 1)
    alpha = round(255 * min(1, max(0, (1-distance)/.32)))
    for x in range(32):
        ribbon.putpixel((x,y),(255,255,255,alpha))
ribbon.save(path / "spell_ribbon.png")
flare = Image.new("RGBA", (64, 64))
for y in range(64):
    for x in range(64):
        a,b = abs((x+0.5-32)/32), abs((y+0.5-32)/32)
        core = max(0,1-math.hypot(a,b)*1.8)**2
        arms = max(0,1-min(a,b)*12)**2*max(0,1-max(a,b))**1.5
        flare.putpixel((x,y),(255,255,255,round(255*min(1,core+arms))))
flare.save(path / "spell_flare.png")

