"""Rebuild the iron katana voxel models and 16x16 navy/steel atlas. No external assets."""
from pathlib import Path
import json
from PIL import Image

assets = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/solarion'
palette = '101927 21314c 394f67 7b2835 c94945 e5b361 fff0ab 647d98 b5d3e7 f1ffff 62c8ef 94f6ff fff6bb'.split()
atlas = Image.new('RGB',(16,16))
for x, rgb in enumerate(palette):
    for y in range(16):
        atlas.putpixel((x,y),tuple(bytes.fromhex(rgb)))
atlas.save(assets/'textures/item/iron_katana.png')

def transform(r,t,s):
    return dict(rotation=r,translation=t,scale=[s]*3)

names=['iron_katana','iron_katana_drawn','iron_katana_charge_1','iron_katana_charge_2',
       'iron_katana_charge_3','iron_katana_return']
for pose,name in enumerate(names):
    elements=[]
    def box(x,y,w,h,d,c,z=8,angle=0):
        face=dict(texture='#steel',uv=[c+.1,1,c+.9,15])
        elem={'from':[x-w/2,y,z-d/2],'to':[x+w/2,y+h,z+d/2],
              'faces':{k:face for k in 'up down north south east west'.split()}}
        if angle:
            elem['rotation']=dict(origin=[x,y+h/2,z],axis='z',angle=angle)
        elements.append(elem)
    # Silk over ray skin, crossed bindings and brass furniture.
    box(8,-10,1.16,9,1.02,6)
    for i in range(7):
        for sign in (-1,1):
            box(8,-9.6+i*1.14,1.53,.67,1.19,0 if sign<0 else 2,angle=22.5*sign)
    box(8,-10.5,1.55,.87,1.45,5)
    box(8,-1.98,1.6,.55,1.47,3)
    box(8,-1.45,4.4,.4,2.9,0)
    box(8,-1.31,4.56,.14,3,5)
    box(8,-1.47,3.3,.44,3.7,1)
    box(8,-1,1.87,1.14,.89,5)
    box(8,-.29,1.92,.18,.96,6)
    fittings=len(elements)
    charge=pose in (2,3,4)
    sheath=pose in (0,5)
    reveal=0
    for i in range(13):
        x=8+round(i*i/64,2)
        y=.14+i*2
        if sheath and i>=reveal:
            box(x,y,2,2,1.34,1)
            box(x+.805,y,.38,2,1.36,2)
            box(x-.9,y,.23,2,1.38,0)
        else:
            w=1.56 if i<12 else .93
            box(x,y,w,2,.46,8)
            box(x+w/2-.19,y,.4,2,.52,7)
            box(x-w/2+.13,y,.29,2,.5,pose+8 if charge else 9)
    if charge:
        for i in range(pose-1):
            box(8,.22+i*.65,1.73,.28,.61,pose+8)
    if sheath:
        y=.14+2*reveal
        box(8,y,2.2,.48,1.56,5)
        for i in range(4):
            box(8,y+.52+i*.45,2.17,.46,1.54,3+i%2)

        box(10.25,26.14,2.12,.42,1.5,5)
        box(10.25,26.56,2.1,.72,1.5,0)
    else:
        box(10.6,26,.59,1.24,.36,9,angle=-22.5)
    display=dict(gui=transform([8,-21,-39],[-.45,-.45,0],.51),
                 ground=transform([0,0,-62],[0,3.5,0],.43),
                 fixed=transform([0,180,-40],[0,0,0],.48))
    for side in ['right','left']:
        display['firstperson_'+side+'hand']=transform(
            [-28,-60,58] if charge else ([-12,-58,36] if pose==5 else [-16,-68,8]),
            ([.1,3,-5] if charge else [1,6.4,-5]),.51)
        display['thirdperson_'+side+'hand']=transform(
            [-38,-75,55] if charge else [-14,-84,4],[0,6,1],.74)
    model=dict(textures=dict(steel='solarion:item/iron_katana',particle='#steel'),
               display=display,elements=elements)
    if pose==5:
        # Player rendering is handled by the belt layer. Keep all other contexts intact.
        for side in ['right','left']:
            display['thirdperson_'+side+'hand']=transform([0,0,0],[0,0,0],0)
    if pose==0:
        scabbard=dict(model,elements=elements[fittings:])
        (assets/'models/item/iron_katana_scabbard.json').write_text(
            json.dumps(scabbard,separators=(',',':'))+'\n',encoding='utf8')
        model['overrides']=[dict(predicate={'solarion:blade_pose':i},model='solarion:item/'+n)
                            for i,n in enumerate(names) if i]
    (assets/'models/item'/f'{name}.json').write_text(json.dumps(model,separators=(',',':'))+'\n',encoding='utf8')
