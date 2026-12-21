#!/usr/bin/env python3
"""Makes the cards of Uno No Mercy, games/uno/src/main/resources/cards/uno_no_mercy/*.webp, from the scans of a real deck in the Tabletop
Simulator mod 3454038076 on Steam: python3 tools/mercycards.py <folder>, at the root of the repo, with ffmpeg and cwebp

The folder holds the mod's sheets, called red, yellow, green, blue, wild and back. On each but the last, cards lie six abreast on their right
side. A wild that a color has been named for is not a real card: its black turns that color, as the black of the app's own Uno cards does."""
import math
import statistics
import subprocess
import sys
from pathlib import Path

OUT = Path("games/uno/src/main/resources/cards/uno_no_mercy")

# Of a card on a sheet once it stands up, in pixels, and of the color printed on it, from its left, top, right and bottom
WIDTH, HEIGHT = 330, 512
PRINTED = (21, 20, 307, 488)
CORNER = 22

# As the app draws a card, 1.4 times as tall as it is wide, where a real one is 1.55 times. Of that, some comes off the black at its top and
# foot, some is added at its sides, and the rest is stretched
CROPPED, STRETCHED, WIDE = 9, 352, 353
SHAPE = f"crop={WIDTH}:{HEIGHT - 2 * CROPPED}:0:{CROPPED},scale={STRETCHED}:{HEIGHT - 2 * CROPPED}:flags=lanczos,pad={WIDE}:ih:(ow-iw)/2:0:black"

COLORS = ["red", "yellow", "green", "blue"]
SIGNS = {f"number_{number}": number for number in range(10)} | {"discard_all": 20, "plus_2": 23, "plus_4": 26, "reverse": 28, "skip": 31, "skip_all": 34}
WILDS = {"wild_roulette": 0, "wild_reverse_draw_4": 8, "wild_draw_6": 16, "wild_draw_10": 20}

# From which of its 36 cards on a color was scanned the other way up
UPSIDE_DOWN = {"red": 36, "yellow": 36, "green": 0, "blue": 20}


def ffmpeg(*args, given=None):
    return subprocess.run(["ffmpeg", "-loglevel", "error", "-y", *args], input=given, check=True, capture_output=True).stdout


def card(sheet, at, turned=False):
    """The pixels of one card, standing up, as rows of (red, green, blue)."""
    cut = f"crop={HEIGHT}:{WIDTH}:{at % 6 * HEIGHT}:{at // 6 * WIDTH},transpose={'clock' if turned else 'cclock'}"
    raw = ffmpeg("-i", str(sheet), "-vf", cut, "-f", "rawvideo", "-pix_fmt", "rgb24", "-")

    return [[tuple(raw[at : at + 3]) for at in range(y * WIDTH * 3, (y + 1) * WIDTH * 3, 3)] for y in range(HEIGHT)]


def save(name, *source, shape=SHAPE, given=None):
    png = OUT / f"{name}.png"
    ffmpeg(*source, "-vf", shape, str(png), given=given)
    subprocess.run(["cwebp", "-quiet", "-q", "88", str(png), "-o", str(OUT / f"{name}.webp")], check=True)
    png.unlink()


def save_card(name, rows):
    raw = bytes(part for row in rows for pixel in row for part in pixel)
    save(name, "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{WIDTH}x{HEIGHT}", "-i", "-", given=raw)


def from_middle(x, y):
    left, top, right, bottom = PRINTED

    return math.hypot((x - (left + right) / 2) / (right - left), (y - (top + bottom) / 2) / (bottom - top))


def shades(cards):
    """What a color is printed in, by how many hundredths of its size from its middle."""
    seen = [[] for _ in range(80)]

    for rows in cards:
        for y in range(PRINTED[1], PRINTED[3], 3):
            for x in range(PRINTED[0], PRINTED[2], 3):
                if max(rows[y][x]) - min(rows[y][x]) > 70:
                    seen[int(from_middle(x, y) * 100)].append(rows[y][x])

    known = [tuple(statistics.median(part) for part in zip(*pixels)) if len(pixels) > 20 else None for pixels in seen]

    return [min(((abs(at - other), shade) for other, shade in enumerate(known) if shade), key=lambda near: near[0])[1] for at in range(len(known))]


def spread(mask, by, all_of=False):
    """What is within so many pixels of [mask], or is with all around it that near."""
    join = all if all_of else any
    along = [[join(row[max(0, x - by) : x + by + 1]) for x in range(WIDTH)] for row in mask]
    down = [[join(column[max(0, y - by) : y + by + 1]) for y in range(HEIGHT)] for column in zip(*along)]

    return list(zip(*down))


def is_printed(x, y):
    left, top, right, bottom = PRINTED
    dx = max(left + CORNER - x, x - (right - CORNER), 0)
    dy = max(top + CORNER - y, y - (bottom - CORNER), 0)

    return math.hypot(dx, dy) <= CORNER


def oval(wild):
    """Where the white oval is that every wild has, from the one that lies the least on it."""
    white = spread([[min(pixel) > 170 for pixel in row] for row in wild], 5, all_of=True)

    def across(row):
        there = [x for x, is_white in enumerate(row) if is_white]
        return [bool(there) and there[0] <= x <= there[-1] for x in range(WIDTH)]

    # Its picture hides both edges in some rows
    return spread(spread([across(row) for row in white], 25), 20, all_of=True)


def inked(rows, white):
    """Where a wild has its [white] oval and what lies on that, with the black edge that this has on the other cards."""
    # Not the scratches, which are thinner than any print
    drawn = spread([[max(pixel) > 45 for pixel in row] for row in rows], 2, all_of=True)

    return spread([[drawn[y][x] or white[y][x] for x in range(WIDTH)] for y in range(HEIGHT)], 7)


def named(rows, inked, color):
    """A wild with the black around what is [inked] in a color."""

    def pixel(x, y):
        if not is_printed(x, y) or inked[y][x]:
            return rows[y][x]

        scratched = max(rows[y][x]) / 255

        return tuple(round(shade + (255 - shade) * scratched) for shade in color[int(from_middle(x, y) * 100)])

    return [[pixel(x, y) for x in range(WIDTH)] for y in range(HEIGHT)]


def main():
    sheets = Path(sys.argv[1])
    OUT.mkdir(parents=True, exist_ok=True)
    printed = {color: {sign: card(sheets / color, at, at >= UPSIDE_DOWN[color]) for sign, at in SIGNS.items()} for color in COLORS}
    wilds = {sign: card(sheets / "wild", at) for sign, at in WILDS.items()}
    white = oval(wilds["wild_roulette"])
    ink = {sign: inked(rows, white) for sign, rows in wilds.items()}

    for color, cards in printed.items():
        shade = shades(cards.values())
        for sign, rows in cards.items():
            save_card(f"{color}_{sign}", rows)
        for sign, rows in wilds.items():
            save_card(f"{color}_{sign}", named(rows, ink[sign], shade))

    for sign, rows in wilds.items():
        save_card(sign, rows)

    # Alone on its sheet, and larger
    save("back", "-i", str(sheets / "back"), shape=f"transpose=cclock,scale={WIDTH}:{HEIGHT}:flags=lanczos,{SHAPE}")


main()
