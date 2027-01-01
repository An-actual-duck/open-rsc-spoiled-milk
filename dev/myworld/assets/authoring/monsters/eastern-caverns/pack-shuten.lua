-- Aseprite 1.3, run from Core root. Supply -b --script-param source=/path/to/chain-study --script <this file>.
-- Approved layered masters in art/folklore-front-poses at 81e124783.
local root = assert(app.params.source, "Pass the Shuten chain-study directory")
local sheet = Image(226 * 5 + 308 * 3, 181 * 3, ColorMode.RGB)
local x = 0
local function column(path, walk)
  local s = Sprite{fromFile=root .. "/" .. path .. ".aseprite"}
  assert(s.width == (walk and 226 or 308) and s.height == (walk and 163 or 181))
  assert(#s.frames == (path == "combat/fire-breath" and 4 or 3))
  for row,frame in ipairs(walk and {2,1,3} or {1,2,3}) do
    local cel = Image(s.spec)
    cel:drawSprite(s,frame)
    if frame == 2 and #s.frames == 4 then
      local repeatCel = Image(s.spec)
      repeatCel:drawSprite(s,4)
      assert(cel.bytes == repeatCel.bytes, "Expected a repeat of fire breath 2")
    end
    sheet:drawImage(cel,Point(x,(row-1)*181 + (walk and 14 or 0)))
  end
  x = x + s.width
  s:close()
end
for _,dir in ipairs{"front","front-right","right","rear-right","back"} do
  column("walk/" .. dir .. "-walk",true)
end
for _,name in ipairs{"flail-sweep","fire-breath","sake-buff"} do column("combat/" .. name,false) end
assert(x == sheet.width)
sheet:saveAs("dev/myworld/assets/runtime/sprites/npcs/slayer-monsters/shuten-doji.png")
print("Packed Shuten-doji, 24 native frames")
