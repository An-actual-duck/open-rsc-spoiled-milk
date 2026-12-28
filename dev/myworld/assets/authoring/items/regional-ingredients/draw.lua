-- Original, native-resolution Aseprite recipe. All coordinates are on 48 x 32.
local out = assert(app.params.out, "supply an empty out directory")
local sprite, image, ink = nil, nil, {}
local function palette(colors)
  for key,hex in colors:gmatch("(%S):(%x%x%x%x%x%x)") do
    ink[key]=app.pixelColor.rgba(tonumber(hex:sub(1,2),16),
      tonumber(hex:sub(3,4),16),tonumber(hex:sub(5,6),16),255)
  end
end
local function layer(label)
  local l
  if sprite then l=sprite:newLayer() else
    sprite=Sprite(48,32,ColorMode.RGB)
    l=sprite.layers[1]
  end
  l.name=label
  image=sprite:newCel(l,1,Image(48,32,ColorMode.RGB),Point(0,0)).image
end
local function dot(c,x,y)
  assert(x>=0 and x<48 and y>=0 and y<32,x..","..y)
  image:putPixel(x,y,assert(ink[c],c))
end
local function rows(x,y,pattern)
  for r in pattern:gmatch("%S+") do
    for i=1,#r do
      local key=r:sub(i,i)
      if key~="." then dot(key,x+i-1,y) end
    end
    y=y+1
  end
end
local function line(c,points)
  for i=3,#points,2 do
    local x,y=points[i-2],points[i-1]
    local dx,dy=points[i]-x,points[i+1]-y
    local length=math.max(1,math.abs(dx),math.abs(dy))
    for j=0,length do
      dot(c,x+math.floor(dx*j/length+.5),y+math.floor(dy*j/length+.5))
    end
  end
