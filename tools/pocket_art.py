"""Pixel tiles and two-prism key for the personal pocket dimension."""
from pathlib import Path
from random import Random
from PIL import Image, ImageDraw
import math
import json

assets = Path("src/main/resources/assets/solarion")
def model(name, obj):
    (assets/(name+'.json')).write_text(json.dumps(obj,indent=2)+'\n',encoding='utf8')

ink='#0c0b20'
gold='#dda452'
shine='#ffeda2'
violet='#ac76ff'
cyan='#70f7ff'
def star(d,x,y,c):
    d.line((x-1,y,x+1,y),fill=c)
    d.line((x,y-2,x,y+2),fill=c)
    d.point((x,y),fill='#ffffff')

# A lightly tinted glass tile with fine bevels. The luminous frame spans all nine tiles.
glass=Image.new('RGBA',(64,64),(93,152,231,40))
g=ImageDraw.Draw(glass)
g.rectangle((0,0,63,63),outline=(152,228,255,86))
g.line((1,62,1,1,62,1),fill=(202,249,255,62))
for x,y in [(0,0),(63,0),(0,63),(63,63)]:
    g.polygon([(x,y),(x+(4 if x==0 else -4),y),(x,y+(4 if y==0 else -4))],fill=(179,247,255,142))
glass.save(assets/'textures/block/pocket_floor.png')

# One continuous frame with four prism inlays and soft falloff towards the centre.
n=384
frame=Image.new('RGBA',(n,n))
for i in range(4):
    f=ImageDraw.Draw(frame)
    for y in range(32):
        f.line((y,y,n-y-1,y),fill=(85,198,255,round(125*math.exp(-y/8))))
    f.line((0,0,n-1,0),fill='#a0ccff',width=2)
    f.line((2,2,n-3,2),fill='#d8ffff',width=2)
    f.line((8,8,n-9,8),fill=(160,130,255,156))
    for x in [64,192,320]:
        f.polygon([(x-15,4),(x,17),(x+15,4)],fill='#493d94',outline=cyan)
        f.polygon([(x,2),(x-6,8),(x,14),(x+6,8)],fill=cyan,outline=shine)
        f.line((x,5,x,11),fill='white')
    for x in [128,256]:
        f.line((x,3,x,14),fill=shine,width=2)
    frame=frame.transpose(Image.Transpose.ROTATE_90)
f=ImageDraw.Draw(frame)
for x,y in [(13,13),(370,13),(13,370),(370,370)]:
    f.polygon([(x,y-12),(x+12,y),(x,y+12),(x-12,y)],fill='#645cb4',outline=shine,width=2)
    f.polygon([(x,y-7),(x+5,y),(x,y+7),(x-5,y)],fill=cyan)
    star(f,x,y,shine)
frame.save(assets/'textures/environment/pocket_rim.png')

for name in ['pocket_wall','pocket_seal']:
    im=Image.new('RGB',(32,32))
    d=ImageDraw.Draw(im)
    rng=Random(824)
    for y in range(32):
        for x in range(32):
            t=math.sin(x*.12+y*.18)+math.cos(y*.26-x*.17)+rng.uniform(-.4,.4)
            k=round(t*2)
            im.putpixel((x,y),(33+k*2,22+k,70+k*4))
    d.rectangle((0,0,31,31),outline=ink)
    d.rectangle((1,1,30,30),outline='#53467e')
    for x,y in [(0,0),(31,0),(0,31),(31,31)]:
        s=1 if x==0 else -1
        t=1 if y==0 else -1
        d.line((x,y+t*6,x+s*6,y),fill='#78536a')
        d.line((x,y+t*3,x+s*3,y),fill=gold)
        d.point((x+s*2,y+t*2),shine)
        d.point((x+s*4,y+t*4),violet)
    for _ in range(43):
        d.point((rng.randrange(3,29),rng.randrange(3,29)),rng.choice(['#58468b','#847bbe','#6c64ac']))
    star(d,8,10,'#9bd4ff')
    star(d,24,21,'#c9a1ff')
    if name=='pocket_seal':
        # Diffuse backlight only. The crystal and its orbiting glyphs are drawn in 3D.
        im=Image.new('RGBA',(128,128))
        for y in range(128):
            for x in range(128):
                r=math.hypot(x-63.5,y-63.5)/64
                glow=math.exp(-6*r*r)
                alpha=round((106*glow+42*math.exp(-60*(r-.69)**2))*min(1,(1-r)*9)) if r<1 else 0
                im.putpixel((x,y),(90,round(52+122*glow),255,alpha))
    im.save(assets/f'textures/block/{name}.png')
    model('blockstates/'+name,{'variants':{'':{'model':'solarion:block/'+name}}})
    # Only the walkable surface and the floating return emblem face the interior.
    faces={'up':{'texture':'#top','cullface':'up','forge_data':{'block_light':15,'sky_light':15}}} if name=='pocket_wall' else {
        'south':{'texture':'#side','cullface':'south','forge_data':{'block_light':15,'sky_light':15}}}
    model('models/block/'+name,{'parent':'minecraft:block/block','render_type':'minecraft:translucent',
        'textures':{'particle':'solarion:block/'+name,'side':'solarion:block/'+name,'top':'solarion:block/pocket_floor'},
        'elements':[{'from':[0,0,0],'to':[16,16,16],'faces':faces}]})

im=Image.new('RGBA',(32,32))
d=ImageDraw.Draw(im)
for w,c in [(6,ink),(4,'#9d5a38'),(2,shine)]:
    d.line((4,27,19,12),fill=c,width=w)
    d.line((5,26,9,30),fill=c,width=w)
    d.line((9,22,12,25),fill=c,width=w)
d.ellipse((12,2,29,19),fill=ink,outline=gold,width=2)
d.ellipse((15,5,26,16),outline=shine)
for x,y,c in [(15,5,cyan),(26,16,violet)]:
    d.polygon([(x,y-5),(x+3,y),(x,y+5),(x-3,y)],fill=c,outline=ink)
    d.line((x-1,y,x,y-2),fill='white')
star(d,21,10,shine)
star(d,6,14,violet)
star(d,19,24,cyan)
im.save(assets/'textures/item/pocket_key.png')
model('models/item/pocket_key',{'parent':'minecraft:item/handheld','textures':{'layer0':'solarion:item/pocket_key'}})

