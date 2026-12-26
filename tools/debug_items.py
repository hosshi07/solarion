"""Original 16px test icons. Regenerate with Python and Pillow."""
from PIL import Image,ImageDraw
from pathlib import Path
out=Path(__file__).resolve().parents[1]/'src/main/resources/assets/solarion/textures/item'
ink='#251236'
im=Image.new('RGBA',(16,16))
d=ImageDraw.Draw(im)
d.line((1,14,11,4),ink,4)
d.line((1,14,11,4),'#bb6488',2)
for i in (2,6,8):d.line((i-1,14-i,i+1,16-i),'#ffcf65')
d.ellipse((6,0,15,9),'#551749',ink)
d.ellipse((7,1,14,8),outline='#ff347e')
d.line((10,0,10,9),'#ffd078')
d.line((6,5,15,5),'#ffd078')
d.rectangle((10,4,11,5),'white')
im.save(out/'debug_wand.png')
im=Image.new('RGBA',(16,16))
d=ImageDraw.Draw(im)
for k,c in enumerate((ink,'#ead279','#413095','#108eda','#53efff')):
    d.polygon([(7,k),(15-k,7),(8,15-k),(k,8)],c)
for x in [2,7]:
    d.ellipse((x,5,x+6,10),ink,'#fcffff')
d.point((7,7),'white')
im.save(out/'debug_core.png')
