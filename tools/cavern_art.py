"""Original pixel textures for the cave and the queen's seal. Python + Pillow, fixed seed."""
from pathlib import Path
from PIL import Image, ImageDraw
import random,math
rng=random.Random(371)
out=Path(__file__).resolve().parents[1]/'src/main/resources/assets/solarion/textures'
def save(im,key):
    p=out/(key+'.png')
    p.parent.mkdir(exist_ok=True,parents=True)
    im.save(p)
def new(n=32):
    im=Image.new('RGBA',(n,n))
    return im,ImageDraw.Draw(im)
def tone(color,k,alpha=255):
    return tuple(min(255,max(0,round(c*k))) for c in color)+(alpha,)
gems=[(103,217,255),(43,109,255),(166,78,255)]
elements=dict(nature=(66,231,144),space=(83,144,255),order=(255,207,94),chaos=(250,51,112))

def jewel(d,x,y,w,h,c):
    shape=[(x,y-h),(x+w,y-h//3),(x+w-1,y+h//2),(x,y+h),(x-w+1,y+h//2),(x-w,y-h//3)]
    for i in range(6):
        d.polygon([shape[i],shape[(i+1)%6],(x-1,y+1)],tone(c,[1.1,.7,.46,.95,1.35,1.7][i]))
    d.line(shape+[shape[0]],'#261731',1)
    d.line([(x-w+2,y-h//3),(x,y-h+2),(x+2,y-h+4)],'#fff8ed')
    d.line([(x-2,y),(x,y+1),(x+w-2,y-h//3)],tone(c,1.75))
def star(d,x,y):
    d.line((x-2,y,x+2,y),'#ffffce')
    d.line((x,y-2,x,y+2),'white')
im,d=new()
for r,col in [(13,'#300b29'),(12,'#9c254c'),(11,'#ffce67'),(10,'#491432')]:
    d.ellipse((15-r,15-r,15+r,15+r),outline=col)
for side in [-1,1]:
    for i in range(3):
        x=15+side*(14-i*2);y=9+i*5
        d.polygon([(x,y),(15+side*6,y+3),(15+side*7,y+9),(x,y+3)],'#7e0a3d','#260b29')
        d.line([(x,y),(15+side*7,y+4)],'#ffc96b')
d.polygon([(6,5),(12,9),(15,0),(19,9),(24,5),(21,14),(10,14)],'#ab492e','#32132b')
d.line([(7,6),(12,10),(15,2),(19,10),(23,6)],'#ffeb95',2)
jewel(d,15,17,7,12,(239,25,76))
star(d,11,14);star(d,25,6)
save(im,'item/queens_return')
for i,key in enumerate(['pearl_shale','banded_shale','shale_scree']):
    im,d=new(16)
    for y in range(16):
        for x in range(16):
            band=(y+round(1.5*math.cos(x*.393)))%8
            t=rng.uniform(.96,1.04)+(.035*math.sin(band*.785))
            if i==1 and band in (1,2):t-=.14 if band==1 else .07
            d.point((x,y),tone((193,201,218),t))
    if i==2:
        for n in range(30):
            x,y=rng.randrange(16),rng.randrange(16)
            d.rectangle((x,y,x+3,y+2),tone((167,177,199),rng.uniform(.8,1.15)))
            d.line((x,y,x+2,y),'#dee2ec')
    save(im,'block/'+key)
for c,key in zip(gems,['pale_crystal','azure_crystal','violet_crystal']):
    im,d=new(16)
    for x in range(16):
        for y in range(16):
            t=.78+.18*math.sin((x+y)*.393)+.12*math.sin(x*.785)
            d.point((x,y),tone(c,t,196))
    for x in (1,6,11):
        d.polygon([(x,0),(x+5,0),(x,15)],tone(c,1.15,192))
        d.line((x,0,x,15),tone(c,1.3,200))
    d.line((0,0,15,0),tone(c,1.65,224))
    d.line((1,11,8,4),('#dcfeff99'))
    save(im,'block/'+key)
for name,n in [('still',16),('flow',32)]:
    im=Image.new('RGBA',(n,n*16))
    for t in range(16):
        for y in range(n):
            for x in range(n):
                u=x*math.tau/n;v=y*math.tau/n;f=t*math.tau/16
                k=math.sin(u*2+f+math.cos(v*3-f))+.8*math.cos(v*2+math.sin(u-f))
                im.putpixel((x,y+t*n),(int(130+42*k),int(46+21*k+70*(k>1.38)),int(224+16*k),218))
    save(im,'block/aether_'+name)
    (out/f'block/aether_{name}.png.mcmeta').write_text('{"animation":{"frametime":3,"interpolate":true}}')
for id,c in list(elements.items())+[('shard',(116,174,254))]:
    im=Image.new('RGBA',(128,32))
    for y in range(32):
        for x in range(128):
            rgb=(37,39,80) if x<64 else c
            im.putpixel((x,y),tone(rgb,1.6 if x>=64 and y>=16 else rng.uniform(.8,1.12)+(.3 if (x+y)%9==0 else 0)))
    save(im,'entity/'+id+('_beetle' if id=='shard' else '_elemental'))
    if id=='shard':continue
    for suffix in ['essence','prism']:
        im,d=new()
        if suffix=='essence':
            for i in range(3):
                for j in range(29):
                    a=i*math.tau/3+j*.076;r=14-j*.37
                    x=16+math.cos(a)*r;y=16+math.sin(a)*r
                    d.ellipse((x-2,y-2,x+2,y+2),tone(c,.45+j*.033))
        else:
            for x in [7,24]:jewel(d,x,16,5,9,(221,160,51))
        jewel(d,16,16,6 if suffix=='essence' else 9,7 if suffix=='essence' else 15,c)
        star(d,12,11)
        save(im,'item/'+id+'_'+suffix)
for id,c in zip(['mana_core','pure_crystal','luminous_matrix','crystal_shell'],[gems[1],(143,249,250),gems[2],gems[0]]):
    im,d=new()
    if id=='mana_core':
        for r in [13,11]:d.ellipse((16-r,16-r,16+r,16+r),outline='#f2b86d')
    if id=='pure_crystal':
        for x in [7,24]:jewel(d,x,19,6,10,gems[2])
    if id=='luminous_matrix':
        for x,y in [(8,8),(23,8),(8,23),(23,23)]:jewel(d,x,y,5,7,gems[0])
    if id=='crystal_shell':
        for x in (9,21):jewel(d,x,16,8,13,c)
    else:jewel(d,16,16,9,14,c)
    star(d,12,10)
    save(im,'item/'+id)
for id in ['aether_bucket','aether_bottle','mana_concentrate']:
    im,d=new()
    if id=='aether_bucket':
        d.polygon([(2,7),(29,7),(25,27),(7,27)],'#8a9bad','#1e1930')
        d.polygon([(5,11),(12,11),(13,26),(9,26)],'#c4d3e2')
        d.ellipse((2,4,29,14),'#862edb','#2f1b43',2)
        d.arc((5,6,25,12),5,160,'#ef8cfd',2)
    else:
        d.rectangle((11,3,20,14),'#ceeaff','#402352')
        d.ellipse((5,9,26,30),'#c3d4fd','#362456',2)
        d.chord((8,11,23,27),-24,204,'#9020ec')
        d.rectangle((10,2,21,6),'#e09554','#59294b')
        if id=='mana_concentrate':jewel(d,16,18,7,10,gems[0])
    star(d,10,12)
    save(im,'item/'+id)
