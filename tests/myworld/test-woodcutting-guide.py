#!/usr/bin/env python3
"""Check Woodcutting unlocks and both examples per tree against the installed world."""

import json
import re
import xml.etree.ElementTree as ET

from installed_world_package import ROOT, manifest, package_root


def main():
    client = ROOT / "Client_Base/src/com/openrsc/interfaces/misc"
    guide = (client / "SkillGuideInterface.java").read_text()
    guide = guide.split('if (mc.getSkillGuideChosen().equals("Woodcutting")) {', 1)[1].split(
        'if (mc.getSkillGuideChosen().equals("Fletching"))', 1)[0]
    topics = (client / "SkillGuideTopics.java").read_text().split(
        "private static void woodcutting(", 1)[1].split("private static void fishing(", 1)[0]
    rows = [(int(item), int(level), label) for item, level, label in
            re.findall(r'new SkillMenuItem\((\d+), "(\d+)", "([^"]+)"\)', guide)]
    defs = ROOT / "server/conf/server/defs"
    items = {}
    for filename in ("ItemDefs", "ItemDefsCustom", "ItemDefsMyWorld"):
        data = json.loads((defs / (filename + ".json")).read_text())
        for item in data.get("items", data.get("item")):
            items.setdefault(item["id"], {}).update(item)

    trees = {int(entry.findtext("int")): (int(entry[1].findtext("logId")),
                                         int(entry[1].findtext("requiredLevel")))
             for entry in ET.parse(defs / "extras/ObjectWoodcutting.xml").getroot()}
    placements = {}
    for layer in manifest("server")["placementSets"]:
        if layer["level"] != 0:
            continue
        path = layer["path"]
        payload = (package_root("server") / path).read_bytes()
        assert payload == (package_root("client") / path).read_bytes(), path
        for obj in json.loads(payload)["scenery"]:
            if obj["sceneryId"] in trees:
                pos = obj["position"]
                placements[pos["x"], pos["y"]] = trees[obj["sceneryId"]]

    objects = ET.parse(defs / "GameObjectDef.xml").getroot().findall("GameObjectDef")
    names = ["Normal tree", "Pine tree", "Oak tree", "Willow tree", "Palm tree", "Maple tree",
             "Yew tree", "Dead tree", "Magic tree", objects[88].findtext("name"), objects[1364].findtext("name")]
    assert "faint red glow" in topics and "faint red glow" in items[2114]["description"]
    assert [row[:2] for row in rows[:len(names)]] == sorted(set(placements.values()), key=lambda row: row[1])
    for name, (item, level, label) in zip(names, rows):
        assert label.lower() == f"{name} - {items[item]['name']}".lower(), label
        match = re.search(rf'"{re.escape(name)}[^"(]*\((\d+),(\d+)\) or \((\d+),(\d+)\)', topics)
        assert match, name
        x, y, x2, y2 = map(int, match.groups())
        assert (x, y) != (x2, y2)
        assert placements[x, y] == placements[x2, y2] == (item, level), name

    hats = rows[len(names):]
    assert [row[0] for row in hats] == [2001, 2012, 87, 12, 88, 428, 203, 2023, 204, 2034, 405, 1480, 3267]
    for item, level, label in hats:
        assert level == items[item]["requiredLevel"], label
        assert label.lower() == items[item]["name"].lower().replace("woodcutting ", ""), label
    assert "replaces the logs" in topics
    print("PASS Woodcutting guide: 11 trees, 22 locations, 13 hatchets")


if __name__ == "__main__":
    main()
