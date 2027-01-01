
-- Camera-facing attack sketch. All joints are registered by hand.
-- ms, torso x/y, head x/y, near shoulder x/y, elbow x/y, grip x/y,
-- weight x/y, left shoulder x/y, necklace lag x, hip x/y, gourd drift
local keys={
 {740,0,0,0,0,-35,53,-48,76,-61,59,-61,110,35,53,0,0,0,0},
 {145,-3,4,-5,5,-38,57,-50,78,-65,68,-74,115,30,55,2,-1,2,1},
 {145,-6,7,-10,8,-39,60,-58,70,-66,63,-102,99,25,56,3,-2,4,4},
 {175,-8,3,-11,4,-39,55,-57,56,-72,44,-122,54,22,55,2,-3,2,6},
 {120,-7,0,-8,0,-39,51,-61,47,-78,39,-125,27,25,54,-2,-3,0,5},
 {90,-4,1,-2,0,-35,51,-58,53,-77,50,-128,49,28,55,-4,-1,0,3},
 {80,-1,4,2,4,-31,54,-47,61,-58,65,-95,86,30,55,-6,0,2,0},
 {75,3,7,6,8,-24,56,-34,67,-24,74,-35,101,33,55,-5,2,4,-3},
 {75,7,8,10,9,-15,56,-15,70,6,73,25,100,35,54,-5,3,4,-4},
 {90,9,6,12,6,-9,54,-2,65,22,64,63,82,36,53,-4,4,3,-5},
 {125,10,3,13,3,-5,53,9,61,31,53,81,55,36,52,-2,4,2,-4},
 {185,10,2,12,3,-4,52,12,59,32,45,81,31,36,52,2,4,1,-2},
 {120,8,4,10,5,-9,55,3,65,24,58,74,67,35,53,4,3,2,1},
 {105,5,6,6,7,-18,56,-16,73,4,76,46,105,34,54,4,2,3,4},
 {100,1,6,0,6,-28,57,-38,74,-24,80,-3,114,32,55,3,1,3,6},
 {115,-2,4,-3,5,-35,57,-49,78,-54,74,-62,115,31,56,3,-1,2,5},
 {125,-2,2,-2,2,-37,55,-51,76,-64,62,-83,109,33,54,1,-1,1,3},
 {135,-1,0,0,0,-36,53,-49,75,-62,59,-71,109,34,53,0,0,0,1},
}
-- Paint a continuous bent limb, then shape the underside and cuff.
local function round(n)return math.floor(n+.5)end
local function sweepArm(sx,sy,ex,ey,hx,hy)
 layer("Right arm")
 local function mass(c,x,y,r,x2,y2,r2)
  local n=math.max(math.abs(x2-x),math.abs(y2-y))
  for j=0,n do
   local t=j/n
   disk(c,round(x+(x2-x)*t),round(y+(y2-y)*t),round(r+(r2-r)*t))
  end
 end
 local function along(t)return round(ex+(hx-ex)*t),round(ey+(hy-ey)*t)end
 local ax,ay=along(.35)
 mass("s",sx,sy,10,ex,ey,7)
 mass("s",ex,ey,7,ax,ay,8)
 mass("s",ax,ay,8,hx,hy,5)
 mass("r",sx,sy-2,8,ex,ey-2,5)
 mass("r",ex,ey-2,5,ax,ay-2,6)
 mass("r",ax,ay-2,6,hx,hy-1,4)
 local tx,ty=along(.16)
 run("h",ty-6,tx-2,tx+1,tx-3,tx+1,tx-2,tx-1)
 local dx,dy=hx-ex,hy-ey
 local dist=math.sqrt(dx^2+dy^2)
 local u,v=dx/dist,dy/dist
 local function cuff(c,t0,t1,w)
  local x,y=along(t0);local a,b=along(t1)
  poly(c,round(x-v*w),round(y+u*w),round(x+v*w),round(y-u*w),round(a+v*(w-1)),round(b-u*(w-1)),round(a-v*(w-1)),round(b+u*(w-1)))
 end
 cuff("k",.31,.87,9);cuff("d",.37,.83,8);cuff("o",.45,.60,8);cuff("y",.45,.57,5)
 if f==3 or f==8 or f==16 then
  cuff("o",.18,.43,8);cuff("y",.20,.40,6)
 end
end
local function arc(j)
 layer("Speed accents")
 if j<7 or j>11 then return end
 local function stroke(c,x,y,x2,y2)
  local n=math.max(math.abs(x2-x),math.abs(y2-y))
  for z=0,n do pt(c,round(x+(x2-x)*z/n),round(y+(y2-y)*z/n)) end
 end
 -- Short lines wrapped around the previous orbit, diminishing in the wake.
 for line=1,3 do
  local function curve(t)
   local i=math.floor(t);local k=keys[i];local a=keys[i-1];local b=keys[i+1];local d=keys[i+2]
   local function coord(m)
    local h=t-i
    return k[m]+.5*h*((b[m]-a[m])+h*(2*a[m]-5*k[m]+4*b[m]-d[m]+h*(-a[m]+3*k[m]-3*b[m]+d[m])))
   end
   return round(coord(12)),round(coord(13)+({-8,2,9})[line])
  end
  local start=j-({1.35,.96,1.65})[line]
  local x,y=curve(start)
  for n=1,22 do
   local u,v=curve(start+(j-start)*n/22)
   stroke(n<7 and "i" or "l",x,y,u,v)
   if line==1 and n>12 then stroke("w",x,y+1,u,v+1) end
   x,y=u,v
  end
 end
end
local function keyframe(j,k)
 local ms,tx,ty,nx,ny,sx,sy,ex,ey,hx,hy,bx,by,lx,ly,lag,hip,drop,drag=table.unpack(k)
 if j>1 then S:newEmptyFrame()end; f=j; S.frames[f].duration=ms/1000
 -- Keep free arm behind torso at crossover. Both feet stay planted.
 legs()
 at(lx-35+54+drag,ly-53+105,gourd,drag)
 at(lx-35,ly-53,freeArm)
 layer("Far plate");at(lx-35,ly-53,pad)
 at(tx,ty,trunk);at(hip,drop,wrap)
 at(tx+lag,ty,beads);at(nx,ny,head)
 if j==1 then rightArm() else sweepArm(sx,sy,ex,ey,hx,hy)end
 layer("Near plate")
 at(sx+35,sy-53,function()flip=-1;pad();flip=1 end)
 arc(j);chain(hx,hy,bx,by);at(hx,hy,fist)
 if j==16 then run("y",hy+5,hx+5,hx+8,hx+6,hx+9,hx+7,hx+9) end
end
init(308)
for j,k in ipairs(keys)do keyframe(j,k)end
file("sweep")
local m=Sprite{fromFile=dst.."sweep.aseprite"}
m:saveCopyAs(dst.."sweep.gif")
m:resize(924,489)
m:saveCopyAs(dst.."shuten-sweep-3x.gif")
m:close()
