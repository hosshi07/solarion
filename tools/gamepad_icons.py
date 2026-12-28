"""Rebuild the 17 controller glyphs, ordered like GLFW + LT, RT."""
import json
from pathlib import Path
from PIL import Image, ImageDraw

root = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/solarion'
atlas = Image.new('RGBA', (17*16, 12))
letters = dict(A='25755', B='65656', X='55255', Y='55222', L='44447', R='65655', S='74217', T='72222')
for n, word in enumerate('A B X Y LB RB - - - LS RS - - - - LT RT'.split()):
    tile = Image.new('RGBA', (16, 12))
    g = ImageDraw.Draw(tile)
    fill = ['#8bea94','#ff807f','#76cbff','#ffdd76'][n] if n<4 else '#e0ebff'
    ink = '#11162c'
    width = 11 if len(word)==1 else 14
    g.rounded_rectangle((0,0,width,11),radius=5 if n<4 else 3,fill=fill,outline=ink)
    if word!='-':
        for i,letter in enumerate(word):
            for y,bits in enumerate(letters[letter]):
                for x in range(3):
                    if int(bits)&(4>>x):
                        g.point(((width+1-4*len(word))//2+4*i+x,3+y),ink)
    elif n==6:
        for x,y in [(2,2),(4,4)]:
            g.rectangle((x,y,x+5,y+4),fill=fill,outline=ink)
    elif n==7:
        for y in (3,5,7):
            g.line((3,y,8,y),fill=ink)
    elif n==8:
        g.ellipse((3,3,8,8),outline=ink)
    else:
        g.polygon([(5,2),(9,6),(7,6),(7,9),(4,9),(4,6),(2,6)],fill=ink)
        tile=tile.crop((0,0,12,12)).rotate(-90*(n-11))
    atlas.paste(tile,(16*n,0))
for folder in ('font','textures/font'):
    (root/folder).mkdir(exist_ok=True,parents=True)
atlas.save(root/'textures/font/gamepad.png')
provider=dict(type='bitmap',file='solarion:font/gamepad.png',height=10,ascent=8,
              chars=[''.join(chr(0xe100+i) for i in range(17))])
(root/'font/gamepad.json').write_text(json.dumps(dict(providers=[provider]),indent=2)+'\n')
