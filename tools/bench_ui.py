"""Original 2x pixel art for the crystal workbench. Rebuild with Python and Pillow."""
from pathlib import Path
from PIL import Image, ImageDraw
from math import sin, cos, pi, hypot
from random import Random

out = Path(__file__).resolve().parents[1]/'src/main/resources/assets/solarion/textures/gui/bench'
out.mkdir(parents=True, exist_ok=True)
rng = Random(421)
size = (388,380)
ink='#0a0918'
gold='#daac65'
shine='#fff0ae'
bronze='#856045'
aqua='#60effc'
purple='#ba96ff'

def set_layer():
    global im,d
    im=Image.new('RGBA',size)
    d=ImageDraw.Draw(im)

def poly(pts,c,edge=None):
    d.polygon(pts,fill=c,outline=edge)

def line(pts,c,w=1):
    d.line(pts,fill=c,width=w)

def cut(x,y,w,h,k,c,edge=None):
    x1=x+w-1;y1=y+h-1
    poly([(x+k,y),(x1-k,y),(x1,y+k),(x1,y1-k),(x1-k,y1),(x+k,y1),(x,y1-k),(x,y+k)],c,edge)

def ring(x,y,r,c):
    d.ellipse((x-r,y-r,x+r,y+r),outline=c)

def star(x,y,r,c):
    poly([(x,y-r),(x+1,y-1),(x+r,y),(x+1,y+1),(x,y+r),(x-1,y+1),(x-r,y),(x-1,y-1)],c)

def gem(x,y,w,h,colors=(aqua,'#138da9','#303586')):
    poly([(x-w,y),(x,y-h),(x+w,y),(x,y+h)],colors[2],ink)
    poly([(x-w+1,y),(x,y-h+1),(x,y+1)],colors[0])
    poly([(x+w-1,y),(x,y-h+1),(x,y+1)],colors[1])
    poly([(x-w+1,y),(x,y+1),(x,y+h-1)],colors[1])
    line([(x-w+1,y),(x,y-h+1),(x+w-1,y)],shine)
    d.point((x,y),'white')

def panel():
    for k,c in enumerate([ink,'#5c3940','#f8d08a','#986344','#362339','#20192e','#78504e','#1c142b']):
        cut(k,k,388-2*k,380-2*k,16-k,c)
    for y in range(10,370):
        for x in range(10,378):
            if (x<16 or x>371) and (y<16 or y>363):continue
            glow=max(0,1-hypot((x-235)*.7,y-102)/120)
            n=rng.uniform(-2,2)+1.5*sin(x*.14+y*.06)
            im.putpixel((x,y),(int(24+n+18*glow),int(19+n+9*glow),int(44+n+37*glow),255))
    # Fine brass inlay and corner fans
    for sx in (1,-1):
        for sy in (1,-1):
            def pt(x,y):
                return (x if sx==1 else 387-x,y if sy==1 else 379-y)
            for k,c in [(0,bronze),(3,gold)]:
                line([pt(8+k,69),pt(8+k,24),pt(24,8+k),pt(69,8+k)],c)
            for a,b in [(12,52),(18,34),(28,23)]:
                line([pt(a,10),pt(a+3,17),pt(b,10)],bronze)
                line([pt(10,a),pt(17,a+3),pt(10,b)],bronze)
            gem(*pt(15,15),6,7)
            star(*pt(26,26),5,shine)
    for k in range(110):
        x=rng.randrange(25,363);y=rng.randrange(18,178)
        if k%9: d.point((x,y),rng.choice(['#917298','#615487','#6e99c1']))
        else: star(x,y,3,'#967cb1')
    # Etched astrolabe behind the process
    for r,c in [(72,'#59446a'),(68,'#403052'),(56,'#644669'),(52,'#4e3d68')]:
        ring(234,92,r,c)
    for j in range(48):
        a=j*pi/24
        def radial(r):return round(234+cos(a)*r),round(92+sin(a)*r)
        line([radial(64 if j%4 else 59),radial(68)],'#927053' if j%4==0 else '#6c537d')
        if j%6==0:star(*radial(72),4,gold)
    for sx in (1,-1):
        def pt(x,y):return (194+sx*x,y)
        for k,c in [(0,bronze),(3,'#5c4357')]:
            line([pt(0,19+k),pt(41,19+k),pt(49,13+k),pt(124,13+k)],c)
            line([pt(0,186+k),pt(31,186+k),pt(43,182+k),pt(162,182+k)],c)
        for x in (18,40,150):star(*pt(x,184),4,gold)
        line([pt(9,14),pt(20,10),pt(13,18),pt(7,19)],gold)
    gem(194,14,9,12)
    gem(194,185,7,8,(purple,'#9953ef','#571082'))
    # Inventory insets
    cut(25,196,338,126,7,'#0e0a1c','#795756')
    cut(25,328,338,32,5,'#0e0a1c','#795756')
    for row in range(4):
        for col in range(9):
            x=32+36*col;y=202+36*row+(8 if row==3 else 0)
            cut(x,y,36,36,3,'#151122','#665074' if row!=3 else '#a07c5c')
            cut(x+2,y+2,32,32,2,'#26213e' if row!=3 else '#332643')
            line([(x+3,y+33),(x+32,y+33)],'#443550')
    for x in (21,366):
        for y in (202,258,314,336,352):star(x,y,4,gold)
    line([(44,319),(343,319)],'#765661')
    gem(194,319,5,4)
    # Fuel reservoir, base and vial cap
    cut(26,37,24,111,6,'#654358',ink)
    cut(28,38,20,108,5,'#49374f',gold)
    cut(30,40,16,104,3,'#0c142e',ink)
    line([(31,44),(31,140)],'#405876')
    for y in range(48,144,12):
        line([(24,y),(28,y)],gold)
    for y in (36,148):
        cut(23,y-4,30,9,3,'#805245',gold)
        line([(27,y-2),(48,y-2)],shine)
        gem(38,y,6,8)
    for y in (27,157):star(38,y,5,aqua)
    for x in [58,94]:
        line([(x,91),(x,114),(78,128),(78,146)],'#907050')
    line([(48,91),(107,91),(119,68),(131,68)],gold,2)
    line([(108,28),(108,74),(102,82),(102,105),(108,112),(108,155)],'#765964')
    for y in (25,158):gem(108,y,4,6)
    # A branch joins the catalyst to the underside of the progress arrow.
    cut(228,70,12,54,3,ink,bronze)
    cut(231,70,6,54,2,'#544373')
    for y in (92,104):line([(229,y+3),(234,y-2),(239,y+3)],'#a47fcb')
    # Recessed slots. Centers coincide with BenchMenu at double resolution.
    for i,(x,y) in enumerate([(78,92),(152,68),(234,140),(316,68)]):
        if i==3:
            for r,c in [(37,'#7b5a4d'),(33,'#aa7a4b'),(31,'#574159')]:ring(x,y,r,c)
            for dx,dy in [(0,36),(0,-36),(36,0),(-36,0)]:star(x+dx,y+dy,6,shine)
        if i==2:
            poly([(x,y-33),(x+33,y),(x,y+33),(x-33,y)],'#352345','#a980c5')
        for j,c in enumerate([ink,bronze,gold if i==3 else '#94715e','#382539','#191125','#080918']):
            cut(x-23+j,y-23+j,46-2*j,46-2*j,6-j,c)
        cut(x-16,y-16,32,32,2,'#13132c')
        for side in [-1,1]:
            for up in [-1,1]:
                line([(x+side*22,y+up*12),(x+side*22,y+up*17),(x+side*17,y+up*22),(x+side*12,y+up*22)],shine if up<0 else gold)
    # Main arrow
    for k,c in [(4,ink),(3,bronze),(2,'#e4bf7f'),(1,ink),(0,'#443659')]:
        poly([(187-k,62-k),(252-k,62-k),(252-k,52-k*2),(275+k,68),(252-k,84+k*2),(252-k,74+k),(187-k,74+k),(192-k,68)],c)
    line([(194,64),(253,64),(253,57),(270,68)],'#706189')
    for x in [205,218,231]:line([(x,64),(x+4,68),(x,72)],'#8775a0')
    for x,y in [(152,34),(152,102),(234,112)]:
        gem(x,y,4,6)

