"""Original pixel art for the cave boss. Run with Pillow; no external assets."""
from pathlib import Path
from PIL import Image,ImageDraw
from random import Random
from math import sin
root=Path(__file__).resolve().parents[1]/'src/main/resources/assets/solarion/textures'
rng=Random(1729)
def save(im,name):
    p=root/(name+'.png')
    p.parent.mkdir(exist_ok=True,parents=True)
    im.save(p)

skin=Image.new('RGB',(256,192))
for i,rgb in enumerate([(77,71,114),(38,33,62),(149,150,193),(125,53,207),(208,108,255),(252,224,255)]):
    x0=i%2*128;y0=i//2*64
    for x in range(128):
        for y in range(64):
            t=rng.uniform(.91,1.05)
            if i<3:
                t+=.07*sin(.39*y+.3*x)+.04*sin(y*.2)
                if (y+int(2*sin(x*.38)))%11==0:t-=.17
                if ((x+int(y*.27))%13==0 and y%11<6):t-=.23
            else:
                t+=.13*sin(x*1.11)+.18*sin((x+y)*.46)
                if (x+y)%13==0:t+=.4
            skin.putpixel((x0+x,y0+y),tuple(min(255,int(c*t)) for c in rgb))
draw=ImageDraw.Draw(skin)
for i in range(130):
    x=rng.randrange(125);y=rng.randrange(62)
    draw.line((x,y,x+2,y+1),'#a879ef')
save(skin,'entity/crystal_golem')

def crystal(d,x,y,w,h):
    d.polygon([(x,y-h),(x+w,y),(x,y+h),(x-w,y)],'#7634be','#f1bcff')
    d.polygon([(x,y-h+1),(x,y+2),(x-w+1,y)],'#f7ecff')
    d.line((x-w+1,y,x,y+1,x+w-1,y),'#88e8ff')
    d.line((x,y+1,x,y+h-1),'#c382ff')
hud='gui/boss/crystal/'
bar=Image.new('RGBA',(192,10))
for x in range(192):
    for y in range(10):
        t=1.3-y*.066+.12*sin(x*.15+y*.7)+.1*sin(x*.43+y*.4)
        bar.putpixel((x,y),tuple(min(255,int(v*t)) for v in (161,74,238))+(255,))
draw=ImageDraw.Draw(bar)
draw.line((0,1,191,1),'#ffdfff')
for x in range(16,192,32):draw.line((x,7,x+6,2),'#ffcaff')
save(bar,hud+'vein')
tips=Image.new('RGBA',(80,40))
draw=ImageDraw.Draw(tips)
for s in [1,-1]:
    x=20 if s==1 else 60
    for j in [1,-1]:
        draw.polygon([(x+17*s,20),(x-14*s,20+j*16),(x-8*s,20+j*3)],'#421968','#adc7ff')
        draw.line((x+15*s,20,x-8*s,20+j*9),'#da82ff',3)
    crystal(draw,x,20,9,19)
save(tips,hud+'shards')
im=Image.new('RGBA',(28,13))
crystal(ImageDraw.Draw(im),14,6,12,6)
save(im,hud+'star')
im=Image.new('RGBA',(32,32))
draw=ImageDraw.Draw(im)
for r in range(14,3,-1):
    draw.ellipse((16-r,16-r,16+r,16+r),(143,45,255,10*(15-r)))
crystal(draw,16,16,7,15)
save(im,'particle/crystal_resonance')
