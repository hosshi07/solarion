"""Original Solarion pixel glyphs and voxel models. Run from the repo root with Pillow."""
from PIL import Image, ImageDraw
from pathlib import Path
import json, math

assets = Path("src/main/resources/assets/solarion")
tex = assets / "textures"
atlas = Image.new("RGBA",(144,192))
ink="#271638"
white="#fffbe1"
gold="#ffca57"
# lead, shadow, body, light
mint=("#115865","#19a986","#58e5ab","#baffd5")
cyan=("#1f467c","#278bc8","#3be1f2","#bdffff")
pink=("#801849","#d32867","#ff6484","#ffd2b7")
violet=("#493080","#8446cc","#c089ff","#f6d2ff")
sun=("#913d23","#e98029","#ffd452","#fff6ae")
ruby=("#771032","#c51235","#ff343f","#ff9583")

def begin():
    global img,d
    img=Image.new("RGBA",(24,24))
    d=ImageDraw.Draw(img)
def line(points,c=gold,w=1):
    d.line(points,c,width=w)
def gem(points,p):
    d.polygon(points,p[1],ink)
    cx=sum(x for x,y in points)//len(points)
    cy=sum(y for x,y in points)//len(points)
    for i,a in enumerate(points):
        b=points[(i+1)%len(points)]
        color=p[3 if a[1]+b[1]<cy*2 and a[0]+b[0]<cx*2 else 2 if a[1]+b[1]<cy*2 else 1 if a[0]+b[0]<cx*2 else 0]
        d.polygon([a,b,(cx,cy)],color)
    line(points+[points[0]],p[0])
    line([points[0],(cx,cy)],p[3])
def jewel(x,y,r,p):
    gem([(x,y-r),(x+r,y),(x,y+r),(x-r,y)],p)
    d.point((x,y),white)
def spark(x,y,r=2,c=gold):
    line([(x-r,y),(x+r,y)],c)
    line([(x,y-r),(x,y+r)],c)
    d.point((x,y),white)
def ring(x,y,r,c=gold,start=0,end=360,w=1):
    d.arc((x-r,y-r,x+r,y+r),start,end,c,w)
def leaf(x,y,a,l,w,p):
    pts=[(0,0),(.18,-.66),(.64,-1),(1,0),(.62,.85),(.2,.6)]
    co,si=math.cos(a),math.sin(a)
    gem([(round(x+co*u*l-si*v*w),round(y+si*u*l+co*v*w)) for u,v in pts],p)
def flower(x,y,l,p):
    for i in range(7): leaf(x,y,i*math.tau/7-1.57,l,l*.32,p)
    jewel(x,y,3,sun)
def wings(y,p):
    for s in (-1,1):
        def pts(points):return [(11+s*x,y+dy) for x,dy in points]
        gem(pts([(0,0),(4,-5),(10,-7),(8,-1),(4,2)]),p)
        gem(pts([(1,1),(7,1),(8,4),(5,6)]),violet)
        line(pts([(1,0),(5,-1),(8,-5)]),white)
        line(pts([(1,1),(4,3),(6,3)]),gold)
def drop(x,y,p):
    gem([(x,y-9),(x+5,y),(x+5,y+4),(x,y+8),(x-5,y+4),(x-5,y)],p)
    line([(x,y-5),(x-3,y+1),(x-2,y+4)],p[3])
def heart(x,y,p):
    gem([(x,y-3),(x+3,y-6),(x+7,y-5),(x+8,y-1),(x,y+8),(x-8,y-1),(x-7,y-5),(x-3,y-6)],p)
    line([(x-6,y-2),(x-5,y-4),(x-3,y-4)],white)