end
local function shape(c,p)
  for y=0,31 do
    local xs={}
    for i=1,#p,2 do
      local j=i%#p+2
      if j>#p then j=1 end
      local a,b=p[i+1],p[j+1]
      if (a<=y and y<b) or (b<=y and y<a) then
        table.insert(xs,p[i]+(p[j]-p[i])*(y-a)/(b-a))
      end
    end
    table.sort(xs)
    for i=1,#xs,2 do
      for x=math.ceil(xs[i]),math.floor(xs[i+1]) do dot(c,x,y) end
    end
  end
  line(c,p)
  line(c,{p[#p-1],p[#p],p[1],p[2]})
end
local function save(name,variant)
  local base=out.."/"..name
  assert(not app.fs.isFile(base..".png"),"use a fresh folder")
  if not variant then sprite:saveAs(base..".aseprite") end
  sprite:saveCopyAs(base..".png")
  sprite:close()
  sprite=nil
end

-- Each catch uses the same silhouette for the three Cooking states.
local catches={
  ayu={
    "k:1f2c30 d:344e4a m:578070 l:98ad89 s:aabbba h:dae3d2 w:f7fff5 f:c49934 a:f6cf52",
    "k:352218 d:673516 m:a75d22 l:db8c35 s:cf9756 h:f3bf6e w:ffe6a4 f:99411b a:ffd262"},
  catfish={
    "k:182031 d:2c3a4d m:495972 l:728491 s:939fa2 h:bec4ad w:e3e6ca f:405774 a:b4c69e",
    "k:311b16 d:66311d m:904827 l:c27b47 s:df9256 h:eeb26d w:f9ce93 f:724124 a:ffb248"},
  squid={
    "k:472743 d:803d62 m:ad5573 l:d47f95 s:e397a0 h:ffc2bc w:ffebe0 f:964267 a:f3ad9d",
    "k:613021 d:a05127 m:cb7747 l:e9a76c s:f7c295 h:ffe0bb w:fff2de f:b85a31 a:eb935e"}
}
local burnt="k:141324 d:1d1b2b m:282536 l:393341 s:433a3e h:504949 w:6c5a50 f:312630 a:453033"
local function ayu()
  layer("Forked tail and fins")
  shape('f',{35,14,45,9,42,16,45,22,35,17})
  line('a',{37,14,44,10})
  line('d',{38,16,44,21})
  rows(16,6,[[
     .....d
     ....fd
     ...afd
     ..aaffd
     .afffffd
     fffddddd]])
  rows(13,19,[[
   fff....ffff.....fffff
   .fad....fffd.....fffd
   .ffad....fffd......ffd
   ..fd......ffd.......fd
   ...........fd]])
  layer("Olive back and silver flank")
  rows(2,10,[[
   ............mmmmmmmmmm
   .......mmllllllllllllmmmmm
   .....mllhhhhhhhhhhlllllllmmd..fm
   ...lhhhhhhmllllllllllllllllmmmmmmm
   ..hhhhhhlmmmmmmmmmmmmmmmllllllllllll
   .hwwkdhhhmllllllllllllllllllssssssss
   hhwkkdhhhlhsssshhhhhhhhhhhhhhssssssss
   mhhlwhhhhlhsshhhhhhhhhhhhhhhhsssssss
   .hhwwwwwhshhwwwwwwwwwwwwwhhhhhsss
   ...shhhhshhsssshhhhhhhhhhsssss
   ......ssssssssssssssssssss
   ..........dddddddddd]])
  layer("Gold shoulder mark and pectoral fin")
  rows(12,15,[[
    ..aa
    .aaaf
    ..ffaf
    ...dmmd
    .....dd]])
end
local function catfish()
  layer("Tail and fins")
  shape('d',{31,14,44,9,43,13,41,16,44,21,33,18})
  line('m',{35,14,43,11})
  shape('m',{13,11,18,5,20,7,21,10,29,10,34,13,28,15})
  line('l',{15,10,18,5})
  shape('d',{16,20,22,26,30,23,36,18})
  layer("Broad flat head and tapered body")
  shape('m',{3,16,6,12,12,10,23,10,33,13,39,14,39,17,30,20,17,23,7,22,4,20})
  shape('l',{4,15,9,11,17,10,24,11,29,13,17,12,10,14})
  line('s',{8,12,13,11,17,11})
  shape('d',{3,17,10,16,18,17,30,16,39,15,37,18,26,21,12,22,5,20})
  shape('h',{4,19,13,19,18,20,27,19,34,18,25,21,16,22,8,22})
  line('s',{8,22,16,23,23,22})
  rows(8,13,[[
   .kk
   kwkk.mmm
   .kk...dd
   .......d
   ......dd]])
  line('k',{3,17,9,17,11,18})
  rows(16,17,[[
   .llll
   .mmmlmm
   .dmmmmff
   ..dmmmmff
   ...ddmmmf
   .....ddddd]])
  layer("Barbels")
  line('d',{6,16,3,15,1,16,1,20})
  line('k',{8,17,5,19,3,23,1,24})
  line('d',{9,19,10,21,9,25,7,27})
  line('h',{7,19,6,22,5,23})
end
local function squid()
  layer("Fins")
  shape('m',{17,11,20,4,26,2,33,4,37,9,35,15,29,17})
  line('l',{18,10,21,5,27,3})
  shape('d',{29,15,35,8,36,13,34,16})
  layer("Arms")
  line('d',{17,20,12,21,9,24,7,24,6,23,6,21})
  line('l',{18,19,13,20,8,23,7,22})
  line('m',{18,20,14,20,9,19,6,19,4,21})
  line('h',{14,21,10,20,6,20,4,22})
  line('d',{20,22,14,25,13,28,10,29,8,28})
  line('s',{19,22,13,25,12,27,9,28})
  line('l',{21,22,19,25,18,28,16,30,14,30})
  line('d',{22,22,20,26,19,28,17,30})
  line('m',{22,21,24,25,29,26,31,24})
  line('h',{23,21,25,24,29,25})
  line('s',{21,23,23,28,26,29})
  layer("Mantle")
  shape('l',{15,14,19,10,29,4,32,3,33,7,30,14,24,21,21,20})
  shape('s',{16,14,20,10,30,4,32,4,26,11,20,17})
  shape('h',{17,13,22,9,28,6,24,10,19,15})
  line('w',{19,12,23,9})
  shape('m',{24,19,29,11,32,6,31,12,26,19,24,21})
  line('d',{16,14,21,16,24,20})
  rows(13,14,[[
     ...ww
     ..whhhl
     .whhhhhl
     hhhaahhhl
     shkwwkshlm
     .wkkkkshlm
     .hskkdslm
     ..shhhmm
     ....lm]])
end
for _,fish in ipairs({'ayu','catfish','squid'}) do
  for state,prefix in ipairs({'raw','cooked','burnt'}) do
    palette(catches[fish][state] or burnt)
    if fish=='ayu' then ayu() elseif fish=='catfish' then catfish() else squid() end
    if state==2 then
      layer("Grill marks")
      if fish=='squid' then
        for i=0,2 do line('m',{20+i*3,12-i*2,23+i*3,15-i*2}) end
      else
        for i=0,2 do line('m',{21+i*4,14,19+i*4,18}) end
      end
    end
    save(prefix.."-"..fish)
  end
end
-- Gathered food and ordinary bamboo
local green="g:246421 v:348728 l:62ac2e a:9acc41 b:cfeb6e d:114223"
local straw="k:734216 o:ac6a23 y:daa23b s:efcb68 h:fff198 w:fff9d8"
palette(green.." "..straw)
layer("Cut rice stems")
for _,p in ipairs({{9,27,25,7,29,5,33,6},{11,28,23,17,32,13,37,14},{10,26,14,13,19,6,23,5}}) do
  line('o',p)
  for i=1,#p,2 do p[i]=p[i]+1 end
  line('s',p)
end
layer("Drooping panicles")
local function panicle(x,y)
  rows(x,y,[[
    ...sssyy
    .hs..hhsy
    hsy.sysshsy
    sy..hs.ysyhsy
    y...sy..hs.ys
    ....y...sy..hy
    .........y..sy
    .............o]])
end
panicle(18,4)
panicle(28,5)
panicle(32,13)
layer("Blade and tie")
shape('l',{10,26,13,21,24,13,18,20})
line('g',{11,26,18,20,23,15})
line('v',{13,25,21,21,28,21})
rows(10,20,[[kk
okkk
.ookkk
..ooyko
....oo]])
save('rice')
layer("Pods")
rows(9,5,[[
 .........................vg
 ....................laaavg
 .................llabbaalg
 ...............glabaalllvg
 .............glaabalgvvvg
 ............glblallvgggg
 ..........gvalallvgdg
 ........glablallvggd
 ......vlablallvggd
 .....vlablallvgd
 ....gllbalvvggd
 ...gvlllvvggd
 ..gggvvvggd
 ggggggggd]])
line('v',{14,17,23,11,29,8})
line('a',{7,18,10,16,11,16})
layer("Loose soybeans")
for _,p in ipairs({{24,16},{14,20},{29,21}}) do rows(p[1],p[2],[[
  ..sss
  .shhhsy
  shwhsyy
  shssyoy
  sssyoyy
  .syyyyo
  ..yooo]]) end
save("soybeans")

layer("Wasabi rhizome")
palette("r:7f8725 R:b4bb44 t:566123")
shape('r',{8,24,9,20,21,10,27,10,30,16,25,21,15,26,10,26})
shape('R',{9,22,19,13,26,11,23,16,13,25,9,25})
line('t',{9,26,13,27,19,25,25,22,29,17})
for i=0,3 do
  rows(10+3*i,20-2*i,[[.bb
  .aRt
  ..Rrt
  ...rt
  ....rt]]) end
line('r',{10,25,6,28,4,28})
line('r',{14,26,12,29,9,29})
line('t',{22,21,21,24,20,25})
layer("Heart leaves")
line('l',{23,13,24,6,22,3})
line('v',{25,14,28,6,32,4})
line('g',{27,17,32,12,37,10})
rows(27,2,[[
 .lll..vvv
 laallvlllv
 lallallllvg
 llllavllvvg
 .vlvvalvvg
 ..vvvgagg
 ...gggag
 ......g]])
rows(29,10,[[
 ...vvv...vv
 ..vlalv.vllv
 ..llallvallvg
 ..lvllalvvvgg
 ...vvvvalvgg
 ....ggvvgag
 .......ggg]])
save("wasabi")

layer("Fruit")
palette("z:9d3210 r:c64a0c R:ed600a t:ff8617 T:ffae29")
rows(11,9,[[
 .......RRRRRRRRRRR
 ....RRttttttttttttRRR
 ..RttttttttttttttttRRRr
 .RttTTTTTTttttttttttRRRr
 RttTTThhTTttttttttttRRRRr
 RtTTThhTTtttttttttttRRRRr
 RtTTTTTTttttttttttttRRRRr
 RtTTTTtttttttttttttRRRRRr
 RttttttttttttttttttRRRRrr
 RtttttttttttttttttRRRRRrr
 .RtttttttttttttttRRRRRrr
 .RRttttttttttttRRRRRRrrr
 ..RRttttttttttRRRRRRrrr
 ..rRRRttttttRRRRRRRrrrz
 ...rRRRRRRRRRRRRRrrrrz
 ....rrRRRRRRRRRrrrrzz
 ......rrrrrrrrrrrzz
 ........zzzzzzzz]])
layer("Four pointed calyx")
rows(13,4,[[
 ..........kk
 ...........kk
 ...vg......kk.....gg
 ....vvgg...kg..ggv
 ....vvlvvvgvgvvvg
 ......gvlvvvlvgg
 .....gvvglggggvvvg
 ...gvvlvg..gggvvvvg
 ..gvlvgg......gggggg
 .gggg]])
save("persimmon")
layer("Bamboo shoot")
rows(11,3,[[
 ......................g
 ....................gvg
 ..................gvllv
 .................vvllgg
 ...............gggaggg
 .............llaaaavvg
 ............laaaaavvg
 ............lavvvggg
 .........yvgggggggl
 ........ysabaaaaalg
 .......ysbaaaaaavg
 .......yyaaaalllg
 .......lllvvvgggg
 .....ggggggllllvg
 ...ohhhhhbaaallvg
 ..ohhhhhhaaaallg
 .ohhhsssaaaallg
 .ohsssssaalllg
 oyssssssallvg
 .oysssyyllg
 ..oyyyyrvg
 ...oooogg
 .....gg]])
line('o',{10,22,11,24,14,26,17,26})
save('bamboo-shoot')
local function culms(lunar)
  if lunar then palette("g:506891 v:92b3ca l:cce6f2 a:feffff b:ffce53 d:354a6f") end
  for _,p in ipairs({{8,19},{14,23}}) do
    layer("Cut stalk")
    local x,y=p[1],p[2]
    shape('g',{x-1,y,x+26,y-15,x+29,y-13,x+29,y-10,x+2,y+5})
    shape('v',{x-1,y,x+26,y-15,x+28,y-13,x+2,y+2})
    line('l',{x,y,x+26,y-15})
    line('d',{x+3,y+5,x+29,y-10})
    for i=0,2 do
      rows(x+7+i*9,y-5-i*5,[[db
      .bb
      ..bb
      ...bg
      ...bg
      ...bg
      ..bg]])
    end
    rows(x-2,y,[[.yyy
     yswwy
     ykooyy
     yskoyy
     .yyyy
     ..oo]])
  end
end
culms(false)
save("bamboo-stalks")
culms(true)
save("moon-bamboo")
palette(green)
-- Cut garden flowers
local function cutting()
  layer("Stem and leaves")
  shape('g',{16,26,19,21,22,20,21,25,14,29})
  line('v',{11,29,17,25,25,17,28,11})
  line('g',{14,28,20,23,28,14})
  shape('g',{16,26,23,21,31,21,27,25,21,26})
  line('l',{18,25,25,22,30,21})
  shape('v',{17,23,13,21,11,15,15,17,18,21})
  line('l',{17,22,13,18,11,15})
end
cutting()
palette("p:4b237c P:8037ba u:a46be5 U:ceacfc V:3c2266")
layer("Standard and falls")
rows(15,2,[[
 ...........pu
 ..........pUuu....P
 .......PP.UUuPP..Puu
 ......PUuPUUuuP.PuUu
 ......uuuuuuuPPPuUuP
 ...uu..uPuuPpPPuuuP
 .uUuuuu.uPuPppPuuP
 PUuPpPPuPPpuPpPPpPu
 PpVVpPppPyhyPPuuuuuu
 V.....ppyyhyyPPpPpuUu
 .....pPPyPPpyPPpVVVpp
 ....pPuuPPppPyuPp...V
 ....PuUuPp.pPuuPp
 ...PuuuPp..VPuUuPp
 ...puuPp....pPuuPp
 ....ppp......pPPp
 ..............pp]])
save("iris")
cutting()
palette("p:760f2a P:ae1334 u:e1243c U:ff6660 r:f3474b")
layer("Camellia petals")
rows(17,4,[[
 ........ruuuu
 .....UUurrruurrr
 ...rrrUUrruurrrrP
 ..rurrruuPPuuUUuuP
 ..uUuuPPurruPPuuuuP
 .rUruPuUurruuuPPrur
 .ruuPuuruPPuurPPPruP
 uruPurrpyshyrPrPPPup
 UuuPuPPshhyyPuurrPup
 rruuPuPyyyoPuruPuuPp
 .uuurpPuPPPurPPuPPp
 .PurruPuuuPPPuPPPpp
 ..PuuruPPPPuruuPpp
 ...PPPrUurrruUPpp
 ....ppPuuuuuPPpp
 .......pppppp]])
save("camellia")
palette("p:95789c P:e6bcce u:fce2e8 U:ffffff")
layer("Forked stem")
line('g',{8,28,17,22,24,13,34,6,38,7})
line('v',{12,26,21,16,28,10,34,6})
line('g',{18,20,16,14,17,13,21,12})
line('v',{24,13,24,9,21,7,18,7})
line('g',{30,9,32,13,32,17})
shape('v',{11,26,18,16,18,21})
shape('g',{14,26,25,19,21,25})
line('l',{12,27,20,23,24,20})
layer("Hanging bells")
for _,p in ipairs({{11,7},{17,13},{29,16},{34,7},{24,11}}) do rows(p[1],p[2],[[
   ..gg
   .uUUu
   .UUUuP
   .UUUuP
   uUUUuuP
   UuUuuPp
   ...y]]) end
save("white-bells")

-- Sacred lotus. Entire flower and an alternative picked petal.
palette("p:ae395f P:de668a u:f89eb4 U:ffcacf W:fff0e2")
layer("Rear petals")
rows(10,4,[[
  ..............u
  .............uWu
  ............uWWUu
  ...U........UWWUUu........u
  ...uUU.....uUWUUUu.....uUu
  ...uUWUu...uUUUUuu...uUUUu
  ....UUWUUu.uUUUuuu.uUWUUu
  ....uUUUUUuuuUuuuuuUUUUUu
  .....uuUUUuuuuuuuuuUUUuu
  .....PuuuuuPuPuuPuuuuuuP
  ......PPuuuPPPuuPPuuuPP
  .......pPPPPPPPPPPPPP]])
layer("Seed head")
rows(17,12,[[
 ...y..y..y
 ..yhhyhyyhhy
 .yyyyyhyhyyy
 oyssysyyshyyo
 .ooyyyyyyyoo
 ...oooooooo]])
layer("Lower petals")
rows(6,11,[[
 .......U.....................U
 .......uUu..................Uu
 Uu......UUUu..............UUUu...uU
 .uUUuu..uUUUu.....u......uUUu.uuUUu
 ..uUUUUuuuUUUu...uUu....uUUuuuUUUu
 ...uUUUUuuuUUuu.uUWUu.uuUUuuuUUUu
 ....PuuuuuPuuuuuUWWUUuuuUuPuuuuP
 .....PPuuuPPuuuuUUUUuuuuuPPuuPP
 .......pPPPpPPuuuUUuuuPPpPPPP
 ....uUuuuuPpPPPuuuuuuPPPpPuUuuuu
 ......uUuuuuPpPPuuuuPPpPuuuuuP
 ........PPuuuuPPPuuPPPuuuuPP
 ...........PPPPPpuupPPPPP
 ...............pPPPPp]])
save("sacred-lotus")
layer("Loose petals")
for _,p in ipairs({{10,5},{23,9},{16,14}}) do
 rows(p[1],p[2],[[
   ..........U
   .......uUWU
   .....uUUWWU
   ....uUUUUUu
   ...uUUUUUuP
   ..uUUUUuuuP
   .uUUUuuuuP
   .UUuuuuuPp
   .uuuuuPPp
   .PuuPPp
   .PPPp
   Ppp]]) end
save('lotus-petals')

layer("Spider lily stem")
line('v',{10,28,17,26,24,14,25,8})
line('g',{11,29,18,26,24,16})
palette("p:8a1023 P:c6101b u:f42520 U:ff5634")
layer("Recurved petals")
for _,p in ipairs({{23,13,13,13,10,17,11,20},{24,13,18,8,12,8,11,10},
 {25,12,29,6,34,7,35,10},{26,13,36,12,40,16,39,18},
 {25,14,31,16,32,20,30,22},{24,13,20,14,17,18,18,21}}) do
  line('p',p)
  for i=2,8,2 do p[i]=p[i]-1 end
  line('u',p)
  for i=2,6,2 do p[i]=p[i]-1 end
  line('U',p)
end
layer("Stamens")
for _,p in ipairs({{23,11,16,9,8,12},{24,12,21,6,17,3},{25,12,25,5,28,2},
 {26,12,36,8,40,9},{25,12,32,13,36,17},{24,12,23,16,24,19}}) do
  line('u',p)
  dot('y',p[5],p[6])
  dot('s',p[5]+1,p[6])
end
save("red-spider-lily")

palette("l:68ab50 v:368153 g:165e42 d:123b39")
layer("Branch")
line('o',{7,27,17,20,31,9,37,6})
line('k',{7,28,18,20,30,11,35,7})
line('k',{18,20,10,13})
line('k',{25,15,34,15})
layer("Evergreen leaves")
for _,p in ipairs({{12,19,6,15},{18,20,12,9},{23,16,19,5},{30,10,29,3},
 {33,8,41,3},{29,11,41,12},{24,16,36,19},{18,21,27,25},{12,24,19,28}}) do
  local x,y,u,z=table.unpack(p)
  local a,b=(x+u)//2,(y+z)//2
  local dx,dy=-(z-y)*.28,(u-x)*.28
  shape('g',{x,y,math.floor(a+dx),math.floor(b+dy),u,z,math.floor(a-dx),math.floor(b-dy)})
  line('v',{x,y,math.floor(a+dx*.7),math.floor(b+dy*.7),u,z})
  line('l',{x,y,u,z})
end
layer("Blossoms")
for _,p in ipairs({{10,11},{20,11},{28,15},{20,20}}) do rows(p[1],p[2],[[
  .ww.w
  wwwww
  .wywww
  .wwww
  .w..w]]) end
save("sakaki")

layer("Luminous stalk")
palette("g:106859 v:16ae87 l:23daa4 a:68ffd2 b:bdffde d:104c50")
rows(18,13,[[
  .gggggggg
  .vggvgggg
  .lvgvvggg
  .lvllvvg
  .lvalvvg
  .laballvg
  .laballvg
  .laballvg
  .lbballvg
  .lbballlvg
  labbaallvg
  labbaallvg
  vabaaallvg
  vlalllvvg
  .vvvvggg]])
layer("Mint cap")
rows(10,4,[[
  ..........aaaaaa
  .......aabbbbaaaaaa
  .....aaabwwwbbaaaaaall
  ....laabbwwbbaaaallllll
  ...laabbaabbaaallllllllv
  ..llaaaaaaalllllllllllvvv
  .lllaalllllllllllalllllvvg
  .llllllllllllllllaallllvvg
  vlllaallllllllllllvvvvvvvvg
  vvvllallllvvvvvvvvvvvvvvggg
  .gggvvvvvvvvvvvvvvgggggggg
  ..gddggggggggggggggggddgg
  ....ggddddddddddddddggg]])
save("heavenly-light")
cutting()
palette("d:182156 g:183c9c v:155deb l:3897ff a:55eaff b:d3ffff")
layer("Flame petals")
rows(15,1,[[
  .............b
  ............bb
  ...........bba
  ....a.....bbaa
  ....a....bbaal.....a
  ....la..bbaall....aa
  ..a.ll.bbaaalv...aal
  ..l.vlabbaallv..aall
  ..lvvlabaaalvv.aallv...l
  ..vlvlalaallvvaallvv..vl
  v.vlvlvlaalvglallvvg.vv
  vv.vvvlvlalggllvvgvgvv
  .vvvgvvlvvlgglvvgggvvv
  .gvvggvvlvgggvvggggvv
  ..gvvgggvgggggggggvv
  ...ggvgggggddgggggv
  ....gggggddddggggg
  ......dddddddddd]])
save('foxfire-blossom')
palette("g:506891 v:92b3ca l:cce6f2 a:feffff b:ffce53 d:354a6f")
layer("Moon shoot")
rows(14,3,[[
  ...............g
  .............lvg
  ............lav
  ...........lavv
  ..........lalvg
  .........laalvg
  ........glalvg
  .......lgllvgg
  ......lalgvgvg
  .....laalggvgg
  ....laallvvgvg
  ...dlaallvgllg
  ...gllalvgllvg
  ..glglvvgllvgg
  ..vlgllgllvgg
  .valgvgllvvgg
  .laalglvvggg
  laalvvvgggg
  laallvgvvgg
  vlllvvvgdg
  ggllvvggd
  .dgggggd
  ..bbyyo
  ..yyyyo
  ...yyo]])
save("moon-shoot")
palette("g:50677f v:81a2bd l:c6d4e5 a:f1f6ff b:ffffff d:166156 G:30906a")
layer("Gold stem")
line('o',{24,10,24,6,27,3,30,3})
line('y',{23,10,23,6,27,2,29,2})
rows(9,4,[[
  .dddddd.........ddd
  ..GGGGGdd.....dd
  ...ddGGGGdd..dd
  ....dddddddddd
  .......ddddddd]])
layer("Jewel fruit")
rows(13,7,[[
  .........yyy
  .......yswhhy
  ......hwhsyyoyy
  ....syyyyllyyyoyo
  ...yllaaabbaaalvyo
  ..yaaaaabbbaaaalvyo
  .ylaaaabbbaaaaaalvyo
  .llllllbbbaaaaaalllg
  vlllllaaaalaaaaalllvg
  vllllaaaalllaaaallvvg
  vvlllaaaallllaaallvvg
  vvllaaaallllllallvvg
  .vllaaalllllllllvvvg
  .vvlaallllllllllvvgg
  ..vvvllllllllllvvg
  ...ggvvvvvvvvvvgg
  ....ggvvvvvvvvgg
  .....gggvvvvggg
  .......gggggg]])
save("horai-fruit")

-- One master design. The grayscale paper can be tinted independently of the wood and cord.
local paperTones={
  {"base","1:434343 2:696969 3:959595 4:bdbdbd 5:e2e2e2 6:ffffff"},
  {"ordinary","1:663f27 2:936843 3:bc9161 4:e2bf84 5:f4dcac 6:fff3d0"},
  {"pine","1:6d4e1d 2:9f711f 3:cca238 4:e6c65d 5:f7df86 6:fff3b1"},
  {"oak","1:5c362b 2:884935 3:ac6a4c 4:ca8c61 5:e9ae84 6:ffdfb1"},
  {"willow","1:354829 2:536435 3:7d9b5a 4:abc07b 5:c8e09a 6:f1fabd"},
  {"palm","1:6e3a14 2:8d5018 3:c57e35 4:e89c43 5:ffbe61 6:ffdf91"},
  {"maple","1:592820 2:8c3b24 3:b95835 4:e67641 5:fa9863 6:ffc68c"},
  {"yew","1:38241c 2:543520 3:73522e 4:8c6b3f 5:ba8e52 6:e1b77a"},
  {"ebony","1:141320 2:262532 3:3c3a47 4:4d4c5f 5:6b687a 6:9b98a8"},
  {"magic","1:291550 2:4b2e83 3:6741ac 4:9062ca 5:b287ea 6:deb9ff"},
  {"blood","1:450b17 2:7a1025 3:b0182b 4:db292e 5:f44848 6:ff8680"},
  {"ice-crystal","1:17497c 2:2373b1 3:48aeda 4:72d6fa 5:a9ebff 6:e5ffff"}
}
palette("k:3e1e13 o:794024 y:be8235 s:f0b948 h:ffe999 W:fffadc r:800e1f R:c31b24 t:ef3822")
local function scroll()
  layer("Wooden rollers")
  for _,p in ipairs({{4,12,32,21},{11,4,40,17}}) do
    local x,z,u,v=table.unpack(p)
    line('y',p)
    line('o',{x,z+1,u,v+1})
    line('k',{x,z+2,u,v+2})
  end
  layer("Blank paper")
  shape('2',{7,10,14,4,19,3,38,11,39,18,31,26,27,26,9,18})
  shape('5',{8,9,15,4,35,12,35,18,28,24,8,16})
  line('3',{11,10,30,18})
  line('4',{10,11,29,19})
  for _,p in ipairs({{15,3},{7,10}}) do
    local x,y=p[1],p[2]
    shape('3',{x,y+4,x+1,y+1,x+4,y,x+23,y+8,x+24,y+14,x+21,y+16,x+18,y+16,x+1,y+9})
    shape('5',{x,y+4,x+1,y+1,x+4,y,x+22,y+8,x+19,y+13,x+1,y+6})
    line('6',{x+1,y+2,x+3,y+1,x+21,y+9})
    line('4',{x+1,y+6,x+19,y+13})
    line('2',{x+1,y+9,x+18,y+16})
    rows(x+16,y+8,[[
     ...3443
     ..466553
     .35633453
     .56364342
     .55331242
     .45221232
     .2453332
     ..23442
     ...122]])
  end
  layer("Axle tips")
  for _,p in ipairs({{28,22},{36,15}}) do rows(p[1],p[2],[[
   oyyo
   oysyyo
   .koyyo
   ...kk]]) end
end
local function paper()
  layer("Paper stack")
  for i=2,0,-1 do
    shape('2',{7,18+i*2,19,4+i*2,40,8+i*2,28,23+i*2,7,19+i*2})
    shape('5',{7,18+i*2,19,4+i*2,40,8+i*2,28,22+i*2})
    line('3',{8,19+i*2,27,23+i*2,29,22+i*2,40,9+i*2})
  end
  line('6',{9,17,19,5,39,8})
  line('4',{8,18,27,22,39,9})
  rows(30,14,[[..6
   .663
   66532
   5432
   32]])
end
for _,tone in ipairs(paperTones) do
  palette(tone[2])
  local alt=tone[1]~="base"
  paper()
  save("paper-"..tone[1],alt)
  scroll()
  save("blank-scroll-"..tone[1],alt)
end


-- Alternate tied silhouette for a blessed scroll. The spell is undecided.
palette(paperTones[1][2])
scroll()
layer("Cord and knot")
for i=0,2 do line(i==1 and 't' or 'r',{25+i,6,21+i,9,21+i,13,16+i,15,15+i,18,16+i,21}) end
line('R',{20,14,23,19,25,21,24,25})
line('r',{19,14,22,19,24,21,23,25})
line('R',{20,14,19,20,21,24,20,28})
line('r',{19,14,18,20,20,24,19,28})
rows(17,10,[[
 ..rrrr
 .rtttRr
 rtRRRRRr
 rtRhsyRr
 rRRsyyRr
 .rRRRRr
 ..rrrr]])
save("bound-scroll-base")

-- Unassigned Herblaw flask. Highlights and binding retain their colors.
local flaskTones={
 {"base","1:323232 2:606060 3:888888 4:bdbdbd 5:dfdfdf 6:ffffff"},
 {"ember","1:720f12 2:a92b15 3:de4317 4:f77824 5:ffb734 6:fff481"},
 {"venom","1:2d0e55 2:501686 3:8532b1 4:b555de 5:de80f6 6:ffbafc"}}
for i,tone in ipairs(flaskTones) do
  palette(tone[2])
  palette("e:a3cae0 n:473336 z:233342 j:386187 c:68adaf")
  layer("Glass")
  rows(10,5,[[
    .................kjjjjjj
    .................jweeejj
    .................jwecjjz
    .................jeccjzz
    ........jjjjjjjjjecjjzz
    .....jceeeeeeccceccjjzz
    ....jeewwwweeecccjjjzz
    ...ceweeeeecccjjjjjzzz
    ..cweeeccccjjjjjjjjzz
    .jwecccjjjjjjjjjjjjjzz
    .ceccccjjjjjjjjjjjjjzz
    jwecccjjjjjjjjjjjjjjjzz
    jewccjjjjjjjjjjjjjjjjzz
    jewecjjjjjjjjjjjjjjjjzz
    jeecjjjjjjjjjjjjjjjjjzz
    jccjjjjjjjjjjjjjjjjjjzz
    .jcjjjjjjjjjjjjjjjjjzz
    .jcjjjjjjjjjjjjjjjjzzz
    ..jjjjjjjjjjjjjjjjzzz
    ...jjjjjjjjjjjjjjzzz
    ....jjjjjjjjjjjzzzz
    ......jjjjjjjzzzzz
    .........zzzzzz]])
  layer("Potion")
  rows(12,14,[[
    .45566666666555443
    .344455555555544432
    3455544444444433332
    4555444444444333332
    4554444444433333332
    3544444444333333322
    3444444443333333221
    .34444433333333221
    .33433333333322221
    ..233333333222211
    ...2222222221111
    .....11111111]])
  rows(14,15,[[.ww
   ww
   w]])
  layer("Ceramic stopper and binding")
  rows(26,2,[[
    .....kkk
    ....yhhyo
    ...kyyhhyo
    ..jzkoyyyo
    .jecjzkook
    .ejjccjzk
    .ozycjjj
    kyssoo
    .ooyssy
    ...kooy
    .....kk]])
  line('o',{27,10,20,12,16,10,16,8,19,7,21,8,20,12,18,14,19,20})
  line('s',{26,10,21,11,17,9,18,8,20,8,20,10})
  line('o',{21,11,23,13,23,17,25,20})
  rows(19,11,[[sys
   yyo
   ko]])
  save("potion-bomb-"..tone[1],i>1)
end
