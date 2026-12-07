#!/usr/bin/env python3
"""Pack an external UTF-8 station catalog, or extract the current one for editing.

    python3 scripts/pack_catalog.py --unpack /tmp/radios.json
    # Edit /tmp/radios.json, then run:
    python3 scripts/pack_catalog.py /tmp/radios.json
"""
import argparse
import hashlib
import json
from pathlib import Path

ASSETS = Path(__file__).resolve().parents[1] / "app/src/main/assets"
CATALOG = ASSETS / "catalog.dat"
# Keep the format stable across app versions and independent of the logo pack.
MASK = hashlib.sha256(bytes.fromhex("295d6e0f41727b34")).digest()


def transform(data: bytes) -> bytes:
    return bytes(value ^ MASK[i % len(MASK)] for i, value in enumerate(data))


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("json_file", type=Path, help="UTF-8 JSON file outside assets")
    parser.add_argument("--unpack", action="store_true", help="extract catalog.dat for editing")
    args = parser.parse_args()
    path = args.json_file.resolve()
    if ASSETS in path.parents:
        parser.error("Keep the editable JSON outside app/src/main/assets.")
    data = transform(CATALOG.read_bytes()) if args.unpack else path.read_bytes()
    stations = json.loads(data.decode("utf-8"))
    if not isinstance(stations, list) or not stations:
        parser.error("Expected a non-empty JSON array of stations.")
    ids = set()
    for row in stations:
        if not isinstance(row, dict) or not all(row.get(k) for k in ("id", "name", "streamUrl")):
            parser.error("Each station needs id, name and streamUrl.")
        key = str(row["id"])
        if key in ids:
            parser.error(f"Duplicate station id: {key}")
        ids.add(key)
    if args.unpack:
        path.write_bytes(data)
    else:
        CATALOG.write_bytes(transform(data))


if __name__ == "__main__":
    main()
