"""Pack approved Japanese region individual animation ZIPs into the client's native sheet layout."""
import io
import json
import sys
from pathlib import Path
from zipfile import ZipFile

from PIL import Image


def pack(source, key):
    with ZipFile(source / (key + ".zip")) as archive:
        data = json.loads(archive.read(key + "/animations.json"))
        views = [data["views"][v] for v in ("front", "front-right", "right", "rear-right", "back")]
        actions = data["actions"]
        assert [a["name"] for a in actions] == (["Bite", "Thunder Claw"] if key == "raiju" else ["Club Swing", "Ground Slam"])
        # Keep the planted feet and the body pivot fixed when switching to a wider attack frame.
        walk, height = views[0]["canvas"]
        width, row = actions[0]["canvas"]
        pivot = data["combatPivotX"]
        attack = 2 * max(pivot, width - pivot)
        xpad, ypad = data["combatIdleOffset"]
        assert walk == 2 * (pivot - xpad) and height + ypad <= row
        sheet = Image.new("RGBA", (walk * 5 + attack * 2, row * 3))
        for column, pose in enumerate(views + actions):
            if column < 5:
                frames = [pose["idle"], pose["walk"][0], pose["walk"][2]]
                x, y = column * walk, ypad
            else:
                frames = pose["frames"]
                x, y = 5 * walk + (column - 5) * attack + attack // 2 - pivot, 0
            assert len(frames) == 3
            for i, path in enumerate(frames):
                frame = Image.open(io.BytesIO(archive.read(key + "/" + path))).convert("RGBA")
                assert frame.size == ((walk, height) if column < 5 else (width, row))
                sheet.paste(frame, (x, y + row * i))
        dest = Path(__file__).resolve().parents[3] / "runtime/sprites/npcs/slayer-monsters"
        sheet.save(dest / (key + ".png"))


if __name__ == "__main__":
    for name in ("oni-red", "raiju", "oni-blue"):
        pack(Path(sys.argv[1]), name)
