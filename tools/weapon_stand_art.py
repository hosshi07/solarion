"""Starcarved stand. Rebuild the block model and its pixel-art inlays with Pillow."""
from pathlib import Path
import json, math, random
from PIL import Image,ImageDraw
root=Path(__file__).resolve().parents[1]/'src/main/resources/assets/solarion'
rng=random.Random(987)
textures={}
def sprite(name,img):
    img.save(root/'textures/block'/('stand_'+name+'.png'))
    textures[name]='solarion:block/stand_'+name
for name,base in [('slate',(32,34,62)),('basalt',(49,54,84)),('gold',(195,135,57)),('pale',(244,203,113)),('jade',(45,196,204))]:
    im=Image.new('RGB',(16,16))
    for y in range(16):
        for x in range(16):
            delta=rng.randrange(-6,7)+round(8*math.sin(x*.72+y*.4))+(18 if y%5==0 else 0)
            im.putpixel((x,y),tuple(max(0,min(255,c+delta)) for c in base))
    sprite(name,im)
im=Image.new('RGB',(48,48),'#1e233f')
g=ImageDraw.Draw(im)
for i,col in [(0,'#794525'),(1,'#e2ad60'),(3,'#57526a')]:
    g.rectangle((i,i,47-i,47-i),outline=col)
for r,col in [(19,'#80604c'),(16,'#f4c565'),(15,'#694128'),(11,'#357785')]:
    g.ellipse((24-r,24-r,23+r,23+r),outline=col)
def point(n,k,r):
    return tuple(round(23.5+r*f(2*math.pi*k/n)) for f in (math.cos,math.sin))
for i in range(32):
    g.line([point(32,i,17),point(32,i,19 if i%2==0 else 18)],fill='#a2ffff' if i%4==0 else '#d99e4e')
for i in range(8):
    tip=point(8,i,21 if i%2==0 else 14)
    for s,col in [(1,'#fac97e'),(-1,'#986235')]:
        g.polygon([tip,point(16,i*2+s,5),(24,24)],col)
for i in (6,41):
    for j in (6,41):
        g.polygon([(i-2,j),(i,j-3),(i+2,j),(i,j+3)],'#57e2e2')
        g.point((i,j),'#ffffff')
g.rectangle((18,22,29,25),'#090924',outline='#8f693d')
sprite('dial',im.resize((32,32),Image.Resampling.NEAREST))
im=Image.new('RGB',(64,16),'#242941')
g=ImageDraw.Draw(im)
for y in [0,15,3,12]:g.line((0,y,63,y),'#a87645' if y in [0,15] else '#424764')
for i in [6,14,22,32,42,50,58]:
    r=6 if i==32 else 3
    g.polygon([(i-r,8),(i,8-r),(i+r,8),(i,8+r)],'#266c84' if i==32 else '#293653',outline='#e6b968')
    g.point((i,8),'#baffff')
sprite('frieze',im)
elements=[]
def box(x,y,z,X,Y,Z,key,top=None):
    faces={s:{'texture':'#'+(top if top and s=='up' else key),'uv':[0,0,16,16]} for s in ['up','down','north','south','east','west']}
    elements.append({'from':[x,y,z],'to':[X,Y,Z],'faces':faces})
for v,y,h,t in [(0,0,1,'slate'),(.3,1,.45,'gold'),(.8,1.45,.35,'pale'),(1.15,1.8,3.35,'frieze'),(.8,5.15,.45,'gold'),(.3,5.6,1,'basalt'),(.65,6.6,.4,'pale')]:
    box(v,y,v,16-v,y+h,16-v,t,'dial' if y==6.6 else None)
for x in [.6,13.4]:
    for z in [.6,13.4]:
        for a,b,t in [(1.8,2.3,'gold'),(2.3,4.6,'basalt'),(4.6,5.15,'pale')]:
            box(x,a,z,x+2,b,z+2,t)
        box(x+.3,3.1,z+.3,x+1.7,3.75,z+1.7,'jade')
for i in range(4):
    for w,y,h,dep,t in [(1.8,2,2.9,1,'gold'),(1.25,2.35,2.2,.75,'jade'),(.55,2.9,1.15,.55,'pale')]:
        if i==0:box(8-w,y,dep,8+w,y+h,1.3,t)
        if i==1:box(8-w,y,14.7,8+w,y+h,16-dep,t)
        if i==2:box(dep,y,8-w,1.3,y+h,8+w,t)
        if i==3:box(14.7,y,8-w,16-dep,y+h,8+w,t)
textures['particle']=textures['basalt']
model=dict(parent='minecraft:block/block',textures=textures,elements=elements)
(root/'models/block/weapon_stand.json').write_text(json.dumps(model,indent=2)+'\n')
