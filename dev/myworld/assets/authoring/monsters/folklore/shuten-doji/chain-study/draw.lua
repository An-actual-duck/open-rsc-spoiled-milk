-- Aseprite 1.3 native cel construction, offsets relative to the boss core.
local dst = app.params.out.."/"
local pal={k=0x201922,d=0x383748,i=0x666776,l=0xb6b9be,s=0x981c12,r=0xe13a22,h=0xff7953,w=0xffefc9,y=0xffcf20,o=0xc17415,p=0x552572,v=0x9c54c6,b=0x702b12}
for key,n in pairs(pal)do pal[key]=app.pixelColor.rgba(n>>16,n>>8&255,n&255,255) end
local S,im,f,X,Y,flip
local function init(width)
 S=Sprite(width,163,ColorMode.RGB)
 X,Y,flip=width//2,0,1; f=1
end
local function layer(name)
 local l
 for _,existing in ipairs(S.layers)do if existing.name==name then l=existing end end
 if not l then
  if not im and f==1 then l=S.layers[1] else l=S:newLayer() end
  l.name=name
 end
 im=Image(S.spec); S:newCel(l,f,im)
 im=l:cel(f).image
end
local function pt(c,x,y)
 x,y=X+x*flip,Y+y
 assert(x>=0 and x<S.width and y>=0 and y<S.height,c.." "..x.." "..y)
 im:drawPixel(x,y,pal[c])
end
local function run(c,y,...)
 local t={...}
 for j=1,#t,2 do for x=t[j],t[j+1]do pt(c,x,y)end;y=y+1 end
end
local function tile(x,y,t)
 for r in t:gmatch("[^\n]+") do
  for j=1,#r do local c=r:sub(j,j);if pal[c] then pt(c,x+j-1,y) end end
  y=y+1
 end
