"""Derive a centered, doorless mountain arch from Core's small caveentrance2.
Run from Core root. Keep the original and every other archive entry byte-exact.
"""
from pathlib import Path
import runpy
import struct

native = runpy.run_path("scripts/import-native-scenery.py")
archive = Path("Client_Base/Cache/video/models.orsc")
data = archive.read_bytes()
entries = {int.from_bytes(h[:4], "big"): p for h, p in native["archive_entries"](data)}
key = native["name_hash"]
mesh = bytearray(entries[key("small caveentrance2.ob3")])
vertices, faces = struct.unpack_from(">HH", mesh)
assert (vertices, faces) == (51, 31)
# Align the opening with the interaction tile and sink the sill into the slope.
for i in range(vertices):
    for axis, delta in enumerate((-74, 12, -23)):
        offset = 4 + 2 * (axis * vertices + i)
        struct.pack_into(">h", mesh, offset, struct.unpack_from(">h", mesh, offset)[0] + delta)
materials = 4 + vertices * 6 + faces
assert struct.unpack_from(">h", mesh, materials)[0] == -1
# Black on both sides of the opening. Keep the existing rock faces and shading.
struct.pack_into(">h", mesh, materials + faces * 2, -1)
name = "sm_ice_cave.ob3"
if key(name) in entries:
    assert entries[key(name)] == mesh
else:
    archive.write_bytes(native["append_model"](data, name, bytes(mesh)))
