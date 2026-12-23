"""Rebuild the replaceable gatehouse template and original pixel art. Python + Pillow."""
import gzip, json, math, random
from pathlib import Path
from struct import pack
from PIL import Image, ImageDraw, ImageFilter

root=Path(__file__).resolve().parents[1]/'src/main/resources'
assets=root/'assets/solarion'
data=root/'data/solarion'
rng=random.Random(117)
def resource(path,obj):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps(obj,indent=2)+'\n',encoding='utf8')
def texture(name,img):
    path=assets/('textures/'+name+'.png')
    path.parent.mkdir(parents=True,exist_ok=True)
    img.save(path)

resource(data/'dimension/elisabeth_castle.json',dict(type='solarion:elisabeth_castle',generator=dict(type='minecraft:flat',
    settings=dict(biome='minecraft:the_void',features=False,lakes=False,structure_overrides=[],layers=[dict(block='minecraft:air',height=1)]))))
resource(data/'dimension_type/elisabeth_castle.json',dict(ultrawarm=False,natural=False,piglin_safe=False,respawn_anchor_works=False,
    bed_works=False,has_raids=False,has_skylight=False,has_ceiling=False,coordinate_scale=1,ambient_light=.26,fixed_time=18000,
    min_y=0,height=256,logical_height=256,infiniburn='#minecraft:infiniburn_overworld',effects='solarion:elisabeth_castle',
    monster_spawn_block_light_limit=0,monster_spawn_light_level=0))
resource(assets/'models/item/elisabeth_invitation.json',{'parent':'minecraft:item/generated','textures':{'layer0':'solarion:item/elisabeth_invitation'}})
resource(assets/'blockstates/return_mirror.json',{'variants':{'':{'model':'solarion:block/return_mirror'}}})
resource(assets/'models/block/return_mirror.json',{'parent':'minecraft:block/cube_all','textures':{'all':'solarion:block/return_mirror'}})

# Structure NBT. Local (16,1,5) corresponds to the arrival block.
def string(v):
    b=v.encode()
    return pack('>H',len(b))+b
def encode(v):
    if type(v)==int: return 3,pack('>i',v)
    if type(v)==str: return 8,string(v)
    if type(v)==list:
        a=[encode(x) for x in v]
        return 9,pack('>bi',a[0][0] if a else 0,len(a))+b''.join(b for _,b in a)
    return 10,b''.join(bytes([k])+string(n)+b for n,x in v.items() for k,b in [encode(x)])+b'\0'

blocks={}
palette=[]
def put(x,y,z,name,**states):
    state={'Name':name if ':' in name else 'minecraft:'+name}
    if states:state['Properties']=states
    if state not in palette:palette.append(state)
    blocks[x,y,z]=dict(pos=[16+x,y,z+5],state=palette.index(state))

brick='polished_blackstone_bricks'
trim='polished_blackstone'
edge='gilded_blackstone'
red='red_nether_bricks'
lamp='shroomlight'
for z in range(-5,42):
    w=6 if z<12 else 15 if z<23 else 9
    for x in range(-w,w+1):
        put(x,0,z,edge if abs(x)==3 and z%4==0 else trim if abs(x)==3 else 'deepslate_tiles' if (x+z)%2 else brick)
        if abs(x)<3: put(x,1,z,'red_carpet')
        if abs(x)==w or z in (-5,41):put(x,1,z,brick)
    for sign in [-1,1]:
        if z%5==1:
            for y in range(1,4):put(sign*w,y,z,[brick,edge,lamp][y-1])
            put(sign*w,4,z,'lantern')
        if z>21 and z%4==2:
            for y in range(1,10):
                put(sign*6,y,z,edge if y in [2,8] else trim)
                if 2<=y<=6:put(sign*5,y,z,'red_stained_glass' if y!=4 else lamp)
            for x in range(6):put(sign*x,10-max(0,x-2),z,brick)
        if z>21:
            for y in range(1,8):put(sign*9,y,z,brick if y!=6 else red)
for x in range(-15,16):
    for y in range(1,12):
        threshold=8-max(0,abs(x)-1)*2
        if abs(x)<=3 and y<=threshold:continue
        put(x,y,16,edge if y==threshold+1 or y==10 else brick)
        if abs(x)<=4 and y==threshold+1:put(x,y,15,'ochre_froglight')
    if x%2==0:put(x,12,16,trim)
for sign in (-1,1):
    for cx,h in [(7,17),(13,12)]:
        for y in range(1,h+1):
            for dx in range(-2,3):
                for dz in range(-2,3):
                    if max(abs(dx),abs(dz))!=2 or abs(dx)+abs(dz)==4: continue
                    b=trim if y%5==0 else brick
                    if dx==0 and y%5 in (2,3,4):b=lamp
                    put(sign*cx+dx,y,16+dz,b)
                    if b==lamp and dz==-2: put(sign*cx,y,13,'red_stained_glass')
        for y,r in enumerate([3,2,2,1,1,0,0]):
            for dx in range(-r,r+1):
                for dz in range(-r,r+1):
                    if abs(dx)+abs(dz)<=r+1:put(sign*cx+dx,h+1+y,16+dz,red if y<6 else edge)
        put(sign*cx,h+8,16,'end_rod')
    for z in (12,19,32,36):
        for y in range(1,4):put(sign*4,y,z,[trim,edge,lamp][y-1])
        put(sign*4,4,z,'soul_campfire',lit='true',waterlogged='false',signal_fire='false',facing='north')
