"""Draw the independent marquetry background for the six-slot flower box."""
from pathlib import Path
from PIL import Image, ImageDraw
from random import Random

canvas = Image.new("RGBA",(176,149))
d = ImageDraw.Draw(canvas)
rng = Random(70)
def rim(x,y,w,h,r,colors):
    for i,c in enumerate(colors.split()):
        d.rounded_rectangle((x+i,y+i,x+w-1-i,y+h-1-i),max(0,r-i),"#"+c)
rim(0,0,176,149,7,"321d21 90502e efb463 683925 a16136")
for y in range(5,145):
    for x in range(5,170,17):
        d.line((x,y,x+rng.randrange(4,17),y),rng.choice(["#ac693a","#965331","#b77140"]))
rim(4,4,168,45,5,"512822 f1b65e 7a4129 144033 216051")
rim(5,51,166,67,3,"56281d f8c277 d68b50")
rim(5,121,166,22,3,"4a261d d89b50 603827")
for i in range(6):
    x=24+i*22
    rim(x,23,20,20,3,"ffc976 985332 35212a 49302c")
    d.line((x+3,42,x+16,42),"#ffe6a0")
for y in (66,84,102,124):
    for i in range(9):
        rim(7+i*18,y-1,18,18,1,"f6c97d 67392a 845033")
        d.line((9+i*18,y+1,20+i*18,y+1),"#633726")
for flip in [False,True]:
    def pt(x,y): return (175-x if flip else x,y)
    def line(x,y,u,v,c): d.line((pt(x,y),pt(u,v)),"#"+c)
    def leaf(x,y,s):
        for j,w in enumerate([0,1,2,2,2,1,0]):
            line(x+j,y+s*j-w,x+j,y+s*j+w,"80be67")
            line(x+j,y+s*j,x+j,y+s*j,"d5ed8a")
    line(12,34,20,16,"edbe64")
    line(20,16,49,12,"edbe64")
    line(49,12,57,14,"edbe64")
    leaf(10,30,1);leaf(17,34,-1);leaf(27,14,-1);leaf(34,14,1);leaf(42,13,-1)
    for x,y in [(18,16),(49,13),(12,41),(70,58)]:
        r=4 if x==18 else 2
        for dx,dy in [(0,-1),(1,0),(0,1),(-1,0)]:
            a,b=pt(x+dx*r,y+dy*r)
            d.ellipse((a-r+1,b-r+1,a+r-1,b+r-1),"#ff896c","#b63737")
            d.point((a,b-1),"#ffe1a0")
        a,b=pt(x,y)
        d.rectangle((a-1,b-1,a+1,b+1),"#ffcc44")
        d.point((a,b-1),"#fffbd9")
    line(74,58,87,58,"b46936")
    line(74,59,87,59,"f5b866")
    for x in (6,169):
        d.point(pt(x,145),"#fff2b9")
canvas.save(Path(__file__).resolve().parents[1]/"src/main/resources/assets/solarion/textures/gui/flower_case.png")