end
local function poly(c,...)
 local a={...}; local lo,hi=999,-999
 for i=2,#a,2 do lo=math.min(lo,a[i]);hi=math.max(hi,a[i]) end
 for y=lo,hi do
  local r={}
  for i=1,#a,2 do
   local j=i+2;if j>#a then j=1 end
   local u,v=a[i+1],a[j+1]
   if (u<=y and v>y) or (v<=y and u>y) then
    r[#r+1]=math.floor(.5+a[i]+(y-u)*(a[j]-a[i])/(v-u))
   end
  end
  table.sort(r);for i=1,#r,2 do run(c,y,r[i],r[i+1]) end
 end
end
local function disk(c,x,y,rx,ry)
 ry=ry or rx
 for i=-ry,ry do local a=math.floor(rx*math.sqrt(1-i*i/(ry+.3)^2)+.35);run(c,y+i,x-a,x+a) end
end
local function both(fn)
 for _,sign in ipairs({1,-1}) do flip=sign;fn(sign)end;flip=1
end
local function at(dx,dy,fn,...)
 local x,y=X,Y;X,Y=x+dx,y+dy;fn(...);X,Y=x,y
end
local function legs()
 layer("Root - planted feet")
 both(function(sign)
  poly("s",2,85,20,86,27,92,31,99,32,106,30,112,29,122,36,127,39,130,39,134,34,136,19,135,14,133,15,126,17,121,17,114,15,111,14,105,3,98)
  poly("r",5,89,22,89,30,100,31,106,28,113,27,120,21,120,20,111,18,107,20,105,15,104,6,96)
  poly("s",22,105,25,107,29,106,26,109,24,113)
  run("h",100,24,26,23,28,25,29,28,29)
  run("h",112,27,28,26,27,26,27,26,26)
  poly("k",16,118,29,119,30,125,23,124,15,124)
  run("o",119,17,28,17,29,17,29,17,29)
  run("y",119,20,27,21,27,24,26)
  poly("r",18,125,29,125,34,128,38,131,37,134,17,133,16,130)
  run("h",126,23,27,21,25,20,21)
  tile(16,129,[[
.srrrrsrrrrrsrrrsrr
.srrrrssrrrssrrrssrr
.srwwrrsrwrrsrwwrsrrww
..wwwwsswwwsswwwssrwww
..wwwwswwwwsswwwssrww
...sss..sss..sss..sss]])
 end)
end
local function wrap()
 layer("Tiger pelt and girdle")
 both(function()
  poly("k",0,80,19,80,23,84,27,91,30,100,24,98,25,102,17,99,14,103,10,101,7,109,3,107,0,112)
  poly("o",0,82,19,83,25,90,28,98,21,95,22,100,16,97,11,100,7,106,4,104,0,109)
  poly("y",0,85,18,85,23,89,25,95,16,93,18,97,12,97,7,103,4,102,0,107)
  poly("k",25,90,20,89,15,90,8,96,15,93,25,94)
  poly("k",18,97,13,97,8,99,6,104,10,101)
  poly("k",13,85,9,85,4,89,4,95,8,89)
 end)
 run("k",96,0,0,-1,1,-2,2,-2,2,-1,1,-1,1)
 poly("k",-19,78,18,78,20,86,11,87,-12,87,-21,85)
 run("d",79,-18,17,-18,17,-19,18,-19,18,-19,18)
 run("i",79,-16,-6,-18,-10)
 disk("b",0,82,6);disk("y",0,81,5);run("o",82,-2,3,-3,3,-2,2,-1,1)
end
local function trunk()
 layer("Chest and belly")
 both(function()
  poly("s",0,40,14,40,28,44,33,54,32,61,28,68,23,71,19,82,0,83)
  poly("r",0,41,14,42,29,45,31,54,29,62,22,67,17,77,10,79,0,78)
  poly("s",0,60,3,64,9,66,18,65,24,62,23,65,17,68,8,69,3,67,0,65)
  run("h",50,17,25,15,28,20,28,25,27)
  run("s",72,7,12,4,8,3,4)
 end)
 run("s",75,-1,1,0,1)
end
local function pad()
 poly("k",19,45,27,39,35,39,40,41,46,46,49,54,46,54,49,60,42,61,31,62,26,55)
 poly("o",27,53,45,50,47,58,33,61)
 poly("d",27,48,44,47,46,56,32,59)
 poly("o",20,45,27,40,35,40,41,43,47,52,29,56)
 poly("d",21,45,28,41,35,41,41,44,45,50,28,54)
 run("i",42,29,35,27,37,25,31,24,27)
 run("y",52,33,41,30,36,30,33)
 run("y",58,37,43,34,39)
 run("k",46,36,37,37,39,38,39,39,40,40,40)
end
local function beads()
 layer("Prayer beads")
 both(function()
  for _,a in ipairs({{24,47},{21,53},{17,58},{12,62},{6,65}})do
   disk("k",a[1],a[2],4);disk("p",a[1],a[2]-1,3)
   run("v",a[2]-3,a[1]-1,a[1]+1,a[1]-2,a[1])
  end
 end)
 disk("b",0,67,6);disk("o",0,66,6);disk("y",0,65,5)
 run("w",62,-2,0,-3,-2)
 tile(-2,63,[[
..o..
.ooo.
ooooo
.ooo.
..o..]])
end
local function head()
 layer("Mane and beard")
 both(function()
  poly("k",0,23,12,21,16,26,22,24,20,31,25,38,20,38,25,47,17,45,18,52,11,48,8,55,6,51,2,58,0,60)
  poly("d",17,30,17,37,21,43,17,42,14,37)
  poly("d",10,42,9,48,4,55,4,50,0,54,0,48)
 end)
 layer("Face and horns")
 both(function()
  poly("s",0,25,13,23,17,29,25,27,21,34,15,35,13,43,8,46,0,46)
  poly("r",0,23,12,24,14,31,22,29,19,31,15,32,11,37,9,40,0,38)
  poly("o",11,26,16,22,20,16,21,22,18,27,14,29)
  poly("w",13,25,18,21,20,16,20,23,17,26)
  run("y",34,18,19,17,19,17,19,18,18)
 end)
 tile(-14,28,[[
..ssssssrrrrrrrrrrrrrssssss
..kkkkkkssrrrrrrrrrsskkkkkk
..skkkkkkkssrrrrrsskkkkkkks
...syyykkkkkssrsskkkkkyyys
....syyyyykkkssskkkyyyyys
.....sssyyyyksrskyyyysss
...rrrsssssssrhrsssssssrrr
...hhrrssssrrhhhrsssssrrhh
...rrrsssrsssssssssrsssrrr
....rrwssskkssrskkssswrr
....swwrrrsssssssrrrwws
....swwkkkkkkkkkkkkkwws
....swwwkkwwwwwwwkkwwws
.....swwkkwkkkkkwkkwws
.....swwkkkkkkkkkkkwws
......swwsrrrrrrrswws
.......ssrrrrrrrrrss
.........sssssssss]])
 layer("Crown")
 both(function()
  poly("b",0,7,6,19,10,18,15,13,13,26,0,29)
  poly("o",0,7,5,20,9,20,15,13,12,25,0,28)
  poly("y",0,6,3,19,7,21,14,15,11,23,0,25)
  run("y",25,2,12,3,9)
 end)
 disk("b",0,22,4); disk("r",0,21,3); run("h",19,-1,0,-2,-1)
end
local function gourd(drift)
 drift=drift or 0
 layer("Sake gourd and scarlet cord")
 poly("k",-9-drift,-13,-4-drift,-15,3,-6,0,-2)
 poly("o",-8-drift,-13,-6-drift,-14,0,-8,-2,-8)
 disk("b",0,13,13,13);disk("b",0,0,8)
 disk("o",0,13,11,11);disk("o",0,0,7)
 disk("b",0,15,10,9);disk("o",-2,13,9,9)
 run("y",7,-6,-4,-7,-4,-8,-6,-8,-7)
 run("y",-4,-4,-2,-5,-4)
 run("s",1,-8,8,-8,8,-8,8,-7,7)
 run("r",1,-7,6,-7,3)
 run("b",-10,-4,4,-4,4,-3,3)
 run("o",-10,-3,3)
 tile(-4,9,[[
....k
...kkk
..kkkkk
.kkkokkk
kkkooookk
.kkkokkk
..kkkkk
...kkk
....k]])
end
local function freeArm()
 layer("Left arm")
 poly("s",29,53,44,51,48,60,50,68,55,74,55,83,52,90,43,91,40,79,40,73,34,67)
 poly("r",34,55,43,54,47,62,48,69,52,74,52,82,50,89,44,89,41,80,41,71,37,66)
 poly("s",43,66,47,69,43,69,40,72,41,68)
 run("h",72,44,47,43,46,42,44,42,43)
 run("h",60,43,44,44,45,45,45)
 tile(40,82,[[
.kkkkkkkkkkkkkkk
.kooyyyyyyyyoook
.kddddddddddddk
.kkdiiiiddddddk
..kdddddddddddk
..kooyyyyyyoook
..kkkkkkkkkkkkk
...srrrrrrrrss
..srrsrrrrrrrs
.srhssrhhrrrss
.srrsrrrsrrsrs
.srssrrrsrrsrs
..sssrrsrrssrs
....ssssssssss]])
end
local function ball()
 -- square iron studs and forged pyramidal teeth
 for j=0,7 do
  local t=j*math.pi/4;local u,v=math.cos(t),math.sin(t)
  local function p(c,A,B,C,D,E,F)
   local function xx(x,y)return math.floor(x*u-y*v+.5)end
   local function yy(x,y)return math.floor(x*v+y*u+.5)end
   poly(c,xx(A,B),yy(A,B),xx(C,D),yy(C,D),xx(E,F),yy(E,F))
  end
  p("k",10,-5,19,0,10,5);p("i",12,-3,18,0,12,2)
 end
 disk("k",0,0,14);disk("d",-1,-1,12)
 poly("i",-13,1,-11,-7,-6,-11,0,-13,6,-11,10,-7,5,-6,-2,-7,-9,-2,-11,4)
 run("l",-10,-6,-3,-8,-5,-9,-7)
 for _,p in ipairs({{-7,-4},{4,-7},{-1,2},{8,5},{-8,7}})do
  local x,y=p[1],p[2]
  disk("k",x,y,3);run("i",y-3,x-1,x+1,x-2,x+1,x-2,x+1,x-2,x+1,x-1,x+1)
  run("l",y-3,x-1,x,x-2,x-1)
 end
end
local function chain(gx,gy,bx,by)
 local u,v=bx-gx,by-gy
 local len=math.sqrt(u*u+v*v)
 u,v=u/len,v/len
 local function rnd(x)return math.floor(.5+x)end
 for i=0,math.floor(len-6) do disk("k",rnd(gx+i*u),rnd(gy+i*v),1)end
 local function link(c,x,y,d,w)
  for j=-d,d do for k=-w,w do
   if math.abs(j)+math.abs(k)<d+w then
    local a,b=x+rnd(j*u-k*v),y+rnd(j*v+k*u)
    pt(c,a,b)
   end
  end end
 end
 layer("Forged links")
 for j=0,7 do
  local t=(len-14)*(j/7)
  local x,y=rnd(gx+t*u),rnd(gy+t*v)
  if j%2==0 then
   link("k",x,y,5,3);link("i",x,y-1,4,2);link("k",x,y,2,1);run("l",y-3,x-1,x)
  else
   link("k",x,y,4,2);link("i",x,y-1,3,1);run("l",y-1,x-1,x)
  end
 end
 layer("Studded iron weight")
 at(bx,by,ball)
end
local function fist()
 layer("Right hand and top ring")
 tile(-8,-10,[[
.....kkkkkkk
....kkiiiiiikk
...kkiilkkkikk
...kilkk..kkik
...kiik...kkik
..sskkkssskkik
.srrrrrrrrrsss
.srhhrrrrrrrss
.srrrrssrrrsss
.sssssrrrrsrrrs
.srhrrrrrssrhrs
.srrrrrsssrrrss
.sssssrrrsssss
..rrrrrrrsssik
..srrrsssskiik
...ssskkkiiikk
......kkkkkk]])
end
local function rightArm()
 layer("Right arm")
 poly("s",-30,48,-44,52,-48,61,-50,67,-53,65,-63,70,-57,80,-53,84,-46,85,-41,82,-38,76,-34,68,-29,62)
 poly("r",-34,53,-44,56,-47,66,-47,71,-44,75,-47,74,-53,67,-60,71,-54,80,-49,83,-44,80,-40,71,-35,66)
 run("h",73,-57,-55,-56,-54,-56,-54,-55,-53,-54,-53)
 poly("k",-67,65,-54,58,-49,68,-61,75)
 poly("d",-65,65,-54,60,-51,67,-61,73)
 poly("o",-64,68,-53,63,-52,66,-62,72)
 poly("y",-64,68,-57,65,-56,67,-63,70)
end
local function front()
 legs();trunk();wrap();at(54,105,gourd);freeArm();rightArm()
 layer("Lacquered shoulders");both(pad);beads();head()
 chain(-61,59,-61,110);at(-61,59,fist)
end
local function file(title)
 S:saveAs(dst..title..".aseprite")
 for j=1,#S.frames do
  local pic=Image(S.spec);pic:drawSprite(S,j)
  pic:saveAs(dst..title..j..".png")
  if title=="front" then pic:resize(904,652);pic:saveAs(dst.."large.png")end
 end
 S:close(); im=nil
end
init(226);front();file("front")