def finish(index):
    if isinstance(index,int):
        atlas.paste(img,(24*(index%6),24*(index//6)))
    else:
        img.resize((48,48),Image.Resampling.NEAREST).save(tex/'item'/(index+'.png'))
        model={"parent":"minecraft:item/generated","textures":{"layer0":"solarion:item/"+index}}
        (assets/'models/item'/(index+'.json')).write_text(json.dumps(model,indent=2)+"\n")
# Survey: luminous eye, pulse, reliquary, divining prism, sickle, crescent
begin()
ring(11,11,9,violet[2],200,340);ring(11,11,9,violet[2],20,160)
gem([(1,11),(7,7),(14,6),(22,11),(15,16),(7,15)],cyan)
jewel(11,11,5,violet);spark(11,11,2,white);spark(18,4);spark(5,18,1)
finish(0)
begin();heart(11,11,pink)
line([(1,11),(7,11),(9,7),(12,15),(15,9),(16,11),(22,11)],white)
spark(18,4);finish(1)
begin()
gem([(3,10),(7,4),(16,4),(20,10),(19,19),(4,19)],violet)
line([(3,10),(20,10)],gold,2);line([(6,6),(6,18),(17,18),(17,6)],gold)
jewel(11,12,4,sun);spark(18,4);spark(5,3,1);finish(2)
begin();ring(11,11,9,violet[2],6,174)
gem([(11,2),(18,9),(11,20),(4,9)],cyan)
line([(4,9),(18,9),(11,19),(4,9)],white);spark(11,9,3);spark(19,5);finish(3)
begin()
line([(3,20),(16,7)],sun[0],3);line([(3,19),(16,6)],gold)
gem([(3,7),(10,2),(17,5),(21,13),(20,19),(16,11),(10,7)],mint)
leaf(8,15,0,10,3,mint);spark(15,7);finish(4)
begin();d.ellipse((2,2,20,20),violet[1],gold)
d.ellipse((8,0,23,15),(0,0,0,0));ring(14,8,7,violet[3],65,220)
spark(15,8,4);spark(20,4,1,white);spark(7,18,2,white);finish(5)
# Mana: rising tide, conserving seal, hourglass, twin currents
begin();drop(11,11,cyan);ring(11,12,9,gold,160,326);ring(11,12,9,violet[2],0,145)
line([(8,14),(11,11),(14,14)],white);spark(19,7);finish(6)
begin();wings(12,cyan);drop(11,11,violet);jewel(11,13,3,cyan);finish(7)
begin()
for y,s in [(4,1),(19,-1)]:
    gem([(5,y),(18,y),(11,y+s*8)],cyan)
    line([(4,y),(19,y)],gold,2);line([(7,y+s*2),(16,y+s*2)],white)
spark(11,11);spark(19,14,1);finish(8)
begin()
for i,p in enumerate([cyan,violet]):
    pts=[(2,11),(6,5),(15,5),(14,2),(21,7),(14,11),(15,8),(7,8)]
    gem([(x if not i else 23-x,y if not i else 23-y) for x,y in pts],p)
spark(11,11);finish(9)
# Combat
begin();gem([(12,1),(14,9),(22,6),(16,12),(21,18),(13,15),(10,22),(8,14),(1,15),(7,10),(4,4),(10,8)],pink)
line([(4,20),(19,3)],gold,2);spark(12,11,3,white);finish(10)
begin();gem([(11,2),(20,5),(18,15),(11,22),(4,15),(2,5)],cyan)
line([(11,3),(18,6),(16,14),(11,19),(6,14),(4,6),(11,3)],gold)
jewel(11,10,4,violet);finish(11)
begin();gem([(4,17),(1,8),(7,12),(10,1),(14,11),(20,5),(20,14),(12,22)],sun)
heart(11,13,ruby);line([(13,8),(10,12),(13,12),(10,18)],white);finish(12)
# Movement
begin();line([(1,10),(9,10)],mint[2]);line([(4,15),(13,15)],gold)
leaf(7,12,-.67,16,4,mint);leaf(10,15,-.52,12,3,cyan);leaf(11,18,-.36,9,2,mint)
jewel(7,15,4,sun);finish(13)
begin();gem([(20,2),(19,10),(14,15),(12,14),(12,17),(5,18),(6,10),(10,7),(10,9),(13,4)],cyan)
line([(2,21),(17,5)],gold);line([(3,21),(15,8)],white);spark(5,6);finish(14)
begin();wings(13,mint)
for y in (2,9):
    line([(6,y+5),(11,y),(16,y+5)],ink,4);line([(6,y+5),(11,y),(16,y+5)],gold,2)
spark(11,19);finish(15)
# Survival
begin();flower(11,11,10,mint)
line([(11,6),(11,16)],white,3);line([(6,11),(16,11)],white,3);spark(18,5);finish(16)
begin()
line([(5,21),(15,3)],gold,2)
for i in range(3):
    leaf(7+i*2,17-i*4,-1.98,8,2,sun);leaf(7+i*2,17-i*4,-.25,8,2,sun)
leaf(13,6,-.82,7,2,mint);finish(17)
begin()
for i in range(4): leaf(11,11,math.pi*.5*i+.78,11,5,mint)
jewel(11,11,4,sun);spark(18,4);finish(18)
# Transformation
begin();ring(11,11,9,violet[2],45,310,2)
gem([(14,1),(13,9),(20,9),(8,22),(10,13),(4,13)],sun);spark(11,11,2,white);finish(19)
begin()
for i in range(3): gem([(3+i*5,20),(5+i*5,10),(12+i*5,3),(9+i*5,11)],pink if i==1 else violet)
spark(6,7);finish(20)
begin();wings(12,violet);jewel(11,11,8,cyan);spark(11,11,4,white);spark(18,4);finish(21)
# Affinities
begin();leaf(11,19,-2.58,11,4,mint);leaf(11,19,-.6,12,4,mint);flower(11,9,8,pink);finish(22)
begin()
for r in (9,6,3): ring(11,11,r,cyan[2] if r==6 else violet[2],r*30,r*30+280,2)
spark(11,11,2,white);spark(18,6);finish(23)
begin();ring(11,11,7,sun[2]);wings(11,sun);jewel(11,11,8,sun);spark(11,11,4,white);finish(24)
begin();ring(11,11,8,pink[1],90,280,2)
gem([(16,1),(13,9),(21,7),(11,21),(10,14),(3,17),(8,6)],violet)
jewel(11,11,4,ruby);spark(18,16,2,pink[2]);finish(25)
# Branches in tier order: Nature, Space, Order, Chaos.
begin();ring(11,11,9,mint[2],-55,225,2);leaf(9,15,-.9,12,5,mint);spark(4,5);finish(26)
begin()
for i in range(3): line([(2+i*5,7),(8+i*5,11),(2+i*5,16)],cyan[3-i],2)
spark(17,4);finish(27)
begin();wings(11,sun);ring(11,11,9,sun[2]);spark(11,11,5,white);finish(28)
begin();drop(12,11,ruby);line([(2,12),(3,16),(11,21),(20,16),(21,12)],violet[2],2);spark(10,8);finish(29)
begin();flower(11,8,7,mint);line([(2,19),(6,16),(11,18),(16,16),(21,19)],gold,2);finish(30)
begin();wings(11,cyan);jewel(11,11,6,violet);spark(11,11,3,white);finish(31)
begin();heart(11,9,pink);gem([(3,8),(11,14),(20,8),(17,18),(11,22),(5,18)],sun);finish(32)
begin();ring(11,11,9,ruby[2]);jewel(11,11,6,violet);line([(4,4),(18,18)],gold);spark(11,11);finish(33)
begin()
for x in [4,11,18]: line([(x,3),(x+2,10),(x-2,16),(x,21)],mint[2],2)
jewel(11,11,5,sun);finish(34)
begin()
for sign in [-1,1]:
    leaf(11+sign*2,11,0 if sign>0 else math.pi,9,4,cyan)
spark(11,11,5,violet[3]);finish(35)
begin();drop(11,11,cyan);spark(11,12,4,white);spark(18,6);finish(36)
begin()
for i in range(3): line([(2,8+i*5),(7,5+i*5),(15,8+i*5),(21,5+i*5)],violet[i+1],2)
spark(13,8,3,ruby[2]);finish(37)
begin();ring(11,11,9,mint[2]);leaf(5,17,-1,15,5,mint);spark(17,6,4);spark(15,16,2,white);finish(38)
begin()
for i in range(3): ring(14,9,6+i*3,cyan[3-i],80,200,2)
spark(14,9,4,violet[3]);finish(39)
begin();gem([(2,5),(11,2),(21,5),(19,15),(11,22),(4,15)],sun);spark(11,10,6,white);finish(40)
begin();heart(11,11,ruby);line([(14,4),(10,10),(14,11),(9,19)],violet[3],2);finish(41)
begin();wings(11,mint);heart(11,11,mint);spark(11,10,4,white);finish(42)
begin();ring(11,11,10,violet[2]);ring(11,11,7,cyan[2]);jewel(11,11,6,cyan);spark(11,11,3);finish(43)
begin();ring(11,11,9,gold);line([(11,1),(11,21)],sun[3],3);spark(11,7,6,white);spark(5,16);spark(18,16);finish(44)
begin()
for i in range(6): leaf(11,11,math.pi*i/3,11,3,violet)
jewel(11,11,6,ruby);spark(11,11,3,white);finish(45)
atlas.save(tex/'gui/passives.png')
(tex/'mob_effect').mkdir(exist_ok=True)
atlas.crop((72,168,96,192)).resize((18,18),Image.Resampling.NEAREST).save(tex/'mob_effect/erosion.png')
begin();flower(11,11,11,ruby);jewel(11,11,5,sun);spark(11,11,3,white);spark(19,5);finish("guardian_core")
begin();gem([(3,21),(6,9),(12,3),(21,2),(20,10),(14,17)],pink)
line([(3,21),(12,12),(18,6)],gold,2);spark(12,11,4,white);spark(6,5);finish("guiding_petal")
begin();gem([(3,10),(19,10),(18,20),(5,20)],violet)
line([(4,12),(19,12)],gold,2);leaf(11,10,-2.4,11,3,mint);leaf(11,10,-.75,11,3,mint)
flower(11,8,7,pink);jewel(11,15,3,sun);finish("flower_box")

# Tiled enamel colours for three-dimensional objects
def tiles(name,colors,size):
    sheet=Image.new("RGB",(size*4,size*2))
    for i,p in enumerate(colors):
        for u in range(size):
            for v in range(size):
                k=(1 if (u*17+v*7+u*v)%17<6 else 2)
                if (u+v)%19==0:k=3
                if v%11==0:k=0
                if size==8 and i==6:k=3 if v+u in (5,6,10) else (1 if u in (0,7) else 2)
                if size==8 and i==0:k=[0,1,1,2,3,2,1,0][u]
                sheet.putpixel((i%4*size+u,i//4*size+v),tuple(bytes.fromhex(p[k][1:])))
    sheet.save(tex/(name+".png"))
tiles("entity/storage_bloom",[mint,violet,sun,sun,mint,pink,pink,violet],32)
tiles("item/red_flower_blade",[mint,ruby,sun,cyan,pink,violet,("#27736a","#57be99","#cdffdd","#fffecd"),sun],8)
elements=[]
def cube(x,y,z,w,h,t,tile,angle=0):
    u=tile%4*4;v=tile//4*8
    face={"uv":[u+.25,v+.5,u+3.75,v+7.5],"texture":"#blade"}
    el={"from":[x,y,z],"to":[x+w,y+h,z+t],"faces":{key:face for key in "up down east west north south".split()}}
    if angle:el["rotation"]={"origin":[8,2,8],"axis":"z","angle":angle}
    if tile==7:el["forge_data"]={"block_light":15,"sky_light":15}
    elements.append(el)
# Gilt handle, leaf-shaped cutting edge, central green rib
cube(7.15,-7,7.15,1.7,10,1.7,5)
for y in [-7,-5,-3,-1]:cube(7,y,7,2,.45,2,2)
cube(6.8,-7.8,6.8,2.4,1.4,2.4,2)
cube(6,2,7.55,4,13,.9,6)
cube(6.5,15,7.55,3,4,.9,6)
cube(7,19,7.55,2,2,.9,6)
cube(7.5,21,7.55,1,1.5,.9,6)
cube(7.77,22.5,7.65,.46,1.45,.7,6)
cube(7.3,3,7.35,1.4,14,1.3,0)
cube(7.7,16,7.34,.6,4,1.32,0)
for s in [-1,1]:
    cube(8+s*2-.25,4,7.5,.5,11,1,2)
    cube(8+s*3.5-2,1,7,4,1.5,2,0,s*22.5)
    cube(8+s*5.5-.8,1,7,1.6,1.6,2,2,s*22.5)
# Two layers of scarlet petals on both faces of the guard
for angle in [0,45]:
    for s in [-1,1]:
        z=6 if angle==45 else 6.3
        cube(6.7,2+s*2.5-1.6,z,2.6,3.2,16-2*z,1,angle)
        cube(7,2+s*4-.45,z-.05,2,.9,16.1-2*z,4,angle)
        cube(8+s*2.5-1.6,.7,z,3.2,2.6,16-2*z,1,angle)
        cube(8+s*4-.45,1,z-.05,.9,2,16.1-2*z,4,angle)
cube(6.5,.5,5.7,3,3,4.6,2,45)
cube(7,1,5.35,2,2,5.3,7)
cube(7.55,.6,5.25,.9,2.8,5.5,7)
def view(rot,move,scale):
    return {"rotation":rot,"translation":move,"scale":[scale]*3}
displays={"gui":view([12,-23,-42],[0,.3,0],.62),"ground":view([0,0,0],[0,3,0],.39),
          "fixed":view([0,180,0],[0,0,0],.55)}
for hand in ("righthand","lefthand"):
    displays["firstperson_"+hand]=view([0,-32,12],[-.25,7,-2],.59)
    displays["thirdperson_"+hand]=view([0,65,5],[0,8,1],.84)
model={"parent":"minecraft:block/block","textures":{"blade":"solarion:item/red_flower_blade","particle":"#blade"},
       "display":displays,"elements":elements}
(assets/"models/item/red_flower_blade.json").write_text(json.dumps(model,separators=(",",":"))+"\n")
