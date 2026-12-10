"""Native Classic combat-profile poses; RGB in the arm maps encodes source pixel coordinates."""
from math import cos, hypot, radians, sin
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

def bow(frame, blood, with_arrow=True):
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
    if frame != 2 and with_arrow:
        nx, ny=nock
        end=(nx+28,ny+round((gy-ny)*28/max(1,gx-nx)))
        draw.line([nock,end],fill='#aa7546')
        draw.line([(nx,ny-1),(nx+3,ny)],fill='#ecdfc3')
        draw.point(end,fill='#d8dcd4')
    return im

# Trigger, elevation of the stock and forward hand under the stock, in combat-canvas pixels.
CROSSBOW_KEYS = [
    ((31, 43), 15, (45, 48)),
    ((28, 32), -6, (45, 34)),
    ((25, 31), -13, (43, 31)),
]
CROSSBOW_PROFILES = ("crossbow", "saradomincrossbow", "guthixcrossbow", "zamorakcrossbow")


def crossbow(frame, name):
    # Use the same native profile that the actual equipped item uses while walking.
    if name == "crossbow":
        source = Path(__file__).resolve().parents[1] / "god-crossbows/inputs/07.png"
    else:
        family = name.removesuffix("crossbow")
        source = OUT.parent / "god-crossbows" / family / "07.png"
    original = Image.open(source).convert("RGBA")
    trigger, angle, _ = CROSSBOW_KEYS[frame]
    # Register native stock just aft of the trigger; NEAREST preserves material masks.
    c, s = cos(radians(angle)), sin(radians(angle))
    tx, ty = trigger
    im = original.transform((W,H), Image.Transform.AFFINE,
                            (c, s, 23-c*tx-s*ty, -s, c, 52+s*tx-c*ty),
                            Image.Resampling.NEAREST)
    def project(x, y):
        return round(tx+c*(x-23)-s*(y-52)), round(ty+s*(x-23)+c*(y-52))
    if frame < 2:
        draw=ImageDraw.Draw(im)
        draw.line([project(24, 49), project(53, 52)],fill="#9a7749")
        draw.line([project(24, 48), project(27, 49)],fill="#e6d9b5")
        draw.line([project(51, 52), project(53, 52)],fill="#d4dcdf")
    return im


def shortbow(frame):
    # Both hands register exactly as the larger bow; shorten the stave about the grip.
    # Keep the nocked arrow horizontal and full length.
    im = bow(frame, False, with_arrow=False)
    grip, nock = KEYS[frame][0][2], KEYS[frame][1][2]
    gx, gy = grip
    compact = im.transform((W,H), Image.Transform.AFFINE,
                           (1,0,0,0,1.42,gy*(1-1.42)),Image.Resampling.NEAREST)
    if frame < 2:
        nx, ny = nock
        arrow_y=gy+round((ny-gy)/1.42)
        arrow=ImageDraw.Draw(compact)
        tip = (nx+28, arrow_y+round((gy-arrow_y)*28/max(1,gx-nx)))
        arrow.line([(nx,arrow_y),tip], fill="#aa7546")
        arrow.line([(nx,arrow_y-1),(nx+3,arrow_y)],fill="#ecdfc3")
        arrow.point(tip,fill="#d8dcd4")
    return compact


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    atlas=Image.new('RGBA',(W*3,H*3))
    for i,(front,back) in enumerate(KEYS):
        for row,layer in enumerate([torso_map(),map_arm(front),map_arm(back)]):
            atlas.paste(layer,(i*W,row*H))
        for name,blood in [('longbow',False),('leachingbow',True)]:
            bow(i,blood).save(OUT/f'{name}-{i}.png')
    atlas.save(OUT/'arm-map.png')
    cross_map = Image.new('RGBA',(W*3,H*3))
    for frame,(trigger,angle,support) in enumerate(CROSSBOW_KEYS):
        shortbow(frame).save(OUT/f'shortbow-{frame}.png')
        for name in CROSSBOW_PROFILES:
            crossbow(frame,name).save(OUT/f'{name}-{frame}.png')
        elbow = ((31,47), (33,42), (32,41))[frame]
        near_elbow = ((22,49), (13,46), (13,44))[frame]
        maps = [torso_map(), map_arm(((23,30),elbow,support)), map_arm(((23,30),near_elbow,trigger))]
        for row,layer in enumerate(maps):
            cross_map.paste(layer,(frame*W,row*H))
    cross_map.save(OUT/'crossbow-arm-map.png')

if __name__=='__main__':
    main()
