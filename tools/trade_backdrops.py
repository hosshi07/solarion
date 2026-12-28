"""Original 108x168 pixel shop interiors, drawn behind the merchant preview."""
from pathlib import Path
from PIL import Image, ImageDraw
from random import Random
import math

OUT=Path(__file__).resolve().parents[1]/'src/main/resources/assets/solarion/textures/gui'
themes={
    'consumables':('143832','9ad887','eac65c','37776b'),
    'materials':('192940','6fcaff','ffa750','31599d'),
    'books':('2b1c45','c096ff','ffda84','905aa9'),
    'utilities':('442422','ffaa5b','ffdb82','d17543')
}
def blend(a,b,t):
    return tuple(round(x+(y-x)*t) for x,y in zip(a,b))
def interior(role,colors):
    rng=Random(817)
    dark,light,gold,sky=[tuple(bytes.fromhex(c)) for c in colors]
    ink='#130f1d'
    wood='#603928'
    img=Image.new('RGB',(108,168),dark)
    d=ImageDraw.Draw(img)
    rect=d.rectangle
    line=d.line
    def bar(x,y,w):
        rect((x,y,x+w,y+4),ink)
        rect((x,y,x+w,y+2),wood)
        line((x,y,x+w,y),blend(gold,dark,.45))
        for a in range(x+3,x+w,8): d.point((a,y+2),gold)
    def star(x,y):
        line((x,y-2,x,y+2),gold)
        line((x-1,y,x+1,y),gold)
        d.point((x,y),'#ffffe1')
    # The arched window has a separate horizon and tracery for every shop.
    for x in range(108):
        for y in range(168):
            dx=x-53.5
            r=math.hypot(dx,min(y-56,0))
            c=blend(ink_rgb,dark,.36+.36*(x%7)/7)
            if r<40:
                c=blend(dark,sky,min(1,y/75))
                if y>60+math.sin(x/6)*7+math.sin(x/13)*5: c=blend(dark,ink_rgb,.22)
                if y>76+math.sin(x/5)*4: c=ink_rgb
            elif int(r) in (40,44): c=blend(gold,dark,.25)
            elif r<44:c=ink_rgb
            img.putpixel((x,y),blend(c,light,rng.random()*.045))
    for _ in range(55):
        x=rng.randrange(20,88);y=rng.randrange(22,67)
        if math.hypot(x-54,y-56)<37:d.point((x,y),blend(light,sky,rng.random()))
    d.ellipse((40,25,67,52),outline=gold)
    if role=='books':
        d.ellipse((46,30,61,45),fill=gold)
        d.ellipse((51,28,64,42),fill=blend(dark,sky,.47))
    elif role=='utilities':
        for i in range(8):
            a=i*math.pi/4
            line((54,39,54+int(math.sin(a)*12),39+int(math.cos(a)*12)),gold)
        d.polygon([(56,28),(57,40),(51,49),(51,38)],light)
    elif role=='materials':
        d.polygon([(48,35),(51,31),(58,31),(61,35),(54,47)],light)
        line((48,35,61,35,54,47,52,35,55,31),dark)
    else:
        for i in range(6):
            a=i*math.pi/3
            x=54+round(math.sin(a)*7);y=39+round(math.cos(a)*7)
            d.ellipse((x-3,y-3,x+3,y+3),light)
        d.ellipse((51,36,57,42),gold)
    for x in (33,74):
        rect((x,24,x+1,104),ink)
        line((x,25,x,102),blend(gold,dark,.6))
    for side in (0,1):
        def X(v):return v if not side else 107-v
        def box(x,y,w,h,c):
            a,b=sorted((X(x),X(x+w-1)))
            rect((a,y,b,y+h-1),c)
        for x in range(1,53):
            y=6+round(10*math.sin(x/16))
            box(x,0,1,y,blend(dark,sky,.42 if x%9<5 else .18))
            d.point((X(x),y),gold)
        for y in (76,104,132,160):
            bar(0 if not side else 83,y,24)
            if role=='books':
                for x in range(1,21,4):
                    h=rng.randint(10,21)
                    box(x,y-h,3,h,rng.choice(['#a14c53','#956195','#448380','#c28656']))
                    box(x,y-h+2,3,1,gold)
                    box(x,y-3,3,1,gold)
            elif role=='materials':
                for x in (4,11,18):
                    h=rng.randrange(8,21)
                    d.polygon([(X(x-4),y-1),(X(x-3),y-h+5),(X(x),y-h),(X(x+3),y-h+4),(X(x+3),y-1)],rng.choice([sky,light,'#9475bf']))
                    line((X(x-2),y-h+6,X(x),y-h+2,X(x),y-3),'#d1eeff')
            elif role=='consumables':
                for x in (6,17):
                    box(x-4,y-8,9,8,wood);box(x-5,y-9,11,2,gold)
                    for j in range(10):
                        tx=x+rng.randint(-6,6);ty=y-rng.randint(10,24)
                        line((X(x),y-10,X(tx),ty),'#5c9657')
                        d.ellipse((X(tx)-2,ty-1,X(tx)+2,ty+1),rng.choice([light,'#49976c','#cf846c']))
            else:
                box(2,y-16,20,16,wood);box(3,y-15,18,14,'#9c5836')
                for x in (4,17):box(x,y-16,2,16,ink)
                box(2,y-11,20,2,wood);box(10,y-12,4,5,gold)
        x=X(16)
        line((x,12,x,38),gold)
        rect((x-4,38,x+4,50),ink);rect((x-3,39,x+3,49),gold)
        rect((x-1,40,x+1,48),'#fff5c0')
        for yy in (37,50):line((x-5,yy,x+5,yy),wood)
        for i in (23,29,36):star(X(i),rng.randint(29,64))
    bar(0,162,107)
    img.save(OUT/f'trade_{role}.png')

ink_rgb=(19,15,29)
for key,value in themes.items():interior(key,value)
