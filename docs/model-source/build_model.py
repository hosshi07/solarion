import json, math, os
from PIL import Image, ImageDraw, ImageFont

OUT = os.path.dirname(os.path.abspath(__file__))
# name, x, y, z, w, h, d, color, bone
# Minecraft pixels, y up, origin at feet center, front is +z.
C = [
    ("boot_left", -8,0,-4, 8,4,10, "#211d1c", "leg_left"),
    ("boot_right", 0,0,-4, 8,4,10, "#211d1c", "leg_right"),
    ("pant_left", -7,4,-3, 6,13,6, "#34313a", "leg_left"),
    ("pant_right", 1,4,-3, 6,13,6, "#34313a", "leg_right"),
    ("coat_skirt", -9,15,-4, 18,5,8, "#25262b", "body"),
    ("torso_coat", -9,19,-4, 18,14,8, "#2b2c31", "body"),
    ("shirt_front", -5,20,4, 10,11,1, "#6f6a5e", "body"),
    ("belt", -9.3,18,-4.3, 18.6,3,8.6, "#4a3325", "body"),
    ("belt_buckle", -2,18.4,4.4, 4,2.2,0.7, "#8b8f94", "body"),
    ("collar_left", -8,31,-4, 5,4,8, "#1d1e22", "body"),
    ("collar_right", 3,31,-4, 5,4,8, "#1d1e22", "body"),
    ("shoulder_left", -14,29,-4, 7,6,8, "#24252a", "arm_left"),
    ("shoulder_right", 7,29,-4, 7,6,8, "#24252a", "arm_right"),
    ("arm_left", -14,17,-3, 6,14,6, "#2b2c31", "arm_left"),
    ("arm_right", 8,17,-3, 6,14,6, "#2b2c31", "arm_right"),
    ("hand_left", -14,10,-3.5, 6,7,7, "#8fa07c", "arm_left"),
    ("hand_right", 8,10,-3.5, 6,7,7, "#8fa07c", "arm_right"),
    ("finger_left", -13,7,1, 4,4,3, "#7f9070", "arm_left"),
    ("finger_right", 9,7,1, 4,4,3, "#7f9070", "arm_right"),
    ("neck", -3,32,-3, 6,3,6, "#7f9070", "head"),
    ("head", -6,34,-5, 12,11,10, "#93a67f", "head"),
    ("jaw", -5,33,-4, 10,3,8, "#879a73", "head"),
    ("hair_top", -6.5,43,-5.5, 13,3,11, "#151515", "head"),
    ("hair_back", -6.5,36,-6, 13,8,2, "#151515", "head"),
    ("hair_left", -7,38,-5, 2,7,10, "#151515", "head"),
    ("hair_right", 5,38,-5, 2,7,10, "#151515", "head"),
    ("brow", -6,41,5, 12,2,1, "#5f7052", "head"),
    ("eye_left", -4,39.5,5.1, 2.2,1.4,0.5, "#10130f", "head"),
    ("eye_right", 1.8,39.5,5.1, 2.2,1.4,0.5, "#10130f", "head"),
    ("nose", -1.2,37.2,5, 2.4,2.6,1.2, "#7f9070", "head"),
    ("mouth", -3,35.2,5.1, 6,0.8,0.5, "#2d3329", "head"),
    ("stitch_forehead", 2.5,42.2,5.1, 3,0.6,0.5, "#22271f", "head"),
    ("stitch_cheek", -5.2,36.8,5.1, 0.6,3,0.5, "#22271f", "head"),
    ("bolt_left", -9,34.5,-1, 3,2,2, "#9aa0a3", "head"),
    ("bolt_right", 6,34.5,-1, 3,2,2, "#9aa0a3", "head"),
    ("bolt_cap_left", -10,34,-1.5, 1.4,3,3, "#6f7477", "head"),
    ("bolt_cap_right", 8.6,34,-1.5, 1.4,3,3, "#6f7477", "head"),
    ("coat_tail", -8,10,-6, 16,9,2, "#202126", "body"),
]

def rgb(hexcolor):
    h=hexcolor.lstrip('#'); return tuple(int(h[i:i+2],16) for i in (0,2,4))
def shade(hexcolor, f):
    return tuple(max(0,min(255,int(v*f))) for v in rgb(hexcolor))

# Texture atlas: one solid swatch per cuboid, with subtle noise/stripes.
atlas_w, atlas_h = 256, 256
tex = Image.new('RGB',(atlas_w,atlas_h),(0,0,0))
td = ImageDraw.Draw(tex)
uvs={}
for i,c in enumerate(C):
    col=i%8; row=i//8; x=col*32; y=row*32
    base=rgb(c[7]); td.rectangle([x,y,x+31,y+31],fill=base)
    for yy in range(y,y+32,4):
        td.line([x,yy,x+31,yy],fill=shade(c[7],0.92))
    uvs[c[0]]=(x,y)
tex.save(os.path.join(OUT,'frankenstein.png'))

# GeckoLib-style geometry.
bones={}
for c in C:
    name,x,y,z,w,h,d,color,bone=c
    bones.setdefault(bone,[]).append({
        "origin":[x,y,z], "size":[w,h,d], "uv":list(uvs[name])
    })