# Mirror and throne
for x in range(3,6):
    for y in range(1,5):
        put(x,y,3,'solarion:return_mirror' if x==4 and y in (2,3) else edge if y in (1,4) else trim)
for x in range(-8,9):
    for y in range(1,10):put(x,y,41,red if abs(x)<3 else brick)
for x in range(-3,4):
    for z in range(36,41):put(x,1,z,trim)
for x in range(-1,2):
    put(x,2,38,'red_wool')
    for y in range(2,8-abs(x)):put(x,y,39,'red_wool' if x==0 and y<7 else 'gold_block')
    if x:put(x,3,38,edge)
put(0,8,39,'ochre_froglight')
dims=[33,27,47]
for b in blocks.values():
    assert all(0<=n<d for n,d in zip(b['pos'],dims))
template=dict(DataVersion=3465,size=dims,palette=palette,blocks=list(blocks.values()),entities=[])
(data/'structures/elisabeth_castle.nbt').write_bytes(gzip.compress(b'\x0a\x00\x00'+encode(template)[1],mtime=0))

gold='#ffdc88'
card=Image.new('RGBA',(32,32))
d=ImageDraw.Draw(card)
d.rounded_rectangle((3,7,28,24),2,'#280f29',gold)
d.rectangle((5,9,26,22),'#851737','#da8451')
d.polygon([(4,8),(27,8),(16,18)],'#4d102c',gold)
d.line([(5,22),(12,16),(16,19),(20,16),(26,22)],'#ef9267')
d.ellipse((12,13,20,21),'#610d29',gold)
d.polygon([(16,14),(18,17),(16,20),(14,17)],'#ff4352')
d.point((16,16),'white')
texture('item/elisabeth_invitation',card.rotate(12))
mirror=Image.new('RGBA',(32,32),'#271532')
d=ImageDraw.Draw(mirror)
for i in range(14):
    d.rectangle((i,i,31-i,31-i),outline=gold if i in [1,4] else (43+i*5,20+i*8,92+i*11))
d.polygon([(16,4),(24,16),(16,27),(7,16)],'#481354',gold)
d.polygon([(16,8),(19,16),(16,23),(13,16)],'#ff8198','white')
texture('block/return_mirror',mirror)
moon=Image.new('RGBA',(256,256))
for y in range(256):
    for x in range(256):
        r=math.hypot(x-128,y-128)
        noise=math.sin(x*.13+math.sin(y*.09)*3)*8+math.sin(y*.2+x*.07)*8+rng.randrange(14)
        if r<69:moon.putpixel((x,y),(255,int(122-r*.8+noise),int(87-r*.6+noise),255))
        else:moon.putpixel((x,y),(255,22,45,int(210*math.exp((69-r)/17))))
texture('environment/blood_moon',moon)
scene=Image.new('RGBA',(128,256),'#1d0b24')
d=ImageDraw.Draw(scene)
for y in range(256):
    glow=math.exp(-((y-121)/50)**2)
    d.line((0,y,127,y),(int(26+145*glow),12,int(35+20*glow)))
for _ in range(120):
    d.point((rng.randrange(128),rng.randrange(142)),gold)
scene.alpha_composite(moon.resize((108,108)),(10,14))
for x,h in [(12,90),(35,63),(93,63),(116,90)]:
    d.rectangle((x-11,h+32,x+11,169),'#100b1b')
    d.polygon([(x,h),(x-13,h+34),(x+13,h+34)],'#290e22','#941530')
    d.line((x,h-6,x,h),gold)
    for y in range(h+39,148,15):
        d.rectangle((x-1,y,x+1,y+7),'#ff6240')
d.rectangle((0,119,127,171),'#110b19')
for x in range(0,128,7): d.rectangle((x,114,x+3,120),'#170e20')
for size,col in [(20,gold),(18,'#450d22'),(15,'#0b0713')]:
    d.polygon([(64,148-size),(64-size,147),(64-size,172),(64+size,172),(64+size,147)],col)
d.polygon([(60,163),(68,163),(124,256),(4,256)],'#631432','#dc4840')
for sign in (-1,1):
    for j in range(5):
        x=64+sign*(12+j*7);y=163+j*j*3
        d.rectangle((x-2,y,x+2,y+9),'#351226')
        d.ellipse((x-2,y-4,x+2,y),gold)
for i in range(4):
    fog=Image.new('RGBA',scene.size)
    pen=ImageDraw.Draw(fog)
    for _ in range(18):
        x=rng.randrange(-50,120);y=rng.randrange(145,202)
        pen.ellipse((x,y,x+rng.randrange(25,78),y+4),(243,95,119,48))
    scene.alpha_composite(fog.filter(ImageFilter.GaussianBlur(4)))
for away in [False,True]:
    frame=Image.new('RGBA',scene.size)
    mask=Image.new('L',scene.size)
    points=[(64+s*int(53*(math.sin(math.pi*y/256)**.62)*rng.uniform(.78,1)),y) for s in [-1,1] for y in (range(4,255,6) if s==1 else range(254,3,-6))]
    ImageDraw.Draw(mask).polygon(points,255)
    d=ImageDraw.Draw(frame)
    d.line(points+[points[0]],'#ff143b',10)
    frame=frame.filter(ImageFilter.GaussianBlur(5))
    frame.paste(scene,(0,0),mask)
    ImageDraw.Draw(frame).line(points+[points[0]],'#ff9990',2)
    if away:
        r,g,b,a=frame.split()
        frame=Image.merge('RGBA',(b,g,r,a))
    texture('environment/'+('return_rift' if away else 'castle_rift'),frame)

