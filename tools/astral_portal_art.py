"""Generate original pixel sprites for the wandering portal. Python 3, Pillow."""
from pathlib import Path
from math import sin, cos, atan2, hypot, exp, pi
from random import Random
from PIL import Image, ImageDraw
root=Path(__file__).resolve().parents[1]/'src/main/resources/assets/solarion/textures'
rng=Random(48039)
def spark(d,x,y,r,hue='#fff4ac'):
    d.polygon([(x,y-r),(x+1,y-1),(x+r,y),(x+1,y+1),(x,y+r),(x-1,y+1),(x-r,y),(x-1,y-1)],hue)
    d.point((x,y),'white')

def sprite(name,rows,palette):
    im=Image.new('RGBA',(16,16))
    for y,row in enumerate(rows):
        for x,ch in enumerate(row):
            if ch!='.': im.putpixel((x,y),(*bytes.fromhex(palette[int(ch)]),255))
    im.save(root/'item'/(name+'.png'))

sprite('stardust',[
'..........3.....',
'.....5...343....',
'..6.575...3...6.',
'.....5..2...5...',
'..3....242.575..',
'.343.5..2...5...',
'..3.575...3..2..',
'.....5...343....',
'...2..045030..5.',
'.5...06434220...',
'...00442465100..',
'..0645733542410.',
'.02435524132410.',
'.0122241221100..',
'..0011110000....',
'....0000........'],['241947','5834a4','9464e6','e895fd','fff3ff','ffc15c','66edff','ffffac'])
sprite('comet_shard',[
'............3..6',
'...........3..4.',
'.........2..34..',
'........2..34.3.',
'......5..334.2..',
'.....5..344.3...',
'.......34743..5.',
'.....0047440....',
'....07404320.3..',
'...0744033202...',
'..0644303210..5.',
'..064320210.....',
'..06321100..2...',
'.0631100........',
'.00000..........',
'................'],['15173c','40348b','715de0','41bafc','9efbff','fce28d','c591fe','ffffff'])
sprite('nebula_pearl',[
'..........5.....',
'.........575....',
'.....000005.....',
'...003444300..6.',
'..03477432210..6',
'..04774225210.6.',
'.0344323575266..',
'.0322322566210..',
'.0221126623310..',
'.0121662224310..',
'..166112344206..',
'.661223443210...',
'6..001222100....',
'6....00000...5..',
'............575.',
'.............5..'],['251537','4e217f','9950d8','4baff1','a4efff','fff5b7','efa549','ffffff'])

def byte(x):return max(0,min(255,round(x)))
for name in ['wandering_portal','portal_orbit','portal_spark']:
    n=128 if name!='portal_spark' else 32
    im=Image.new('RGBA',(n,n))
    for i in range(n):
        for j in range(n):
            x,y=(i+.5)*2/n-1,(j+.5)*2/n-1
            r=hypot(x,y)
            a=atan2(y,x)
            if name=='wandering_portal':
                swirl=a*3+8*r+sin(5*a+15*r)*.32
                dust=(.5+.5*cos(swirl))**4*(.4+.6*rng.random())
                halo=exp(-((r-.73)/.092)**2)
                rim=exp(-((r-.73)/.022)**2)
                glow=.22+.78*(.5+.5*sin(a*2+r))
                rgba=(11+dust*92+halo*(67+100*glow)+rim*146,8+dust*68+halo*(160-80*glow)+rim*148,38+dust*160+halo*196+rim*118,255 if r<.74 else 235*exp(-((r-.74)/.108)**2))
            elif name=='portal_orbit':
                arc=cos(a*4+3*r)
                delta=r-.81-.037*sin(a*4)
                ray=exp(-(delta/.018)**2)*(.62+.52*arc)
                ink=(abs(r-.927)<.009 and cos(a*16)>.35) or (abs(delta)<.01 and arc>-.74)
                rgba=(249 if ink else 117,212 if ink else 164,141 if ink else 255,246 if ink else 225*ray+78*exp(-(delta/.055)**2))
            else:
                rgba=(255,236,172,255*(exp(-r*4)+exp(-abs(x*y)*70)*(1-r)*1.6))
            im.putpixel((i,j),tuple(map(byte,rgba)))
    d=ImageDraw.Draw(im)
    if name=='wandering_portal':
        for i in range(105):
            x,y=rng.randrange(20,108),rng.randrange(20,108)
            if hypot(x-64,y-64)<41:
                if i%10==0:spark(d,x,y,3,'#a1edff')
                else:d.point((x,y),rng.choice(['#97ceff','#ffc8fd','#fff7bf']))
        spark(d,64,64,8)
    if name=='portal_orbit':
        for i in range(4):
            a=i*pi/2
            spark(d,round(64+52*cos(a)),round(64+52*sin(a)),6)
    im.save(root/'entity'/(name+'.png'))
