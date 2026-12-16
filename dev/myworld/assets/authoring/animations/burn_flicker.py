"""Original Burn pulse. One horizontal strip of transparent 16px cells."""
from pathlib import Path
from PIL import Image

# Each row begins at the given x, the last row is anchored at y=13 unless offset.
poses = [
(0, [(8,'r'),(6,'r.oo'),(6,'ooyo'),(6,'ryyr'),(7,'rr')]),
(0, [(7,'r'),(7,'oo'),(8,'or'),(7,'oyo.r'),(5,'r.oyoo'),(5,'ooyyyo'),(5,'oyywyr'),(5,'rywwyo'),(6,'roor')]),
(0, [(9,'o'),(8,'or'),(7,'oo'),(7,'oyr'),(4,'o..oyo'),(5,'r..oyo.r'),(5,'oo.yyy.o'),(5,'oyoyyyoo'),(4,'royywwyyo'),(4,'roywwwyyr'),(5,'oywwwyo'),(6,'ryyyo'),(7,'rrr')]),
(0, [(7,'y'),(7,'o'),(10,'r'),(6,'o...o'),(6,'oo.oo'),(4,'r.ryooyr'),(5,'ooyyyyr'),(5,'oyywyyoo'),(5,'yywwyyo'),(5,'oywwwyo'),(6,'ryyyo'),(7,'ror')]),
(1, [(6,'o'),(10,'y'),(9,'o'),(7,'o'),(5,'r.oo'),(5,'o.yyo.r'),(5,'royyooo'),(6,'yywyyr'),(6,'oywyo'),(7,'ror')]),
(3, [(9,'o'),(6,'r'),(7,'o'),(7,'yo.r'),(6,'oyyo'),(7,'yo'),(7,'r')]),
(5, [(7,'o'),(9,'r'),(8,'y'),(7,'or')]),
(7, [(8,'r'),(6,'r')])
]
colors = dict(r='#c43c1c', o='#ff741b', y='#ffca35', w='#fff4a5')
out = Path(__file__).resolve().parents[2]/'runtime/animation/core/Burn Flicker.png'
sheet = Image.new('RGBA',(len(poses)*16,16))
for frame,(rise,rows) in enumerate(poses):
    for y,(x,row) in enumerate(rows,14-rise-len(rows)):
        assert y >= 0 and x+len(row)<=16
        for i,mark in enumerate(row):
            if mark!='.':
                sheet.putpixel((frame*16+x+i,y),tuple(bytes.fromhex(colors[mark][1:]))+(255,))
sheet.save(out)