geo={
  "format_version":"1.12.0",
  "minecraft:geometry":[{
    "description":{
      "identifier":"geometry.solarion.frankenstein",
      "texture_width":atlas_w,
      "texture_height":atlas_h,
      "visible_bounds_width":3,
      "visible_bounds_height":3,
      "visible_bounds_offset":[0,1.25,0]
    },
    "bones":[
      {"name":"root","pivot":[0,0,0]},
      {"name":"body","parent":"root","pivot":[0,19,0],"cubes":bones.get("body",[])},
      {"name":"head","parent":"body","pivot":[0,34,0],"cubes":bones.get("head",[])},
      {"name":"arm_left","parent":"body","pivot":[-11,31,0],"cubes":bones.get("arm_left",[])},
      {"name":"arm_right","parent":"body","pivot":[11,31,0],"cubes":bones.get("arm_right",[])},
      {"name":"leg_left","parent":"root","pivot":[-4,17,0],"cubes":bones.get("leg_left",[])},
      {"name":"leg_right","parent":"root","pivot":[4,17,0],"cubes":bones.get("leg_right",[])},
    ]
  }]
}
with open(os.path.join(OUT,'frankenstein.geo.json'),'w',encoding='utf-8') as f:
    json.dump(geo,f,ensure_ascii=False,indent=2)
with open(os.path.join(OUT,'cuboids.json'),'w',encoding='utf-8') as f:
    json.dump([{"name":c[0],"x":c[1],"y":c[2],"z":c[3],"w":c[4],"h":c[5],"d":c[6],"color":c[7],"bone":c[8]} for c in C],f,ensure_ascii=False,indent=2)

# OBJ + MTL for generic 3D viewers / Blockbench import checks.
with open(os.path.join(OUT,'frankenstein.mtl'),'w',encoding='utf-8') as m:
    seen=set()
    for c in C:
        if c[7] in seen: continue
        seen.add(c[7]); r,g,b=[v/255 for v in rgb(c[7])]
        m.write(f"newmtl c_{c[7][1:]}\nKd {r:.4f} {g:.4f} {b:.4f}\n")
with open(os.path.join(OUT,'frankenstein.obj'),'w',encoding='utf-8') as o:
    o.write('mtllib frankenstein.mtl\n')
    vi=1
    for name,x,y,z,w,h,d,color,bone in C:
        pts=[(x,y,z),(x+w,y,z),(x+w,y,z+d),(x,y,z+d),(x,y+h,z),(x+w,y+h,z),(x+w,y+h,z+d),(x,y+h,z+d)]
        o.write(f'o {name}\nusemtl c_{color[1:]}\n')
        for p in pts: o.write(f'v {p[0]/16:.5f} {p[1]/16:.5f} {p[2]/16:.5f}\n')
        faces=[(1,2,3,4),(5,8,7,6),(1,5,6,2),(2,6,7,3),(3,7,8,4),(4,8,5,1)]
        for f in faces: o.write('f '+' '.join(str(vi+i-1) for i in f)+'\n')
        vi+=8

# Preview render: front, side, isometric.
W,H=1200,760
img=Image.new('RGB',(W,H),(24,25,29)); dr=ImageDraw.Draw(img)
try:
    font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',30)
    small=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',20)
except:
    font=ImageFont.load_default(); small=font

def rect_view(cx, base, scale, mode):
    items=sorted(C,key=lambda c:c[3])
    for name,x,y,z,w,h,d,color,bone in items:
        if mode=='front':
            X=cx+x*scale; Y=base-(y+h)*scale; X2=cx+(x+w)*scale; Y2=base-y*scale
        else:
            X=cx+z*scale; Y=base-(y+h)*scale; X2=cx+(z+d)*scale; Y2=base-y*scale
        dr.rectangle([X,Y,X2,Y2],fill=rgb(color),outline=(12,12,14),width=2)

def iso(cx, base, scale):
    # painter sort by x+z+y
    for name,x,y,z,w,h,d,color,bone in sorted(C,key=lambda c:(c[1]+c[3]+c[2])):
        def P(px,py,pz):
            return (cx+(px-pz)*0.866*scale, base-py*scale+(px+pz)*0.5*scale)
        # front (+z), right (+x), top
        faces=[
            ([P(x,y,z+d),P(x+w,y,z+d),P(x+w,y+h,z+d),P(x,y+h,z+d)],1.0),
            ([P(x+w,y,z+d),P(x+w,y,z),P(x+w,y+h,z),P(x+w,y+h,z+d)],0.72),
            ([P(x,y+h,z+d),P(x+w,y+h,z+d),P(x+w,y+h,z),P(x,y+h,z)],1.18),
        ]
        for pts,f in faces:
            dr.polygon(pts,fill=shade(color,f),outline=(10,10,12))

for cx,label in [(190,'FRONT'),(500,'SIDE'),(900,'ISOMETRIC')]:
    dr.ellipse([cx-115,650,cx+115,690],fill=(38,39,44))
    dr.text((cx,705),label,fill=(220,220,215),font=small,anchor='mm')
rect_view(190,660,11,'front')
rect_view(500,660,11,'side')
iso(900,610,8.2)
dr.text((40,32),'Frankenstein - Heretical Forest',fill=(235,232,220),font=font)
dr.text((40,72),'Minecraft cuboid model preview / height approx. 2.9 blocks',fill=(170,172,175),font=small)
img.save(os.path.join(OUT,'frankenstein-preview.png'))
print('wrote', len(C), 'cuboids')
