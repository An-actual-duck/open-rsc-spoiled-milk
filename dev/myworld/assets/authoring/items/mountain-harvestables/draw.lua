-- Native pixels. Dots are transparent. Coordinates are offsets on the full item canvas.
local colors = {
  W="ffffff", I="dcf6ff", C="a0daf7", B="699fda", b="3e69b5",
  V="6354ac", v="40377b", n="272853", S="536687", s="8b9caf",
  e="e9e9d5", f="fffef2", d="bcbdb4",
  k="103945", t="11615c", g="14967c", m="57d7aa", l="a1f6cf",
  w="675372", r="382f4d", p="902857", R="d84075", P="ff8192",
  F="ffced4", Y="ffdb71", a="104997", u="136ccd", h="04acf1",
  H="55e6ff", L="b2fcff", D="112f72"
}
local sprite
local function begin()
  sprite=Sprite(48,32,ColorMode.RGB)
end
local function paint(label,x,y,rows)
  local layer=sprite.layers[1]
  if layer.name~="Layer 1" and layer.name~="Layer" then layer=sprite:newLayer() end
  layer.name=label
  local im=Image(48,32,ColorMode.RGB)
  for row in rows:gmatch("[^%s]+") do
    for i=1,#row do
      local k=row:sub(i,i)
      if k~="." then
        local c=tonumber(assert(colors[k],k),16)
        assert(x+i<=48 and y<32)
        im:putPixel(x+i-1,y,app.pixelColor.rgba(c>>16,(c>>8)&255,c&255,255))
      end
    end
    y=y+1
  end
  sprite:newCel(layer,1,im,Point(0,0))
end
local function save(name)
  local base=assert(app.params.out).."/"..name
  sprite:saveAs(base..".aseprite")
  sprite:saveCopyAs(base..".png")
  sprite:close()
end

begin()
paint("Bent stalk",21,13,[[
SSSSSS
.SsssS
.sddsS
.seedsS
.feesdS
.feeedS
.feeedS
.feeedS
.feedddS
.feedddS
.feedddS
..eeddsS
...dssS
]])
paint("Blue mantle and gills",12,8,[[
.......bbbbbbbbbb
....bbbbbbbbbbbbbbb
..VVVVVbbbbbbbbbVVVV
.VVVVVVbbbbbvvvvVVVVb
.VvvVVbbbvvvvvVVVVVbbn
vvvVVbbvvvVVVvvvbbbnnn
.nvvvvvvvnnnnvvvnnnn
...nnvvnbBCbBbbnn
.......nnnnnnn
]])
paint("Snow",12,4,[[
.........IIII
......IIWWWWWII
.....IWWWWWWWWWIC
....IWWWWWWWWWIIIC
...IWWWWWWWWIIIIICC
...WWWWWIIIIIIICCCCB
..IWIIIICCCCCCIICCCB
.IWIIICCCCCBBCCICCCC
.IIICCICCCBB.....CCCB
..ICCIICBB.........BB
....CICB...........B
.....CB
]])
save("snowcap-mushroom")

begin()
paint("Twining vine",8,6,[[
..........................wr
........................wwr
.....................wwwrr
..............wr...wwrr
...............wr.wwr
...............wwwr
.............wwwrr
...........wwwr.wr
..........wwr....wr
.....rr..wwr.....wr
......wwwrr......wr
.......wr.........r
......wwr
......wr
.....wwr
.....wr
....wwr
..wwwr
wwrr
rr
]])
paint("Upper ivy leaf",9,4,[[
...I
....lm..Il
....lmm.lg
....mggmggt
..mlmmggggtt
Immmmggmmgtt
..gggggglmtt
....tggggmlt
....gggtttmm
...mgttk..km
...ttk
]])
paint("Frosted ivy leaf",15,16,[[
..mgtttk
...mggggttk
...lmgmmggtt..m
...gglgmmggggmg
..mgggmggggggt
.lmggtgmlgtttk
mgtttttgmlttk
tkkk..ttgmlttk
......gtktmmtt
.....mgk..tmmtt
.....tk....ttmtt
.............tkkt
...............kk
]])
paint("Side leaf",30,6,[[
....ml
...mgtt..IC
..lggggmmg
..mgmmgggt
.tgmlgggttt
.klggttgggggt
mtgtttktkkkkkt
..tkktt
.....tg
......k
]])
paint("Pink winter flowers",20,3,[[
......FPP
....P.RRPp
...FPPPRpp.FR
...PRPRRRPPRR
...pRRYRPRRp
....pYFYRRp
...PRRYPRR
..FPRRRPPRp
..PRppRRPpp
...p..pRp
.......p
]])
save("winter-ivy")

begin()
paint("Stem",19,11,[[
....ktgk
....ktgk
...ktmgk
...ktgtk
...kgtt
...kgt
...kgt
...kgt
...kgt
....mgt
....mgt
....kgt
.....gtt
.....mgt
.....kgt
......gt
......kt
......k
]])
paint("Lance leaves",10,14,[[
..................m
.................mg
.C..............mgk
..lmm..........mgt
...mgggm......mgtt.......lm
....tgmgmg...mgtk.....lmmg
.....tttgmgg.gtk...lmmggt
.......kttggmkt..lmgggtt
.........kkttt..mgggtt
.............ktmggttk
..............mtttk
..............kk
]])
paint("Outer crystal petals",11,2,[[
.............L
.............LH.....I
.....W......LHHh...LH
.....LHI...LHHhhu.LHh
.....HHHHh.HhhuuuHHhu
..L...Hhhhuuhuaahhhua..L
..HHh.hhuuuaaDauuuua.HHL
..HhhhhuuaaaaDaaaauuHHh
I..HhhuuaaDDDDDaauuhhh...L
LHhhhuuaDDDaDDDDaauuuhhHH
.HHhhhuuaaaDDDDDaaauuhhu
..hhhuuuuaaaaDDDaauuuua
...uuaaaaaaauuhaauuuaa
....aaaDDDaauuuhhhua
......DDDDDDaaaaaaD
.........DDDDDDD
]])
paint("Folded heart",16,4,[[
........W
...L....LH..L
...LH..LHHhLH
...LHHhHhhuHu
....HhhauuHuD
.L..ahuDuDaD..L
..LHhhuaDDahhHL
...LHhhuDahhhu
....HhhuDauua
.....uuaDaaa
......aDDDa
]])
save("crystalline-rose")
