-- Native 48 x 32 inventory artwork for Tutorial Island item 3475.
local width, height = 48, 32
local spine = {
  {12.5,24.0}, {9,20}, {8.5,15.5}, {12.5,10.5}, {19.5,7.5},
  {28,7.5}, {34.5,10.5}, {38,15.5}, {36.5,20.5}, {31.5,23.5},
  {25.5,23}, {22,20}, {23.5,17}, {28.5,16.5}
}

local function cubic(a,b,c,d,t)
  return b + 0.5*t*(c-a + t*(2*a-5*b+4*c-d + t*(3*(b-c)+d-a)))
end

local samples, length = {}, 0
for i=1,#spine-1 do
  local a,b,c,d = spine[math.max(1,i-1)],spine[i],spine[i+1],spine[math.min(#spine,i+2)]
  for j=0,12 do
    local t=j/12
    local x,y = cubic(a[1],b[1],c[1],d[1],t),cubic(a[2],b[2],c[2],d[2],t)
    local previous = samples[#samples]
    if previous then length=length+math.sqrt((x-previous.x)^2+(y-previous.y)^2) end
    samples[#samples+1] = {x=x,y=y,distance=length}
  end
end

for _,sample in ipairs(samples) do
  local t=sample.distance/length
  sample.radius=0.54+2.52*(1-t)^0.83
end

local function color(r,g,b) return app.pixelColor.rgba(r,g,b,255) end
local outline=color(77,43,39)
local shade=color(124,64,58)
local flesh=color(171,89,75)
local light=color(211,133,112)
local highlight=color(239,174,147)

local shape=Image(width,height,ColorMode.RGB)
local body=Image(width,height,ColorMode.RGB)
local ridges=Image(width,height,ColorMode.RGB)
for y=0,height-1 do
  for x=0,width-1 do
    local nearest, distance= samples[1],math.huge
    for _,sample in ipairs(samples) do
      local dx,dy=x+0.5-sample.x,y+0.5-sample.y
      local candidate=math.sqrt(dx*dx+dy*dy)-sample.radius
      if candidate<distance then nearest,distance=sample,candidate end
    end
    if distance<=0 then
      shape:putPixel(x,y,outline)
      local dx,dy=x+0.5-nearest.x,y+0.5-nearest.y
      local lighting=(-0.4*dx-dy)/nearest.radius
      if nearest.distance<0.55 then
        body:putPixel(x,y,shade)
      elseif distance<-0.7 or nearest.radius<1.2 then
        local tone = lighting>0.42 and highlight or lighting>0.13 and light
          or lighting>-0.38 and flesh or shade
        body:putPixel(x,y,tone)
        if nearest.radius>1.45 and nearest.distance%5.2<0.60 and lighting<0.12 then
          ridges:putPixel(x,y,lighting>-0.28 and shade or outline)
        end
      end
    end
  end
end

local sprite=Sprite(width,height,ColorMode.RGB)
local silhouette=sprite.layers[1]
silhouette.name="Tail outline"
sprite:newCel(silhouette,1,shape,Point(0,0))
local shading=sprite:newLayer()
shading.name="Warm skin and shadow"
sprite:newCel(shading,1,body,Point(0,0))
local texture=sprite:newLayer()
texture.name="Skin folds"
sprite:newCel(texture,1,ridges,Point(0,0))
sprite:saveAs(assert(app.params.master))
sprite:saveCopyAs(assert(app.params.preview))
