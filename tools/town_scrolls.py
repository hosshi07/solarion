"""Pixel art for the archivist. Run from the repository root with Pillow."""
from pathlib import Path
import json
from PIL import Image, ImageDraw

root = Path(__file__).resolve().parents[1] / "src/main/resources/assets/solarion"
seals = {
    "petal": ("cf3979", "ffacc4", "0101011111011101011101010"),
    "forest": ("287956", "86fcc1", "0010001110111110111000100"),
    "cemetery": ("52609a", "b8d6ff", "0010011111001000010000100"),
    "ruin": ("a13041", "ff9571", "0010001110111110101001010"),
    "astral": ("62319b", "c497ff", "0010000100111110010000100"),
    "shrine": ("c64c18", "ffd969", "1111101010111110101001010"),
}
for key,(ribbon,gem,symbol) in seals.items():
    im=Image.new("RGBA",(32,32))
    d=ImageDraw.Draw(im)
    def poly(pts,c):d.polygon(pts,fill="#"+c)
    def line(pts,c):d.line(pts,fill="#"+c)
    ink="381f2b"
    poly([(1,22),(21,2),(26,2),(30,6),(30,10),(10,30),(5,30),(1,26)],ink)
    poly([(2,23),(22,3),(25,3),(29,7),(29,10),(10,29),(6,29),(2,26)],"b37345")
    poly([(2,23),(22,3),(25,3),(28,6),(7,27)],"f2c57f")
    poly([(3,22),(21,4),(24,4),(5,24)],"fff3bc")
    line([(8,27),(27,8)],"da944e")
    for k in (0,1,2,3):
        line([(20-k*2,9+k*2),(22-k*2,11+k*2)],"966045")
    line([(19,6),(24,11),(24,13)],"ac6540")
    line([(21,4),(26,9),(26,11)],"fff6cb")
    poly([(2,23),(6,23),(10,27),(10,29),(6,29),(2,26)],"75402d")
    line([(3,25),(5,24),(8,27),(7,28),(5,27)],"ffdf9b")
    poly([(12,12),(15,9),(23,17),(19,21),(11,15)],ink)
    poly([(12,13),(15,10),(22,17),(19,20)],ribbon)
    line([(13,13),(15,11),(17,13)],gem)
    for x,y in [(18,18),(21,16)]:
        poly([(x-2,y),(x+2,y-1),(x+5,y+8),(x+1,y+6),(x-1,y+9)],ink)
        poly([(x-1,y),(x+1,y),(x+4,y+6),(x+1,y+5),(x,y+7)],ribbon)
    for size,color in [(6,ink),(5,"edac4e"),(4,ribbon)]:
        d.rounded_rectangle((16-size,16-size,16+size,16+size),radius=size-1,fill="#"+color)
    d.arc((11,11,21,21),175,280,fill="#fff1b3")
    d.arc((12,12,20,20),180,275,fill="#"+gem)
    for i,b in enumerate(symbol):
        if b=="1":d.point((14+i%5,14+i//5),fill="#ffefb0")
    item="chart_"+key
    im.save(root/"textures/item"/(item+".png"))
    (root/"models/item"/(item+".json")).write_text(json.dumps({"parent":"minecraft:item/generated","textures":{"layer0":"solarion:item/"+item}},indent=2)+chr(10))
