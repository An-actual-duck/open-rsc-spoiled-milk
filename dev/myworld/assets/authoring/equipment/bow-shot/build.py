"""Native Classic combat-profile poses; RGB in the arm maps encodes source pixel coordinates."""
from math import hypot
from pathlib import Path
from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parents[3] / 'runtime/sprites/equipment/bow-shot'
W, H = 84, 102
# Each arm has shoulder, elbow and fist centers. Body frame 17 supplies the anatomy
# and equipped material. Both hands meet the arrow line through the bow grip.
SOURCE = ((23, 30), (30, 43), (45, 43))
KEYS = [
    (((23, 30), (31, 42), (43, 38)), ((23, 30), (21, 44), (36, 38))),
    (((23, 30), (36, 34), (49, 32)), ((23, 30), (11, 38), (28, 30))),
    (((23, 30), (36, 34), (49, 32)), ((23, 30), (9, 36), (21, 28))),
]

def map_arm(points):
    layer = Image.new('RGBA', (W, H))
    for segment in (0, 1):
        (ax, ay), (bx, by) = points[segment:segment+2]
        (sx, sy), (tx, ty) = SOURCE[segment:segment+2]
        length, native = hypot(bx-ax, by-ay), hypot(tx-sx, ty-sy)
        dx, dy = (bx-ax)/length, (by-ay)/length
        ux, uy = (tx-sx)/native, (ty-sy)/native
        for y in range(20, 51):
            for x in range(4, 55):
                along, across = (x-ax)*dx+(y-ay)*dy, -(x-ax)*dy+(y-ay)*dx
                # Keep the elbow round and retain only the actual source fingers beyond the wrist.
                fraction = max(0, min(1, along/length))
                radius = (4.1 - 1.5*fraction) if segment == 0 else (2.6 if fraction < .78 else 3.6)
                if hypot(along-length*fraction, across) > radius:
                    continue
                source_along = along / length * native
                px, py = round(sx+ux*source_along-uy*across), round(sy+uy*source_along+ux*across)
                layer.putpixel((x, y), (px+1, py+1, 1, 255))
    return layer

def torso_map():
    layer = Image.new('RGBA', (W, H))
    for y in range(H):
        for x in range(W):
            if 35 <= y <= 46 and x >= 31:
                continue
            # Fill the narrow strip of jersey exposed by the lifted near arm.
            sx = 18 if 35 <= y <= 45 and 20 <= x < 31 else x
            layer.putpixel((x,y), (sx+1, y+1, 1, 255))
    return layer

def bow(frame, blood):
    im = Image.new('RGBA', (W, H))
    draw = ImageDraw.Draw(im)
    grip, nock = KEYS[frame][0][2], KEYS[frame][1][2]
    gx, gy = grip
    upper, lower = ((-11,-28),(-3,30)) if frame==0 else ((-12,-25),(-11,27))
    if frame == 2:
        upper, lower, nock = (-7,-29),(-6,30),(gx-4,gy)
    tip = lambda p: (gx+p[0],gy+p[1])
    string = '#b83f46' if blood else '#e7dfdb'
    draw.line([tip(upper),nock,tip(lower)], fill=string)
    for (endx,endy) in (upper,lower):
        sign = 1 if endy>0 else -1
        path=[(gx,gy),(gx+1,gy+sign*8),(gx,gy+sign*15),
              (gx+endx//2,gy+sign*(abs(endy)-6)),tip((endx,endy))]
        draw.line(path,fill='#9a9a9a',width=2)
        draw.line([(x+1,y) for x,y in path[1:]],fill='#e3e3e3')
    draw.line([(gx,gy-2),(gx,gy+2)],fill='#755038',width=2)
    if frame != 2:
        nx, ny=nock
        end=(nx+28,ny+round((gy-ny)*28/max(1,gx-nx)))
        draw.line([nock,end],fill='#aa7546')
        draw.line([(nx,ny-1),(nx+3,ny)],fill='#ecdfc3')
        draw.point(end,fill='#d8dcd4')
    return im

def main():
    OUT.mkdir(parents=True, exist_ok=True)
    atlas=Image.new('RGBA',(W*3,H*3))
    for i,(front,back) in enumerate(KEYS):
        for row,layer in enumerate([torso_map(),map_arm(front),map_arm(back)]):
            atlas.paste(layer,(i*W,row*H))
        for name,blood in [('longbow',False),('leachingbow',True)]:
            bow(i,blood).save(OUT/f'{name}-{i}.png')
    atlas.save(OUT/'arm-map.png')

if __name__=='__main__':
    main()