set_layer()
panel()
save=lambda name:im.save(out/(name+'.png'))
save('panel')
set_layer()
# Light layers clipped to the reservoir and the exact silhouette of the arrow.
for x in range(32,44):
    c=['#247398','#2999ca','#37deeb','#a1ffff','#60fcff','#48deea','#33bacc','#239dc2','#1c8ccc','#1b78bc','#205fa8','#15527f'][x-32]
    line([(x,44),(x,140)],c)
for y in range(53,141,12):line([(32,y),(35,y)],'#ddffff')
for x,y in [(40,57),(38,87),(39,113),(36,131)]:star(x,y,2,'#d8fdff')
for x in range(187,276):
    h=6 if x<252 else round(16*(275-x)/23)
    t=(x-187)/88
    c=(int(85+170*t),int(228-102*t),255,255)
    line([(x,68-h),(x,68+h)],c)
    line([(x,68-h),(x,68-h+min(1,h))],'#ffe7ff')
    d.point((x,68),'#fceaff')
for y in range(62,75):
    for x in range(187,192-round(abs(68-y)*5/6)):
        im.putpixel((x,y),(0,0,0,0))
for x in [205,218,231]:line([(x,64),(x+4,68),(x,72)],'#fff3ff')
line([(234,80),(234,115)],'#c17aff',4)
line([(234,80),(234,115)],'#ffe1fc')
for y in (92,104):line([(229,y+3),(234,y-2),(239,y+3)],'#efcbff')
save('light')
set_layer()
# Small engraved pictograms are hidden as soon as an item is present.
poly([(78,78),(86,89),(88,96),(84,102),(74,103),(68,97),(68,88),(73,92)],'#1a4558','#51a2b0')
poly([(78,89),(83,97),(78,102),(74,98)],'#53a7b6')
poly([(140,68),(145,60),(156,57),(164,67),(160,77),(147,78)],'#42385e','#a699cc')
line([(145,60),(149,69),(156,57),(159,68),(149,69),(147,78)],'#a699cc')
line([(149,69),(160,77)],'#a699cc')
poly([(230,129),(238,129),(238,136),(245,148),(242,151),(226,151),(223,148),(230,136)],'#271935','#aa91d1')
line([(228,128),(240,128)],'#c8a4e9',2)
poly([(229,141),(238,140),(243,148),(225,148)],'#8965b2')
for x,y,r in [(314,69,11),(324,59,4),(325,74,3)]:star(x,y,r,'#b09970')
save('icons')
