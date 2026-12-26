"""Draw original HUD sprites on integer pixel grids. Run with Python + Pillow."""
from pathlib import Path
from PIL import Image, ImageDraw
from math import sin, cos, pi

out = Path(__file__).resolve().parents[1]/'src/main/resources/assets/solarion/textures/gui/abilities'
out.mkdir(exist_ok=True)
ink='#10091e'
white='#ffffef'
gold='#ffda80'

def start(size=24):
    global im,d
    im=Image.new('RGBA',(size,size))
    d=ImageDraw.Draw(im)

def save(name):
    im.save(out/(name+'.png'))

def poly(points,c,edge=None):
    d.polygon(points,c,edge)

def line(points,c,w=1):
    d.line(points,c,w)

def gem(x,y,r,c,s):
    poly([(x,y-r),(x+r,y),(x,y+r),(x-r,y)],c)
    poly([(x,y-r),(x+r,y),(x,y+r)],s)
    line([(x-r+1,y),(x,y-r+1)],white)

def spark(x,y,r,c):
    line([(x-r,y),(x+r,y)],c)
    line([(x,y-r),(x,y+r)],c)
    d.point((x,y),white)

for wing in [False,True]:
    for active in [False,True]:
        start(40)
        metal=gold if wing else '#c37d63'
        hi=white if active else metal
        trim=('#6ddfff' if wing else '#ff3756') if active else '#925fbb'
        def half(points,c,edge=None):
            for side in (1,-1):
                poly([(x if side==1 else 39-x,y) for x,y in points],c,edge)
        for k,c in enumerate([ink,metal if active else '#654776','#573476' if active else '#342249',
                              trim if active else '#745984','#121329' if wing else '#200f26']):
            a=2+k;b=39-a
            poly([(a,10),(10,a),(29,a),(b,10),(b,29),(29,b),(10,b),(a,29)],c)
        if wing:
            half([(8,22),(2,14),(0,2),(9,4),(16,10)],'#674191',ink)
            half([(6,15),(2,4),(9,6),(13,10)],'#3186ce',metal)
            half([(4,6),(8,8),(6,12)],'#9bffff')
            half([(8,20),(1,25),(2,35),(12,32)],'#7542bd',ink)
            half([(6,24),(3,27),(3,33),(8,29)],'#72ceff',metal)
            half([(9,32),(16,35),(12,36),(7,38)],'#9b72e9',metal)
        else:
            half([(7,27),(1,21),(4,14),(0,5),(6,9),(5,0),(10,7),(17,3),
                  (13,9),(7,12),(5,20)],'#462337',ink)
            half([(6,23),(3,19),(6,12),(3,9),(7,11),(7,5),(9,9),(14,6),(7,13)],'#97545b')
            half([(0,34),(4,26),(3,20),(9,29),(12,31),(10,26),(18,36),(7,38),
                  (10,34),(6,31)],'#4c2433',ink)
            half([(3,30),(5,25),(7,30),(16,35),(12,35),(6,31)],'#ae6551')
            half([(0,13),(4,17),(3,20)],trim)
            half([(5,29),(9,32),(6,32)],metal)
        for x in (5,34):
            gem(x,20,2,trim,'#632053')
        gem(19,5,5,metal,ink)
        gem(19,5,4,trim,'#504bbb' if wing else '#930b45')
        if active:
            spark(19,4,2,hi)
            for x in (9,30):
                spark(x,8,1,hi)
            gem(19,36,3,trim,metal)
        save(('wing' if wing else 'thorn')+('_crown' if active else ''))

start()
for x,y,c,shade in [(6,6,'#c59aff','#6534cc'),(17,6,'#ffdf65','#dc6220'),
                    (6,17,'#ff83bf','#b4227a'),(17,17,'#65f6ff','#207ac9')]:
    d.ellipse((x-5,y-5,x+5,y+5),shade,c,2)
    d.ellipse((x-3,y-3,x+3,y+3),ink)
    sx,sy=(1 if x==6 else -1),(1 if y==6 else -1)
    line([(x,y),(x+5*sx,y+5*sy)],c,2)
    d.ellipse((x-2,y-2,x+2,y+2),white,c)
    for i in (-5,5):
        d.point((x+i,y),white)
        d.point((x,y+i),white)
spark(11,11,2,white)
save('barrage')

start()
d.ellipse((0,14,14,23),'#771132','#ff4071',2)
d.ellipse((3,16,11,21),ink,'#ffae55')
for w,c in [(8,'#9d0c34'),(6,'#ff1136'),(4,'#ff8339'),(2,'#fffcca')]:
    line([(6,18),(19,5)],c,w)
line([(1,15),(11,5)],'#ff6773')
line([(12,17),(19,10)],'#ff433d')
spark(18,5,5,gold)
spark(18,5,3,white)
spark(6,18,2,white)
save('beam')

start()
poly([(11,0),(22,5),(22,15),(17,20),(11,23),(5,20),(1,15),(1,5)],'#8f68fa','#dea8ff')
poly([(11,3),(20,7),(19,15),(11,21),(4,15),(3,7)],'#4147ba','#77f6ff')
poly([(11,4),(11,20),(18,14),(19,8)],'#442480')
line([(2,6),(11,11),(21,6)],'#64acff',2)
line([(11,3),(11,20)],'#b8faff')
gem(11,11,5,'#79ffff','#4879ef')
gem(11,11,3,white,'#bdfaff')
spark(19,5,3,white)
save('ward')

start()
for pts in [[(4,17),(1,6),(6,8),(10,14)],[(7,20),(16,14),(18,19),(10,22)]]:
    poly(pts,'#388fe8','#74faff')
line([(2,21),(18,5)],'#b865ff',4)
line([(2,21),(18,5)],white,2)
poly([(9,4),(22,1),(19,14),(16,8)],gold,'#ff9935')
poly([(12,4),(21,2),(16,6)],white)
spark(5,4,2,white)
save('arrow')

start()
for i in range(5):
    x=round(11+6*sin(i*2*pi/5))
    y=round(13-6*cos(i*2*pi/5))
    d.ellipse((x-4,y-4,x+4,y+4),'#43d9ad','#acffce')
    d.ellipse((x-2,y-2,x+2,y+2),'#bcff93')
d.ellipse((6,8,16,18),'#16877f')
line([(11,9),(11,17)],white,3)
line([(7,13),(15,13)],white,3)
for x,y in [(3,5),(17,2),(21,7)]:
    spark(x,y,2,gold)
save('heal')
