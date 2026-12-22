"""Original 16px travel glyphs for the journal and map."""
from pathlib import Path
from PIL import Image, ImageDraw

sheet = Image.new('RGBA',(96,16))
gold,cream,ink,blue,aqua,light = '#f6b859','#ffefd0','#221942','#5556b8','#34dfd3','#bcfff0'
for n in range(6):
    img=Image.new('RGBA',(16,16))
    d=ImageDraw.Draw(img)
    if n==0:
        d.ellipse((1,1,14,14),fill=ink,outline=gold)
        d.ellipse((3,3,12,12),outline=blue)
        for x,y in [(7,0),(7,13),(0,7),(13,7)]:
            d.rectangle((x,y,x+2,y+2),cream)
        d.polygon([(3,12),(6,6),(12,3),(9,9)],aqua)
        d.polygon([(6,6),(12,3),(9,9)],'#ff727a')
        d.line((6,6,12,3),cream)
        d.rectangle((7,7,8,8),cream)
    if n==1:
        for x,y,c in [(2,10,blue),(6,7,aqua),(10,4,gold)]:
            d.rectangle((x,y,x+2,13),c)
            d.line((x,y,x+2,y),cream)
        d.line((1,14,14,14),gold)
        d.line((3,1,3,5),light)
        d.line((1,3,5,3),light)
    if n==2:
        d.ellipse((0,10,15,15),outline=gold)
        d.ellipse((3,11,12,14),outline=blue)
        d.polygon([(8,0),(13,5),(8,13),(3,5)],aqua,outline=light)
        d.polygon([(8,1),(8,12),(12,5)],blue)
        d.line((8,1,8,11),cream)
        d.line((4,5,12,5),light)
        d.point((1,3),cream); d.point((14,8),cream)
    if n==3:
        d.polygon([(0,13),(3,6),(6,3),(10,3),(15,13)],blue,outline='#bfa0ef')
        d.polygon([(3,13),(6,7),(9,6),(12,13)],ink)
        d.line((1,13,14,13),gold)
        for x,y in [(4,5),(11,3),(13,6)]:
            d.polygon([(x,y-2),(x+1,y),(x,y+2),(x-1,y)],aqua)
            d.point((x,y),cream)
    if n==4:
        d.polygon([(1,5),(8,1),(14,5)],gold,outline=cream)
        for x in [3,7,11]:
            d.rectangle((x,6,x+1,11),blue)
            d.line((x,6,x,11),light)
        d.rectangle((2,12,13,13),gold)
        d.line((0,14,15,14),cream)
        d.rectangle((7,3,8,4),aqua)
    if n==5:
        d.line((4,1,4,14),cream)
        d.line((2,14,7,14),gold)
        d.polygon([(5,2),(14,2),(11,5),(14,8),(5,8)],'#ef7486',outline=gold)
        d.rectangle((7,4,8,5),cream)
    sheet.paste(img,(16*n,0))
sheet.save(Path(__file__).resolve().parents[1]/'src/main/resources/assets/solarion/textures/gui/travel.png')
