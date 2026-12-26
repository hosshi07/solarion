"""Generate the brass-bound lapidary bench, including its inset crystal dial."""
from PIL import Image,ImageDraw
from pathlib import Path
import json
root=Path(__file__).resolve().parents[1]/'src/main/resources/assets/solarion'
im=Image.new('RGB',(32,32),'#241734')
d=ImageDraw.Draw(im)
for k,c in enumerate(['#422945','#c68648','#f6ce78','#673e49','#43335b']):
    d.rectangle((k,k,31-k,31-k),outline=c)
for r,c in [(11,'#be8155'),(9,'#6c4a94'),(6,'#edba71')]:
    d.ellipse((16-r,16-r,16+r,16+r),outline=c)
for x in (4,27):
    for y in (4,27):
        d.rectangle((x-1,y-1,x+1,y+1),'#92fff9','#2397ae')
d.polygon([(16,5),(21,16),(16,27),(11,16)],'#50d6ea','#fce395')
d.polygon([(16,7),(20,16),(16,25)],'#7b48b4')
d.line((16,11,16,21),'#ffefcd')
im.save(root/'textures/block/magic_workbench.png')
parts=[]
def slab(a,b,key):
    parts.append({'from':a,'to':b,'faces':{face:{'texture':'#'+key} for face in ['north','south','west','east','up','down']}})
slab([0,0,0],[16,2,16],'dark')
slab([1,2,1],[15,3,15],'band')
slab([2,3,2],[14,12,14],'dial')
for x in (1,12):
    for z in (1,12):
        slab([x,2,z],[x+3,13,z+3],'dark')
        for y in (3,10):slab([x-.25,y,z-.25],[x+3.25,y+1,z+3.25],'band')
slab([0,12,0],[16,14,16],'dark')
slab([0,14,0],[16,15,16],'band')
slab([0,15,0],[16,16,16],'dial')
model={'parent':'minecraft:block/block','textures':{'particle':'#dark','dark':'minecraft:block/polished_blackstone','band':'minecraft:block/cut_copper','dial':'solarion:block/magic_workbench'},'elements':parts}
(root/'models/block/magic_workbench.json').write_text(json.dumps(model,indent=2)+'\n')
