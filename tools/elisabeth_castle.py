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
# The aperture clips the whole landscape, so the towers remain at fixed scale.
W,H=384,768
scene=Image.new('RGBA',(W,H))
d=ImageDraw.Draw(scene)
for y in range(H):
    t=math.exp(-((y-304)/143)**2)
    d.line((0,y,W,y),(int(19+180*t),int(5+16*t),int(29+25*t)))
for _ in range(600):
    x,y=rng.randrange(W),rng.randrange(380)
    d.point((x,y),rng.choice([gold,'#f0384c','#882148']))
    if rng.random()<.04:d.line((x,y-2,x,y+2),gold)
scene.alpha_composite(moon.resize((342,342)),(21,24))
light=Image.new('RGBA',scene.size)
lit=ImageDraw.Draw(light)
def ember(x,y,r):
    lit.ellipse((x-r,y-r,x+r,y+r),'#ff391a')
    d.ellipse((x-r//3,y-r//3,x+r//3,y+r//3),'#fff1ae')
def tower(x,y,w,far=False):
    shade='#43142b' if far else '#100d1e'
    h=y+w*3
    d.rectangle((x-w,h,x+w,530),shade)
    d.line((x,y-30,x,y+10),gold)
    d.polygon([(x,y-22),(x+w,y-19),(x+6,y-13),(x,y-12)],'#920f34')
    for i in range(4):
        z=y+i*w*.66
        r=(i+1)*w*.29
        d.polygon([(x,y),(x-r,z+w*.78),(x+r,z+w*.78)],'#290e23','#8d263c')
        d.line((x,y,x-r*.42,z+w*.78),'#60203b',2)
    if far:return
    for k in range(h,500,9):
        for j in range(x-w+4,x+w-10,12):
            d.rectangle((j,k,j+10,k+6),rng.choice(['#201426','#171322','#291526']))
    for i in (-1,1):
        d.rectangle((x+i*w-3,h,x+i*w+3,530),'#0b0b19','#702239')
    for k in range(h,490,61):
        d.rectangle((x-w-4,k,x+w+4,k+7),'#090819','#6d273b')
        for i in (-9,0,9):
            d.polygon([(x+i,k+11),(x+i-3,k+20),(x+i-3,k+45),(x+i+3,k+45),(x+i+3,k+20)],'#9b1d28','#eb5a35')
            d.line((x+i,k+23,x+i,k+39),gold,2)
        ember(x,k+29,6)
for sign in (-1,1):
    for i in range(8):tower(192+sign*(30+19*i),rng.randrange(237,320),13,True)
    tower(192+sign*139,211,24)
    tower(192+sign*89,126,30)
d.rectangle((127,345,257,510),'#130e20')
for i in range(128,258,16):d.rectangle((i,334,i+8,345),'#191121','#672231')
for r,c in [(68,'#3c1c31'),(63,'#0a0715'),(57,'#622139'),(54,gold),(51,'#170b22'),(44,'#38162a'),(42,'#080516'),(29,'#591931'),(25,'#170919')]:
    d.polygon([(192,430-r*1.33),(192-r,432),(192-r,508),(192+r,508),(192+r,432)],c)
for i in (-1,1):
    d.line((192,360,192+i*53,432),gold,3)
    for j in range(4):ember(192+i*(j*13),361+j*17,5)
    d.rectangle((192+i*33-2,434,192+i*33+2,510),'#952435')
d.polygon([(0,768),(0,506),(384,506),(384,768)],'#100c1a')
for i in range(13):
    y=507+i*i*2
    d.line((0,y,384,y),'#43162b',2)
for i in range(-9,10):d.line((192+i*10,506,192+i*80,768),'#42132a')
for r,c in [(20,gold),(18,'#531127'),(15,'#a11435'),(14,'#601129')]:
    d.polygon([(192-r,506),(192+r,506),(192+r*7,768),(192-r*7,768)],c)
for sign in (-1,1):
    for i in range(6):
        x=192+sign*(38+i*i*6);y=508+i*i*7;r=4+i*2
        d.rectangle((x-r,y-r*4,x+r,y),'#100a19','#92313b')
        d.rectangle((x-r,y-r*4,x+r,y-r*3),gold)
        ember(x,y-r*4,r+3)
scene.alpha_composite(light.filter(ImageFilter.GaussianBlur(10)))
mist=Image.new('RGBA',scene.size)
pen=ImageDraw.Draw(mist)
for _ in range(320):
    x=rng.randrange(W);y=rng.choice([183,296,468,536,620])+rng.randrange(-38,39)
    r=rng.randrange(12,85);alpha=rng.randrange(25,152)
    for dx in (-W,0,W):pen.ellipse((x+dx-r,y,x+dx+r,y+r//9),(255,227,234,alpha))
texture('environment/rift_mist',mist.filter(ImageFilter.GaussianBlur(5)))
for away in [False,True]:
    # RiftMesh reveals the stationary landscape through a moving aperture.
    frame=scene
    if away:
        r,g,b,a=frame.split()
        frame=Image.merge('RGBA',(b,g,r,a))
    texture('environment/'+('return_rift' if away else 'castle_rift'),frame)

