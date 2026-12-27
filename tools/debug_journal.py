from pathlib import Path
from PIL import Image

# A gold-bound violet folio, turquoise eye and a pair of ribbon bookmarks.
rows = [
'.........g......',
'....kkkkgwg...k.',
'..kkgpyykgkk.gwg',
'.kgppvvvpppgk.k.',
'.kyvvppgppvykk..',
'.kyvpgcwcgpypk..',
'.kyvgctktcgypk..',
'.kyvpgcwcgpypk..',
'.kyvpppgppvypk..',
'.kgppvvvvppgpk..',
'.kkgyyppyygkkk..',
'.kywkkggkkwwyk..',
'..kgywwwwyygk...',
'...kkgcrrkkk....',
'.....kc.kr......',
'.....k..k.......']
palette = dict(k='241435',p='653e96',v='382457',g='d48a39',y='ffda73',
               w='fffada',c='5df8fa',t='158fa3',r='ea5489')
im=Image.new('RGBA',(16,16))
for y,row in enumerate(rows):
    assert len(row)==16, (row,len(row))
    for x,key in enumerate(row):
        if key in palette: im.putpixel((x,y),tuple(bytes.fromhex(palette[key]))+(255,))
im.save(Path(__file__).resolve().parents[1]/'src/main/resources/assets/solarion/textures/item/debug_journal.png')
