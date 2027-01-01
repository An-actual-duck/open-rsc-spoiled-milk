"""Pack the approved tanuki-complete/individual ZIPs for placement and walking."""
import io
import json
import sys
from pathlib import Path
from zipfile import ZipFile
from PIL import Image

DEST = Path(__file__).resolve().parents[3] / "runtime/sprites/npcs/slayer-monsters"
DIRECTIONS = ("front", "front-right", "right", "rear-right", "back")


def pack(folder, key):
    with ZipFile(folder / (key + ".zip")) as archive:
        data = json.loads(archive.read(key + "/animations.json"))
        views = [data["views"][name] for name in DIRECTIONS]
        width, height = views[0]["canvas"]
        kitsune = key == "kyubi-no-kitsune"
        # Original actors use a standing frame between contacts. Kitsune has a
        # distinct mid-stride in every direction, stored after the usual 15.
        sheet = Image.new("RGBA", (width * (7 if kitsune else 5), height * 3))
        for column, view in enumerate(views):
            assert view["order"] == [0, 1, 2, 1]
            first, middle, last = view["walk"]
            frames = [(column * 3 + i, path) for i, path in enumerate((view["idle"], first, last))]
            if kitsune:
                frames.append((15 + column, middle))
            else:
                assert archive.read(key + "/" + middle) == archive.read(key + "/" + view["idle"])
            for index, path in frames:
                frame = Image.open(io.BytesIO(archive.read(key + "/" + path))).convert("RGBA")
                assert frame.size == (width, height) and frame.getbbox()
                sheet.paste(frame, (width * (index // 3), height * (index % 3)))
        sheet.save(DEST / (key + ".png"))


if __name__ == "__main__":
    for name in ("kappa", "spiked-kappa", "river-kappa", "karasu-tengu", "daitengu",
                 "kyubi-no-kitsune", "kirin", "tanuki"):
        pack(Path(sys.argv[1]), name)
