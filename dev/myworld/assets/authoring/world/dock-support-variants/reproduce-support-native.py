"""Recover the two approved native dock supports from Core's stock Support mesh."""

import argparse
import hashlib
import importlib.util
import json
from pathlib import Path
import struct

ROOT = Path(__file__).resolve().parents[6]
RECEIPT = Path(__file__).with_name("native-proof.json")
STOCK_NAME = "supportnw.ob3"
STOCK_SHA256 = "2afb6394dd4f8db941f9ffaa1a8d6d1afa266fd5aa5fb20996215d5724b2e627"


def stock_model(archive):
    spec = importlib.util.spec_from_file_location("native_scenery", ROOT / "scripts/import-native-scenery.py")
    native = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(native)
    key = native.name_hash(STOCK_NAME)
    for header, payload in native.archive_entries(archive):
        if int.from_bytes(header[:4], "big") == key:
            if hashlib.sha256(payload).hexdigest() != STOCK_SHA256:
                raise ValueError(f"Unexpected original model bytes for {STOCK_NAME}")
            return payload
    raise ValueError(f"Missing {STOCK_NAME}")


def support_models(archive):
    original = stock_model(archive)
    vertex_count, _ = struct.unpack_from(">HH", original)
    y_format = f">{vertex_count}h"
    y_start, z_start = 4 + 2 * vertex_count, 4 + 4 * vertex_count
    ys = struct.unpack_from(y_format, original, y_start)
    short_ys = (-48 if y == -184 else y for y in ys)
    tall_ys = (y + 96 if y >= 32 else y for y in ys)
    heights = {"sm_support_short": short_ys, "sm_support_tall": tall_ys}
    models = {
        name: original[:y_start] + struct.pack(y_format, *height) + original[z_start:]
        for name, height in heights.items()
    }
    for approved in json.loads(RECEIPT.read_text())["models"]:
        name = approved["model"]
        if hashlib.sha256(models[name]).hexdigest() != approved["sha256"]:
            raise ValueError(f"Generated model differs from the approved {name}")
    return models


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archive", type=Path, help="Client_Base/Cache/video/models.orsc")
    parser.add_argument("output", type=Path, help="An art output directory for the two native OB3 payloads")
    args = parser.parse_args()
    models = support_models(args.archive.read_bytes())
    args.output.mkdir(parents=True, exist_ok=True)
    for name, payload in models.items():
        (args.output / f"{name}.ob3").write_bytes(payload)


if __name__ == "__main__":
    main()
