#!/usr/bin/env python3
# SPDX-License-Identifier: MPL-2.0

"""Prepare the locked compile-time libraries using upstream downloads or local copies."""

import argparse
import hashlib
import json
from pathlib import Path
import shutil
import tempfile
from urllib.request import Request, urlopen
from zipfile import ZipFile


def sha256(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def prepare_file(spec, directory, local_dir):
    target = directory / spec["file"]
    if target.is_file() and sha256(target) == spec["sha256"]:
        print(f"Ready {target.name}")
        return

    with tempfile.NamedTemporaryFile(dir=directory, delete=False) as candidate:
        temporary = Path(candidate.name)
    try:
        if "archive" in spec:
            with ZipFile(directory / spec["archive"]) as archive, archive.open(spec["entry"]) as entry:
                with temporary.open("wb") as out:
                    shutil.copyfileobj(entry, out)
        elif local_dir is not None:
            filename = spec["url"].rsplit("/", 1)[-1]
            source = next((local_dir / name for name in (spec["file"], filename)
                           if (local_dir / name).is_file()), None)
            if source is None:
                raise FileNotFoundError(f"Place {filename} in {local_dir} or omit --from-dir")
            shutil.copyfile(source, temporary)
        else:
            print(f"Downloading {target.name}", flush=True)
            request = Request(spec["url"], headers={"User-Agent": "Create-AeroFreight-source-build/1.2.0"})
            with urlopen(request, timeout=60) as response, temporary.open("wb") as out:
                shutil.copyfileobj(response, out)

        if sha256(temporary) != spec["sha256"]:
            raise ValueError(f"SHA-256 mismatch for {target.name}")
        temporary.replace(target)
        print(f"Ready {target.name}")
    finally:
        temporary.unlink(missing_ok=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--from-dir", type=Path, help="Use downloaded upstream archives in this folder")
    args = parser.parse_args()
    root = Path(__file__).resolve().parents[1]
    destination = root / "libs/reference"
    destination.mkdir(parents=True, exist_ok=True)
    lock = json.loads((root / "gradle/reference-libs.json").read_text(encoding="utf-8"))
    for entry in lock:
        prepare_file(entry, destination, args.from_dir)


if __name__ == "__main__":
    main()
