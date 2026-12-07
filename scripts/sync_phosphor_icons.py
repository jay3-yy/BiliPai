#!/usr/bin/env python3
"""Sync curated Phosphor Icons (@phosphor-icons/core 2.1.1, MIT) into Android VectorDrawable XML."""
from __future__ import annotations

import argparse
import io
import json
from pathlib import Path
import re
import subprocess
import tarfile
import urllib.request

ROOT = Path(__file__).resolve().parents[1]
DRAWABLE_DIR = ROOT / "app/src/main/res/drawable"
MANIFEST_PATH = ROOT / "artwork/curated-icons/phosphor-global.json"
PHOSPHOR_VERSION = "2.1.1"
NPM_TARBALL_URL = f"https://registry.npmjs.org/@phosphor-icons/core/-/core-{PHOSPHOR_VERSION}.tgz"

# Curated global Phosphor icons (regular + fill pairs for navigation, chrome, and stateful interactions).
DEFAULT_MANIFEST = {
    "package": "@phosphor-icons/core",
    "version": PHOSPHOR_VERSION,
    "license": "MIT",
    "regular": [
        "arrow-u-up-right",
        "book-open",
        "bookmark-simple",
        "caret-left",
        "caret-up-down",
        "dots-three-vertical",
        "game-controller",
        "heart",
        "lock-open",
        "map-pin",
        "microphone",
        "microphone-slash",
        "paper-plane-right",
        "phone",
        "push-pin",
        "qr-code",
        "question",
        "scissors",
        "sign-out",
        "sort-ascending",
        "speaker-slash",
        "star",
        "thumbs-down",
        "x",
    ],
    "fill": [
        "bell",
        "book-open",
        "bookmark-simple",
        "bookmarks",
        "broadcast",
        "chat-circle",
        "check-circle",
        "clock",
        "clock-counter-clockwise",
        "compass",
        "cpu",
        "fire",
        "folder",
        "game-controller",
        "gear",
        "grid-four",
        "heart",
        "house",
        "music-notes",
        "pause",
        "play",
        "play-circle",
        "push-pin",
        "puzzle-piece",
        "star",
        "thumbs-down",
        "thumbs-up",
        "user",
        "user-circle",
    ],
    "bold": [
        "rss",
    ],
}

AUTO_MIRRORED = {
    "arrow-left",
    "arrow-square-out",
    "arrow-u-down-left",
    "arrow-u-up-left",
    "arrow-u-up-right",
    "caret-left",
    "caret-right",
    "paper-plane-right",
    "sign-in",
    "sign-out",
}


def svg_to_vector_xml(svg_text: str, auto_mirrored: bool = False) -> str:
    paths = re.findall(r'<path[^>]*\sd="([^"]+)"', svg_text)
    if not paths:
        raise ValueError("No <path d=...> found in SVG")
    mirror_attr = '\n    android:autoMirrored="true"' if auto_mirrored else ""
    path_lines = "\n".join(
        f'    <path\n        android:fillColor="#FF000000"\n        android:pathData="{d}" />'
        for d in paths
    )
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    android:width="24dp"\n'
        '    android:height="24dp"\n'
        '    android:viewportWidth="256"\n'
        f'    android:viewportHeight="256"{mirror_attr}>\n'
        f"{path_lines}\n"
        "</vector>\n"
    )


def load_tarball(tarball_path: Path | None) -> bytes:
    if tarball_path is not None:
        return tarball_path.read_bytes()
    try:
        req = urllib.request.Request(NPM_TARBALL_URL, headers={"User-Agent": "BiliPai-IconSync/1.0"})
        with urllib.request.urlopen(req, timeout=30) as resp:
            return resp.read()
    except urllib.error.URLError:
        return subprocess.check_output(["curl", "-fsSL", NPM_TARBALL_URL], timeout=60)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--tarball", type=Path, default=None, help="Optional local @phosphor-icons/core tarball")
    parser.add_argument("--write-manifest", action="store_true", help="Refresh phosphor-global.json manifest")
    args = parser.parse_args()

    if args.write_manifest or not MANIFEST_PATH.exists():
        MANIFEST_PATH.parent.mkdir(parents=True, exist_ok=True)
        MANIFEST_PATH.write_text(json.dumps(DEFAULT_MANIFEST, indent=2) + "\n")
    manifest = json.loads(MANIFEST_PATH.read_text())

    raw = load_tarball(args.tarball)
    written = 0
    missing = []
    with tarfile.open(fileobj=io.BytesIO(raw), mode="r:gz") as tar:
        members = {m.name: m for m in tar.getmembers()}
        for weight in ("regular", "fill", "bold"):
            for name in manifest.get(weight, []):
                svg_name = f"{name}.svg" if weight == "regular" else f"{name}-{weight}.svg"
                member_key = f"package/assets/{weight}/{svg_name}"
                member = members.get(member_key)
                if member is None:
                    missing.append(member_key)
                    continue
                svg_text = tar.extractfile(member).read().decode("utf-8")
                snake = name.replace("-", "_")
                suffix = "_24.xml" if weight == "regular" else f"_{weight}_24.xml"
                out_path = DRAWABLE_DIR / f"ph_{snake}{suffix}"
                out_path.write_text(svg_to_vector_xml(svg_text, auto_mirrored=name in AUTO_MIRRORED))
                written += 1

    print(f"Synced {written} Phosphor VectorDrawables into {DRAWABLE_DIR}")
    if missing:
        raise RuntimeError(f"Missing SVGs in tarball: {missing}")


if __name__ == "__main__":
    main()
