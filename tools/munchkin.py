#!/usr/bin/env python3
"""Makes the cards of Munchkin, games/munchkin/src/main/resources/cards/munchkin/*.webp, from flat scans of the color edition (19th printing of 2010 and later),
one picture a card: python3 tools/munchkin.py <folder> <cuts>, at the root of the repo, with ffmpeg and cwebp. Its fronts are kept in <cuts> too, as <card>.png, for
what then has their paper stored once, with an empty folder each for <prints> and <blanks>:

python3 tools/plainpaper.py <cuts> <prints>/munchkin <blanks>/card
python3 tools/sharedpaper.py <prints> <blanks> games/munchkin/src/main/resources/cards 3e0600

The folder is public/cardImages of github.com/MunchkinsCapstone/Munchkin_RPG. Its cards were counted and read against the publisher's rules, version 1.8 of
July 2019, and its log of what the color edition changed."""
import re
import shutil
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

OUT = Path("games/munchkin/src/main/resources/cards/munchkin")
CUTS = Path(sys.argv[2])

# How a scan is cut to 1.4 times as tall as wide, as the app draws a card: less of its border at the top and foot, and more of it at the sides
CUT = 660, 980
WIDE = 493
BORDER = "0x35211f"

# What the app calls a card otherwise than its scan does, None for one that is another's print again or none of the game's
NAMES = {
    "Door": "door_back", "Treasure": "treasure_back", "EmptyCard": None, "MagicMissile1": "magic_missile", "MagicMissile2": None,
    "1000GoldPieces": "gold_pieces", "3872Orcs": "orcs", "WhineAtGM": "whine_at_the_gm", "BadAssBandana": "bad_ass_bandana", "Singing&DancingSword": "singing_and_dancing_sword",
}


def named(scan):
    return NAMES[scan] if scan in NAMES else re.sub(r"(?<=[a-z])(?=[A-Z0-9])|(?<=[0-9A-Z])(?=[A-Z][a-z])", "_", scan).lower()


def cut(scan):
    name = named(scan.stem)
    if name is None:
        return
    png = OUT / f"{name}.png"
    high = round(WIDE * 1.4)
    across = round(CUT[1] / 1.4)
    shape = f"format=rgb24,crop={CUT[0]}:{CUT[1]},pad={across}:{CUT[1]}:(ow-iw)/2:0:{BORDER},scale={WIDE}:{high}:flags=lanczos"
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", str(scan), "-vf", shape, "-frames:v", "1", str(png)], check=True)
    subprocess.run(["cwebp", "-quiet", "-m", "6", "-q", "78", "-sharp_yuv", str(png), "-o", str(png.with_suffix(".webp"))], check=True)
    if name.endswith("_back"):
        png.unlink()
    else:
        shutil.move(png, CUTS / png.name)


OUT.mkdir(parents=True, exist_ok=True)
CUTS.mkdir(parents=True, exist_ok=True)
with ThreadPoolExecutor(4) as pool:
    list(pool.map(cut, sorted(Path(sys.argv[1]).glob("*.jpeg"))))
