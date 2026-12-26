"""Original placeholder pixel art for the two boss HUD themes. Python 3 + Pillow."""
from pathlib import Path
from PIL import Image, ImageDraw
import math

base=Path(__file__).resolve().parents[1]/'src/main/resources/assets/solarion/textures/gui/boss'
for queen in [False,True]:
    root=base/('queen' if queen else 'bloom')
    root.mkdir(exist_ok=True,parents=True)
    dark='#1d0a22' if queen else '#102633'
    mid='#6d1834' if queen else '#18735b'
    bright='#ff3456' if queen else '#66f1ae'
    pearl='#ffc3b7' if queen else '#f5ffb2'
    gold='#edb95d'
    bronze='#925231' if queen else '#956535'
    def start(w,h):
        global im,d
        im=Image.new('RGBA',(w,h))
        d=ImageDraw.Draw(im)
    def save(n): im.save(root/(n+'.png'))
    def stone(x,y,r,c):
        d.polygon([(x,y-r),(x+r,y),(x,y+r),(x-r,y)],c,dark)
        d.line([(x-r+1,y),(x,y-r+1)],pearl)
    def flower(x,y):
        for k in range(6):
            a=k*math.pi/3
            u=x+round(math.cos(a)*4)
            v=y+round(math.sin(a)*4)
            d.ellipse((u-3,v-3,u+3,v+3),mid if queen else '#f790b7',dark)
            d.ellipse((u-2,v-2,u+1,v+1),bright if queen else '#ffdcbd')
        stone(x,y,4,'#e21342' if queen else gold)
    start(260,40)
    d.polygon([(48,13),(60,12),(70,1),(190,1),(200,12),(212,13),(130,25)],dark,bronze)
    for j,c in enumerate((dark,bronze,gold,dark)):
        d.rectangle((27+j,13+j,232-j,30-j),outline=c)
    d.rectangle((30,16,229,27),'#1f0d1c' if queen else '#0c252a')
    for side in (1,-1):
        def line(pts,c):
            d.line([(x if side==1 else 259-x,y) for x,y in pts],c)
        line([(28,14),(46,9),(56,11),(61,9),(68,13)],gold)
        line([(32,31),(46,34),(72,30),(88,31),(112,34),(129,31)],bronze)
        line([(32,32),(46,35),(72,31)],gold)
        for i in range(3):
            stone(44+7*i if side==1 else 215-7*i,10,2,bright)
        for x in range(40,118,10):
            line([(x,30),(x+2,32),(x+4,30)],gold)
    save('frame')
    start(40,40)
    if queen:
        d.polygon([(33,24),(24,11),(17,8),(1,1),(6,12),(5,21),(13,17),(18,24),(23,21),(29,30)],mid,dark)
        for pts in [[(3,4),(11,10),(19,12),(30,22)],[(4,4),(9,13),(6,19)],[(11,9),(17,14),(18,22)]]:
            d.line(pts,'#d83c53',2)
            d.line([(x,y-1) for x,y in pts],dark)
        for x in [18,29,34]:
            d.polygon([(x-3,24),(x+2,24),(x,38 if x==29 else 33)],pearl,bronze)
    else:
        for poly in [[(27,22),(15,18),(5,10),(2,1),(14,5),(22,11)],[(26,23),(10,14),(1,16),(7,23),(18,26)],[(24,24),(12,24),(9,32),(18,31)]]:
            d.polygon(poly,mid,dark)
            d.line(poly[:3],gold)
        d.line([(5,5),(14,9),(22,18)],bright,2)
        d.line([(5,18),(14,20),(21,24)],'#80dce8',2)
        d.line([(32,23),(27,36),(18,34),(14,38)],mid,2)
    d.line([(14,4),(26,9),(34,20),(27,30)],gold)
    d.line([(15,4),(27,9),(35,20),(28,30)],bronze)
    flower(25,21)
    stone(35,22,4,bright)
    left=im
    start(80,40)
    im.paste(left)
    im.paste(left.transpose(Image.Transpose.FLIP_LEFT_RIGHT),(40,0))
    save('wings')
    start(28,13)
    d.polygon([(0,1),(27,1),(14,12)],mid,gold)
    if queen:
        d.ellipse((8,0,19,11),gold,dark)
        d.ellipse((11,0,19,8),mid)
        stone(15,5,3,bright)
    else:flower(14,5)
    save('moon' if queen else 'flower')
    start(192,10)
    for x in range(192):
        for y in range(10):
            b=[.25,.95,.78,.6,.5,.4,.3,.22,.35,.2][y]+.09*math.sin(.31*x-.6*y)+.09*math.cos(.12*x+.2*y)
            c=(min(255,int(130+165*b)),max(0,int(8+60*b)),int(38+59*b)) if queen else (int(15+91*b),int(80+140*b),int(55+115*b))
            d.point((x,y),c)
    for i in range(6,192,14):
        d.line([(i,7),(i+4,3),(i+7,3)],bright)
    save('blood' if queen else 'sap')
    start(260,40)
    for y in [14,29]:
        d.line((31,y,228,y),bright,2)
        d.line((36,y,223,y),pearl)
    for x,y in [(25,21),(234,21),(130,32)]:
        for r in range(10,0,-1):
            d.ellipse((x-r,y-r,x+r,y+r),tuple(bytes.fromhex(bright[1:]))+(200-18*r,))
        d.line((x-5,y,x+5,y),pearl)
        d.line((x,y-6,x,y+6),pearl)
    save('glow')
