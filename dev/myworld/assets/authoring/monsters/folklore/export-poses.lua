-- Render each native canvas with its saved layer visibility. Never resave a master.
local input = app.params.jobs
local report = assert(io.open(input .. ".tsv", "w"))
for row in io.lines(input) do
  local path, dst, expected = row:match("^(.-)\t(.-)\t(%d+)$")
  local sprite = assert(app.open(path), path)
  assert(#sprite.frames == tonumber(expected), path .. ": unexpected frame count")
  local times = {}
  for i, frame in ipairs(sprite.frames) do
    local image = Image(sprite.width, sprite.height, ColorMode.RGB)
    image:drawSprite(sprite, i)
    assert(not image:isEmpty(), path .. ": blank frame")
    image:saveAs(dst .. (i-1) .. ".png")
    times[i] = math.floor(frame.duration * 1000 + 0.5)
  end
  report:write(dst, "\t", sprite.width, "\t", sprite.height, "\t", table.concat(times, ","), "\n")
  sprite:close()
end
report:close()
