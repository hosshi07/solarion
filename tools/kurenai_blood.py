"""Only held Kurenai textures. Run after castle_stage3_weapons_art.py."""
from PIL import Image,ImageDraw
from pathlib import Path
import math,json
root=Path(__file__).resolve().parents[1]/'src/main/resources/assets/solarion'
out=root/'textures/item'
dark='#35051b'
blood='#960522'
red='#ef1433'
hot='#ff6065'
shine='#ffdcbd'

def stream(points,widths,colors=(dark,blood,red,hot)):
    for layer,color in enumerate(colors):
        for (x,y),(u,v),a,b in zip(points,points[1:],widths,widths[1:]):
            length=math.hypot(v-y,u-x)
            nx,ny=(v-y)/length,(x-u)/length
            t=-1+layer*.45
            h=1-layer*.22
            d.polygon([(round(px+nx*w*k),round(py+ny*w*k))
                      for px,py,w,k in [(x,y,a,t),(x,y,a,h),(u,v,b,h),(u,v,b,t)]],color)
    for i,(x,y) in enumerate(points[1:-1]):
        if (i+frame)%4==0:d.point((x,y),shine)

def heart(x,y,r):
    for i,c in enumerate((dark,red,hot,shine)):
        a=r-i
        d.polygon([(x,y-a-2),(x+a,y),(x,y+a+1),(x-a,y)],c)
        x-=1

def blade(short):
    stream([(3,60),(9,55),(20,44)],[0,3,2])
    for i in range(4):d.line((6+i*3,54-i*3,10+i*3,57-i*3),red,2)
    if short:
        a=[(18,45),(29,38),(39,34),(49,25),(52,14),(48,6)]
        stream([(26,40),(30,29),(39,22),(42,15)],[4,3,2,0])
        stream(a,[3,6,7,6,3,0])
        d.line([(21,44),(39,37),(50,27),(52,15)],hot,2)
        d.line([(24,43),(39,37),(48,29)],shine)
    else:
        a=[(18,45),(25,35),(39,23),(52,12),(62,1)]
        stream([(20,44),(30,27),(46,17),(51,10)],[2,4,1,0])
        stream(a,[3,6,5,3,0])
        d.line([(22,44),(36,29),(52,14),(60,4)],shine)
        d.line([(21,41),(38,23),(52,12)],blood,2)
    for side in (-1,1):
        stream([(18,45),(18+side*6,45+side*6),(22+side*10,42+side*10),
                (26+side*10,37+side*10)],[4,3,2,0])
    heart(18,45,5)
    heart(6,57,3)
    for x,y in [(27,26),(37,42),(13,29),(46,12)]:
        t=(frame+x)%8
        d.ellipse((x,y+t,x+2,y+t+3),red)
        d.point((x+1,y+t),shine)

def bow(stage):
    x=14-stage*5
    tip=23-stage*3
    for s in (-1,1):
        def path(points):return [(a,32+s*b) for a,b in points]
        d.line(path([(tip,29),(x,0)]),hot,1)
        d.line(path([(tip+1,29),(x+1,0)]),blood,1)
        stream(path([(42,0),(42,7),(38,15),(30,22),(tip,25),(tip,29),(tip+5,31)]),
               [2,4,5,4,2,2,0])
        stream(path([(41,5),(48,12),(45,22),(37,28)]),[3,3,2,0])
        stream(path([(38,11),(33,18),(27,18),(22,14)]),[3,2,1,0])
        d.line(path([(44,7),(41,15),(30,24),(tip,26)]),shine)
        heart(39,32+s*13,4)
        for i in range(3):
            y=32+s*(8+(frame+5*i)%18)
            d.ellipse((50+i,y,52+i,y+2),red)
    stream([(x,32),(35,32),(62,32)],[1,2,0])
    stream([(48,32),(54,32),(63,32)],[5,3,0])
    for s in (-1,1):d.polygon([(x,32),(x-3,32+s*5),(x+6,32+s*3),(x+11,32)],red)
    d.line((x,32,60,32),shine)
    heart(42,32,4)

for name in ['blade_right','blade_left','bow_0','bow_1','bow_2']:
    sheet=Image.new('RGBA',(64,512))
    for frame in range(8):
        im=Image.new('RGBA',(64,64))
        d=ImageDraw.Draw(im)
        if name.startswith('bow'):bow(int(name[-1]))
        else:blade(name=='blade_left')
        for y in range(64):
            for x in range(64):
                r,g,b,a=im.getpixel((x,y))
                if a and r>65:
                    wave=max(0,math.cos((x-y)*.32-frame*math.pi/4))**6
                    im.putpixel((x,y),(min(255,r+int(48*wave)),min(255,g+int(41*wave)),b,a))
        sheet.paste(im,(0,64*frame))
    dest=out/('kurenai_'+name+'.png')
    sheet.save(dest)
    dest.with_suffix('.png.mcmeta').write_text(json.dumps({'animation':{'frametime':2,'interpolate':True}}))
# Keep the GUI perspective at all draw stages. Put predicates on the outer model as well.
file=root/'models/item/kurenai.json'
model=json.loads(file.read_text())
model['overrides']=[dict(predicate={'solarion:pulling':1,'solarion:pull':pull},model=f'solarion:item/kurenai_bow_{i}') for i,pull in enumerate([0,.45,.85])]
file.write_text(json.dumps(model,indent=2)+'\n')
