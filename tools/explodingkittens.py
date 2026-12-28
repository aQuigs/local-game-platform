#!/usr/bin/env python3
"""Makes the cards of Exploding Kittens, games/explodingkittens/src/main/resources/cards/exploding_kittens/*.webp, from a sheet of scans of the first edition,
one picture a card: python3 tools/explodingkittens.py <sheet> <back>, at the root of the repo, with ffmpeg and cwebp

The sheet and the back are the pictures of the deck in "Exploding Kittens Collection", table 606016479 in the workshop of Tabletop Simulator."""
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

OUT = Path("games/explodingkittens/src/main/resources/cards/exploding_kittens")

# How a card lies in the sheet, and how much of its edge goes, where the next one shows
ACROSS, DOWN = 4096 / 10, 4096 / 7
EDGE = 3
WIDE = 403

# What lies in the sheet, a row at a time
ROWS = """
exploding_kitten exploding_kitten exploding_kitten attack cattermelon tacocat hairy_potato_cat beard_cat rainbow_ralphing_cat see_the_future
see_the_future see_the_future see_the_future shuffle see_the_future shuffle shuffle shuffle nope nope
nope nope nope favor favor favor defuse defuse defuse defuse
defuse defuse attack attack skip skip skip skip attack favor
exploding_kitten
""".split()


def named():
    """Each picture's name, with a number where a card is drawn in more ways than one."""
    for place, card in enumerate(ROWS):
        yield place, card if ROWS.count(card) == 1 else f"{card}_{ROWS[:place + 1].count(card)}"


def cut(scan, name, shape):
    png = OUT / f"{name}.png"
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", scan, "-vf", f"format=rgb24,{shape},scale={WIDE}:{round(WIDE * 1.4)}:flags=lanczos", "-frames:v", "1", str(png)], check=True)
    subprocess.run(["cwebp", "-quiet", "-m", "6", "-q", "78", "-sharp_yuv", str(png), "-o", str(png.with_suffix(".webp"))], check=True)
    png.unlink()


sheet, back = sys.argv[1:]
OUT.mkdir(parents=True, exist_ok=True)
with ThreadPoolExecutor(4) as pool:
    cuts = [pool.submit(cut, back, "back", f"crop=iw-{2 * EDGE}:ih-{2 * EDGE}")]
    for place, name in named():
        x, y = place % 10 * ACROSS + EDGE, place // 10 * DOWN + EDGE
        cuts.append(pool.submit(cut, sheet, name, f"crop={ACROSS - 2 * EDGE:.0f}:{DOWN - 2 * EDGE:.0f}:{x:.0f}:{y:.0f}"))

for each in cuts:
    each.result()
