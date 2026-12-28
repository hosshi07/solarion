"""Generate the temporary 32px evolution reset and revival tokens. No external assets."""
from pathlib import Path
from PIL import Image, ImageDraw
import math

OUT = Path(__file__).resolve().parents[1]/'src/main/resources/assets/solarion/textures/item'
palette = [
 ('renewal_dew','#21e2c7',[(15,6),(10,15),(10,19),(14,22),(18,22),(22,18),(21,14),(16,6)]),
 ('bloom_return','#ff83bc',[(16,23),(16,16),(8,12),(13,12),(16,7),(19,12),(24,12),(16,16)]),
 ('geode_return','#63d4ff',[(16,6),(10,13),(16,24),(22,13),(16,6),(16,24)]),
 ('heaven_return','#ffe16e',[(16,23),(16,12),(10,16),(7,10),(16,14),(25,10),(22,16),(16,12),(16,7)]),
 ('astral_return','#9676ff',[(16,6),(18,13),(24,15),(18,17),(16,24),(14,17),(8,15),(14,13),(16,6)]),
 ('shrine_return','#fb4761',[(9,10),(23,10),(20,10),(20,22),(20,15),(12,15),(12,22),(12,10)]),
 ('forge_return_one','#ff984a',[(16,8),(11,14),(16,11),(16,22),(12,22),(20,22)]),
 ('forge_return_two','#5ae0f7',[(10,10),(22,10),(19,10),(19,21),(13,21),(13,10),(13,21),(10,21),(22,21)]),
 ('furnace_return','#ff4529',[(16,22),(9,16),(11,10),(16,13),(21,10),(23,16),(16,22),(16,13)])]
for i,(name,color,shape) in enumerate(palette):
    image=Image.new('RGBA',(32,32))
    d=ImageDraw.Draw(image)
    def ring(r,n=8,offset=0):
        return [(round(16+r*math.sin(2*math.pi*k/n+offset)),round(15-r*math.cos(2*math.pi*k/n+offset))) for k in range(n)]
    d.polygon(ring(15),fill='#211633',outline='#160b20')
    d.polygon(ring(14),fill='#a75539')
    d.polygon(ring(13),fill='#ffe49a')
    d.polygon(ring(12),fill='#30213e')
    d.polygon(ring(10),fill='#160f2d',outline=color)
    for x,y in ring(13,4):
        d.polygon([(x,y-2),(x+2,y),(x,y+2),(x-2,y)],fill=color,outline='#653744')
        d.point((x,y-1),'#ffffff')
    for x,y in ring(11,8,.39): d.point((x,y),'#fece89')
    d.line(shape,fill=color,width=3,joint='curve')
    d.line(shape,fill='#fff7d9',width=1)
    d.line((5,5,9,5),fill='#ffebad')
    d.line((7,3,7,7),fill='white')
    image.save(OUT/(name+'.png'))
