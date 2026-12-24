#!/usr/bin/env python3
"""Makes the cards of Quiddler, games/quiddler/src/main/resources/cards/quiddler/*.webp, from the pictures that its publisher's daily puzzle had:
python3 tools/quiddlercards.py <folder>, at the root of the repo, with ffmpeg and cwebp

The folder holds what was under https://www.setgame.com/sites/all/modules/setgame_quiddler/assets/images/new/, which web.archive.org has from 2019 on:
a png for each card by its letters, as a.png and qu.png, and quiddler_card_back.png"""
import subprocess
import sys
from pathlib import Path

OUT = Path("games/quiddler/src/main/resources/cards/quiddler")
CARDS = [*"abcdefghijklmnopqrstuvwxyz", "cl", "er", "in", "qu", "th"]
WIDTH, HEIGHT = 162, 252
SHAPE = 324, 454

# The app draws a card 1.4 times as tall as it is wide, where a real one is 1.56 times. So that all that is printed keeps its shape, what goes is so many
# rows between the letter and the number in each of two corners, where there is only the rope down the other side, and as many near the ends of the back
CUT = 11
BETWEEN = range(25, 56), range(196, 228)
ROPE = 22
BLANK = 225
OFF_BACK = 9, 231


def ffmpeg(source, shape, *out):
    under = f"color=white:{WIDTH}x{HEIGHT}"

    return subprocess.run(["ffmpeg", "-nostdin", "-loglevel", "error", "-y", "-f", "lavfi", "-i", under, "-i", str(source), "-filter_complex", f"overlay,{shape}", "-frames:v", "1", *out], check=True, capture_output=True).stdout


def rows_off(source):
    """Where to cut in the upper corner, as near its number as can be, and in the lower one."""
    raw = ffmpeg(source, "format=gray", "-f", "rawvideo", "-")

    def starts(rows, columns):
        blank = {y for y in rows if min(raw[y * WIDTH + x] for x in columns) > BLANK}

        return [y for y in rows if blank.issuperset(range(y, y + CUT))]

    return starts(BETWEEN[0], range(WIDTH - ROPE))[-1], starts(BETWEEN[1], range(ROPE, WIDTH))[0]


def save(name, source, off):
    kept = [(0, off[0]), (off[0] + CUT, off[1]), (off[1] + CUT, HEIGHT)]
    parts = ";".join(f"[c{at}]crop={WIDTH}:{end - start}:0:{start}[p{at}]" for at, (start, end) in enumerate(kept))
    png = OUT / f"{name}.png"

    ffmpeg(source, f"format=rgb24,split=3[c0][c1][c2];{parts};[p0][p1][p2]vstack=3,scale={SHAPE[0]}:{SHAPE[1]}:flags=lanczos", str(png))
    subprocess.run(["cwebp", "-quiet", "-q", "80", "-sharp_yuv", str(png), "-o", str(png.with_suffix(".webp"))], check=True)
    png.unlink()


def main():
    pictures = Path(sys.argv[1])
    OUT.mkdir(parents=True, exist_ok=True)

    for name in CARDS:
        source = pictures / f"{name}.png"
        save(name, source, rows_off(source))

    save("back", pictures / "quiddler_card_back.png", OFF_BACK)


main()
